package io.github.yohann69.sing

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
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
            // Capture at the hardware's own 48 kHz with the smallest buffer: Android then takes its fast,
            // unprocessed input path (a few ms instead of 100+). Pairs of samples are averaged down to 24 kHz.
            val native = 48000
            val factor = if (rate * 2 == native) 2 else 1
            val capRate = rate * factor
            val min = AudioRecord.getMinBufferSize(capRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val bufBytes = maxOf(min, samples * factor * 2 * 2)
            val source = if (Build.VERSION.SDK_INT >= 29) MediaRecorder.AudioSource.VOICE_PERFORMANCE else MediaRecorder.AudioSource.MIC
            val rec = runCatching { AudioRecord(source, capRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufBytes) }
                .getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                ?: AudioRecord(MediaRecorder.AudioSource.MIC, capRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufBytes)
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release(); running = false
                if (lock?.isHeld == true) lock.release()
                return@thread
            }
            val socket = DatagramSocket().apply { trafficClass = 0xB8; sendBufferSize = 4096 }
            val addr = InetAddress.getByName(host)
            val raw = ShortArray(samples * factor)
            val pcm = ShortArray(samples)
            val buf = ByteBuffer.allocate(12 + samples * 2)
            var seq = 0
            rec.startRecording()
            try {
                while (running) {
                    var read = 0
                    while (read < raw.size && running) read += rec.read(raw, read, raw.size - read).coerceAtLeast(0)
                    if (factor == 2) for (i in 0 until samples) pcm[i] = ((raw[2 * i] + raw[2 * i + 1]) / 2).toShort()
                    else raw.copyInto(pcm)
                    buf.clear()
                    buf.put(key, 0, 8)
                    buf.order(ByteOrder.BIG_ENDIAN).putInt(seq++)
                    buf.order(ByteOrder.LITTLE_ENDIAN)
                    var sum = 0.0
                    for (s in pcm) { buf.putShort(s); sum += s.toDouble() * s }
                    level = (kotlin.math.sqrt(sum / pcm.size) / 32768.0 * 6).toFloat().coerceAtMost(1f)
                    socket.send(DatagramPacket(buf.array(), buf.position(), addr, port))
                }
            } finally {
                rec.stop(); rec.release(); socket.close()
                if (lock?.isHeld == true) lock.release()
            }
        }
    }

    fun stop() {
        running = false
        worker?.join(300)
        worker = null
    }
}
