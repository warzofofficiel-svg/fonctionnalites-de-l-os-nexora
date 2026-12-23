package os.nexora

import android.app.*
import android.content.*
import android.hardware.camera2.*
import android.media.AudioManager
import android.net.Uri
import android.os.*
import android.provider.*
import android.widget.Toast
import androidx.compose.runtime.*

/** Fonctions réelles du téléphone. Quand Android l'interdit à une app, on ouvre le réglage officiel. */
class SystemControls(private val c: Context) {
    private val audio = c.getSystemService(AudioManager::class.java); private val cam = c.getSystemService(CameraManager::class.java); private val nm = c.getSystemService(NotificationManager::class.java)
    private val flash = runCatching { cam.cameraIdList.firstOrNull { cam.getCameraCharacteristics(it)[CameraCharacteristics.FLASH_INFO_AVAILABLE] == true } }.getOrNull()
    var torch by mutableStateOf(false); private set
    var volume by mutableFloatStateOf(0f); private set
    var brightness by mutableFloatStateOf(.5f); private set
    var dnd by mutableStateOf(false); private set
    var battery by mutableIntStateOf(0); private set
    var charging by mutableStateOf(false); private set
    private val cb = object : CameraManager.TorchCallback() { override fun onTorchModeChanged(id: String, on: Boolean) { if (id == flash) torch = on } }
    fun start() { runCatching { cam.registerTorchCallback(cb, Handler(Looper.getMainLooper())) }; refresh() }
    fun stop() { runCatching { cam.unregisterTorchCallback(cb) } }
    fun refresh() {
        volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1).toFloat()
        brightness = Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
        dnd = nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { battery = it.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / it.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1); charging = it.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0 }
    }
    fun setTorch(on: Boolean): Boolean { val f = flash ?: run { say("Ce téléphone n’a pas de lampe"); return false }; return runCatching { cam.setTorchMode(f, on) }.onFailure { say("La lampe est utilisée par une autre app") }.isSuccess }
    fun changeVolume(v: Float) { runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(v * audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), 0) }; volume = v }
    fun changeBrightness(v: Float) {
        if (!Settings.System.canWrite(c)) { go(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}"))); say("Autorise NEXORA à régler la luminosité"); return }
        Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0); Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (v * 255).toInt().coerceIn(3, 255)); brightness = v
    }
    fun toggleDnd() { if (!nm.isNotificationPolicyAccessGranted) { go(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); return }; nm.setInterruptionFilter(if (dnd) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY); dnd = !dnd }
    fun go(i: Intent): Boolean = try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { say("Aucune app ne peut faire ça sur ce téléphone"); false }
    fun say(t: String) = Toast.makeText(c, t, Toast.LENGTH_SHORT).show()
}
