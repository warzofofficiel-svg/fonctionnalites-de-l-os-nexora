package os.nexora

import android.app.role.RoleManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp

class SettingsActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)
    private val ask = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }; private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { nexora.prefs.putWake(it) }
    override fun onResume() { super.onResume(); tick++ }
    override fun onCreate(b: Bundle?) { enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); super.onCreate(b); setContent { SettingsScreen(this, tick, { ask.launch(it) }, { mic.launch(android.Manifest.permission.RECORD_AUDIO) }) } }
}
@Composable fun SettingsScreen(a: SettingsActivity, tick: Int, ask: (Intent) -> Unit, mic: () -> Unit) = Screen("Settings", a::finish) {
    val app = a.nexora; val p = app.prefs; val sys = remember { SystemControls(a) }; fun open(x: String) { sys.go(Intent(x)) }
    val role = remember { a.getSystemService(RoleManager::class.java) }; val home = remember(tick) { role?.isRoleHeld(RoleManager.ROLE_HOME) == true }
    if (!home) { Group(null) { Item("Utiliser NEXORA comme accueil", "Le bouton Accueil ouvrira NEXORA. Tu peux revenir en arrière ici, quand tu veux.", { if (role?.isRoleAvailable(RoleManager.ROLE_HOME) == true) ask(role.createRequestRoleIntent(RoleManager.ROLE_HOME)) else open(Settings.ACTION_HOME_SETTINGS) }) } }
    Group("Accueil") {
        Item("Fond NEXORA vivant", "Sinon, le fond d’écran du téléphone") { Switch(p.living, "Fond NEXORA vivant") { p.putLiving(it) } }
        Item("Choisir un fond d’écran", onClick = { p.putLiving(false); sys.go(Intent(Intent.ACTION_SET_WALLPAPER)) })
        Item("Logos NEXORA", "Pour les apps compatibles, à partir d’Android 13") { Switch(p.themed, "Logos NEXORA") { p.putThemed(it); app.apps.reload() } }
        if (home) Item("Changer d’accueil", onClick = { open(Settings.ACTION_HOME_SETTINGS) })
    }
    Group("NEXORA AI") { Item("Répondre à « Nexora »", "Seulement quand l’accueil est affiché. Le service vocal du téléphone peut envoyer le son sur Internet.") { Switch(p.wake, "Répondre à Nexora") { on -> if (!on) p.putWake(false) else if (a.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) p.putWake(true) else mic() } } }
    Group("NEXORA Cloud") { Item(if (app.cloud.signedIn) "Compte connecté" else "Se connecter", "Sauvegarde et synchronisation", { sys.go(Intent(a, CloudActivity::class.java)) }) }
    Group("Téléphone") {
        Item("Internet", onClick = { open(Settings.ACTION_WIRELESS_SETTINGS) }); Item("Bluetooth", onClick = { open(Settings.ACTION_BLUETOOTH_SETTINGS) }); Item("Écran", onClick = { open(Settings.ACTION_DISPLAY_SETTINGS) }); Item("Son", onClick = { open(Settings.ACTION_SOUND_SETTINGS) })
        Item("Apps et permissions", onClick = { open(Settings.ACTION_APPLICATION_SETTINGS) }); Item("Sécurité", onClick = { open(Settings.ACTION_SECURITY_SETTINGS) }); Item("Tous les réglages Android", onClick = { open(Settings.ACTION_SETTINGS) })
    }
    Group("À propos") { Item("NEXORA OS 0.1", "Un écran d’accueil et des apps pour Android. Le système complet, basé sur AOSP, est en préparation.") {} }
}
