package io.github.yohann69.sing

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaRecorder
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Process
import android.util.Base64
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread

/**
 * Streams the device's mic to the Mac: 24 kHz mono 16-bit UDP packets (captured at 48 kHz on the fast path) prefixed with the session key and a
 * sequence number. Packets are 5 ms long and the Wi-Fi radio is kept out of power save, so the voice reaches
 * the speakers as early as the network allows.
 */
class PhoneMicSender(private val context: Context) {
    @Volatile private var running = false
    private var worker: Thread? = null

    val isRunning get() = running
    /** Loudness of the last packet, 0 to 1, for the quiz answer screen. */
    @Volatile var level = 0f
        private set

    @SuppressLint("MissingPermission")
    fun start(host: String, port: Int, keyB64: String, rate: Int = 24000) {
        stop()
        val key = Base64.decode(keyB64, Base64.DEFAULT)
        running = true
        worker = thread(name = "phone-mic") {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
            @Suppress("DEPRECATION")
            val lock = wifi?.createWifiLock(if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL_HIGH_PERF, "sing-mic")
            lock?.acquire()
            val samples = rate / 200
            // Capturing at the hardware rate keeps Android on its fast capture path; resampling to 24 kHz
            // inside the audio server would add tens of milliseconds.
            val native = context.getSystemService(AudioManager::class.java)
                ?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 0
            val factor = if (native == rate * 2) 2 else 1
            val capRate = rate * factor
            val rec = openRecorder(capRate, samples * factor)
                ?: if (factor > 1) openRecorder(rate, samples) else null
            if (rec == null) {
                running = false
                if (lock?.isHeld == true) lock.release()
                return@thread
            }
            val step = if (rec.sampleRate == rate) 1 else factor
            val raw = ShortArray(samples * step)
            val half = HalfBand()
            val socket = DatagramSocket().apply { trafficClass = 0xB8; sendBufferSize = 4096 }
            val addr = InetAddress.getByName(host)
            thread(name = "phone-mic-echo") { echoPings(socket) }
            val ts = AudioTimestamp()
            var frames = 0L
            val pcm = ShortArray(samples)
            val buf = ByteBuffer.allocate(12 + samples * 2)
            var seq = 0
            rec.startRecording()
            try {
                while (running) {
                    var read = 0
                    while (read < raw.size && running) read += rec.read(raw, read, raw.size - read).coerceAtLeast(0)
                    if (step == 1) raw.copyInto(pcm) else half.decimate(raw, pcm)
                    frames += raw.size
                    if (seq % 200 == 0) reportCapture(rec, ts, frames, key, socket, addr, port)
                    buf.clear()
                    buf.put(key, 0, 8)
                    buf.order(ByteOrder.BIG_ENDIAN).putInt(seq++)
                    buf.order(ByteOrder.LITTLE_ENDIAN)
                    var sum = 0.0
                    for (s in pcm) { buf.putShort(s); sum += s.toDouble() * s }
                    level = (kotlin.math.sqrt(sum / pcm.size) / 32768.0 * 6).toFloat().coerceAtMost(1f)
                    // The Wi-Fi may be away for a moment: that packet is lost, the mic goes on.
                    try { socket.send(DatagramPacket(buf.array(), buf.position(), addr, port)) } catch (_: java.io.IOException) { }
                }
            } finally {
                rec.stop(); rec.release(); socket.close()
                if (lock?.isHeld == true) lock.release()
            }
        }
    }

    /** Sends the Mac's pings straight back so it can time the Wi-Fi. */
    private fun echoPings(socket: DatagramSocket) {
        val data = ByteArray(64)
        val p = DatagramPacket(data, data.size)
        while (running && !socket.isClosed) {
            p.length = data.size
            try { socket.receive(p) } catch (_: Exception) { return }
            if (p.length >= 20 && (8 until 12).all { data[it] == 0xFF.toByte() })
                runCatching { socket.send(DatagramPacket(data, p.length, p.address, p.port)) }
        }
    }

    /** Tells the Mac how long the newest sample spent between the mic and this packet. */
    private fun reportCapture(rec: AudioRecord, ts: AudioTimestamp, frames: Long, key: ByteArray, socket: DatagramSocket, addr: InetAddress, port: Int) {
        if (rec.getTimestamp(ts, AudioTimestamp.TIMEBASE_MONOTONIC) != AudioRecord.SUCCESS) return
        val capturedAt = ts.nanoTime + (frames - ts.framePosition) * 1_000_000_000L / rec.sampleRate
        val micros = ((System.nanoTime() - capturedAt) / 1000).coerceIn(0, 2_000_000).toInt()
        val b = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
        b.put(key, 0, 8).putInt(0xFFFFFFFE.toInt()).putInt(micros)
        runCatching { socket.send(DatagramPacket(b.array(), 16, addr, port)) }
    }

    @SuppressLint("MissingPermission")
    private fun openRecorder(rate: Int, chunk: Int): AudioRecord? {
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return null
        val size = maxOf(min, chunk * 2 * 2)
        val sources = if (Build.VERSION.SDK_INT >= 29) listOf(MediaRecorder.AudioSource.VOICE_PERFORMANCE, MediaRecorder.AudioSource.MIC) else listOf(MediaRecorder.AudioSource.MIC)
        for (src in sources) {
            val r = runCatching { AudioRecord(src, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size) }.getOrNull() ?: continue
            if (r.state == AudioRecord.STATE_INITIALIZED) return r
            r.release()
        }
        return null
    }

    fun stop() {
        running = false
        worker?.join(300)
        worker = null
    }
}

/** Halves the sample rate with a short half-band low-pass, so nothing above 12 kHz folds back into the voice. */
private class HalfBand {
    private val taps = floatArrayOf(-0.0106f, 0f, 0.0329f, 0f, -0.0837f, 0f, 0.3104f, 0.5f, 0.3104f, 0f, -0.0837f, 0f, 0.0329f, 0f, -0.0106f)
    private val hist = FloatArray(taps.size)
    private var pos = 0

    fun decimate(input: ShortArray, out: ShortArray) {
        var o = 0
        for (i in input.indices) {
            hist[pos] = input[i].toFloat()
            pos = (pos + 1) % hist.size
            if (i and 1 == 1 && o < out.size) {
                var acc = 0f
                var k = pos
                for (t in taps) { acc += t * hist[k]; k = (k + 1) % hist.size }
                out[o++] = acc.toInt().coerceIn(-32768, 32767).toShort()
            }
        }
    }
}
