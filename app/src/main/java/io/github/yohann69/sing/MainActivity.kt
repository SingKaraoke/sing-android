package io.github.yohann69.sing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import io.github.yohann69.sing.ui.App
import io.github.yohann69.sing.ui.SingTheme

class MainActivity : ComponentActivity() {
    private val vm: PadViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tr.load(this)
        enableEdgeToEdge()
        immersive()
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (android.os.Build.VERSION.SDK_INT >= 30) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
        requestedOrientation = if (resources.configuration.smallestScreenWidthDp >= 600) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        highRefresh()
        handle(intent)
        setContent {
            val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) { if (android.os.Build.VERSION.SDK_INT >= 33) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
            SingTheme {
                App(vm, ::scan)
                LocalNetworkGate(vm)
            }
        }
    }

    override fun onResume() { super.onResume(); vm.wake() }

    /** Many tablets run apps at 60 Hz unless asked for their screen's best rate. */
    private fun highRefresh() {
        val d = (if (android.os.Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay) ?: return
        val now = d.mode
        val best = d.supportedModes.filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }

    /** Only the app on screen: no status bar, no navigation bar; a swipe from the edge shows them for a moment. */
    private fun immersive() {
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent?.dataString?.let(vm::joinLink)
    }

    private fun scan() {
        GmsBarcodeScanning.getClient(this).startScan()
            .addOnSuccessListener { b -> b.rawValue?.let(vm::joinLink) }
            .addOnFailureListener { vm.showToast("The scanner is not available on this device. Type the code instead.") }
    }
}



/** Android 17 blocks the Wi-Fi to the Mac until the local network permission is given: explain, ask, and offer a retry. */
@androidx.compose.runtime.Composable
private fun LocalNetworkGate(vm: PadViewModel) {
    if (android.os.Build.VERSION.SDK_INT < 37) return
    val perm = "android.permission.ACCESS_LOCAL_NETWORK"
    val ctx = androidx.compose.ui.platform.LocalContext.current
    fun granted() = androidx.core.content.ContextCompat.checkSelfPermission(ctx, perm) == android.content.pm.PackageManager.PERMISSION_GRANTED
    var ok by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(granted()) }
    var refused by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { yes ->
        ok = yes; refused = !yes
        if (yes) vm.connect()
    }
    // Back from the settings: check again.
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME && !ok && granted()) { ok = true; vm.connect() }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    if (ok) return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = {},
        title = { androidx.compose.material3.Text("Accès au réseau local") },
        text = {
            androidx.compose.material3.Text(if (!refused) "Sing! se connecte au Mac par le Wi-Fi de la maison. Android demande votre accord pour l'accès au réseau local : sans lui, la tablette ne trouve pas le Mac."
                else "Sans l'accès au réseau local, la tablette ne peut pas joindre le Mac. Réessayez, ou ouvrez les réglages de l'application et autorisez « Appareils à proximité ».")
        },
        confirmButton = {
            androidx.compose.material3.Button({ ask.launch(perm) }) { androidx.compose.material3.Text(if (refused) "Réessayer" else "Autoriser") }
        },
        dismissButton = {
            if (refused) androidx.compose.material3.TextButton({
                ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null)))
            }) { androidx.compose.material3.Text("Ouvrir les réglages") }
        },
    )
}
