package os.nexora

import android.content.*
import android.net.Uri
import android.os.*
import android.provider.*
import android.text.format.Formatter
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

class CloudActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) { enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); super.onCreate(b); setContent { CloudScreen(nexora, ::finish) } }
}
@Composable fun CloudScreen(app: NexoraApp, close: () -> Unit) = Screen("Cloud", close) {
    var signed by remember { mutableStateOf(app.cloud.signedIn) }; var message by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    fun run(f: suspend () -> Unit) { if (busy) return; busy = true; message = null; scope.launch { try { f() } catch (e: CloudException) { message = e.message } catch (e: java.io.IOException) { message = "Fichier illisible" } finally { busy = false; signed = app.cloud.signedIn } } }
    message?.let { T(it, 16, 500, Nx.Red, Modifier.padding(bottom = 14.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
    if (signed) Signed(app, busy, ::run) else SignIn(app, busy, ::run)
}
@Composable private fun SignIn(app: NexoraApp, busy: Boolean, run: (suspend () -> Unit) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    var server by remember { mutableStateOf(app.cloud.server) }; var mail by remember { mutableStateOf("") }; var pw by remember { mutableStateOf("") }; var create by remember { mutableStateOf(false) }
    T("Retrouve ton accueil et tes photos sur tous tes téléphones NEXORA.", 17, 450, Nx.Soft, Modifier.padding(bottom = 8.dp))
    fun go() = run { app.cloud.server = server; app.cloud.signIn(mail, pw, "${Build.MANUFACTURER} ${Build.MODEL}", create); app.prefs.forgetSync(); app.sync() }
    Field(server, "Adresse du serveur", type = KeyboardType.Uri) { server = it }; Field(mail, "Adresse e-mail", type = KeyboardType.Email) { mail = it }; Field(pw, "Mot de passe", secret = true, action = ImeAction.Done, onDone = ::go) { pw = it }
    if (create) T("10 caractères au minimum.", 14, 450, Nx.Soft, Modifier.padding(start = 22.dp))
    Pill(if (busy) "Connexion" else if (create) "Créer mon compte" else "Se connecter", Modifier.fillMaxWidth(), true, !busy, ::go)
    Pill(if (create) "J’ai déjà un compte" else "Créer un compte", Modifier.fillMaxWidth()) { create = !create }
}
@Composable private fun Signed(app: NexoraApp, busy: Boolean, run: (suspend () -> Unit) -> Unit) {
    val c = app.cloud; var acc by remember { mutableStateOf<Account?>(null) }; var files by remember { mutableStateOf<List<CloudFile>>(emptyList()) }; var devices by remember { mutableStateOf<List<CloudDevice>>(emptyList()) }; var sure by remember { mutableStateOf<String?>(null) }; var status by remember { mutableStateOf<String?>(null) }
    suspend fun load() { acc = c.account(); files = c.files(); devices = c.devices() }
    LaunchedEffect(Unit) { run { app.sync(); load() } }
    fun send(l: List<Uri>) { if (l.isNotEmpty()) run { l.forEachIndexed { i, u -> status = "Envoi ${i + 1} sur ${l.size}"; try { val name = app.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Fichier"
        c.upload(name, app.contentResolver.getType(u) ?: "application/octet-stream") { app.contentResolver.openInputStream(u) ?: throw java.io.FileNotFoundException() } } finally { status = null } }; load() } }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { send(it) }; val docs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { send(it) }
    acc?.let { x -> Column(Modifier.fillMaxWidth().glass().padding(20.dp)) { T(x.email, 18, 600, lines = 1); T("${size(app, x.used)} utilisés sur ${size(app, x.quota)}", 15, 450, Color.White, Modifier.padding(top = 2.dp, bottom = 14.dp)); Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0x33FFFFFF))) { Box(Modifier.fillMaxHeight().fillMaxWidth((x.used.toFloat() / x.quota).coerceIn(.01f, 1f)).background(Color.White, CircleShape)) } } }
    Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) { Pill("Envoyer des photos", Modifier.weight(1.4f), true, !busy) { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }; Pill("Fichiers", Modifier.weight(1f), enabled = !busy) { docs.launch(arrayOf("*/*")) } }
    status?.let { T(it, 15, 500, Nx.Sky, Modifier.padding(16.dp, 12.dp)) }
    Group("Mes fichiers") { if (files.isEmpty()) Item(if (acc == null) "Chargement" else "Aucun fichier pour l’instant") {}; files.forEach { f -> key(f.id) { Item(f.name, size(app, f.size)) { Row {
        Tap(Ic.DOWN, "Télécharger ${f.name}") { run { saveToDownloads(app, f); status = "${f.name} est dans Téléchargements" } }; Tap(if (sure == f.id) Ic.CLOSE else Ic.TRASH, if (sure == f.id) "Confirmer la suppression" else "Supprimer ${f.name}", sure == f.id) { if (sure == f.id) run { c.delete(f.id); sure = null; load() } else { sure = f.id; status = "Touche encore pour supprimer ${f.name}" } } } } } } }
    Group("Mes appareils") { devices.forEach { d -> key(d.id) { Item(d.name, if (d.current) "Cet appareil" else null) { if (!d.current) Tap(Ic.CLOSE, "Déconnecter ${d.name}") { run { c.revoke(d.id); load() } } } } } }
    Spacer(Modifier.height(18.dp)); Pill("Se déconnecter", Modifier.fillMaxWidth()) { run { c.signOut(); app.prefs.forgetSync() } }
}
@Composable private fun Tap(g: String, label: String, hot: Boolean = false, f: () -> Unit) = Box(Modifier.size(46.dp).semantics { contentDescription = label }.press(onClick = f), Alignment.Center) { Glyph(g, 22.dp, if (hot) Nx.Red else Nx.Sky) }
private fun size(c: Context, n: Long) = Formatter.formatShortFileSize(c, n)
private suspend fun saveToDownloads(c: NexoraApp, f: CloudFile) {
    val r = c.contentResolver; val u = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply { put("_display_name", f.name); put("mime_type", f.mime); put("is_pending", 1) }) ?: throw java.io.IOException()
    try { r.openOutputStream(u)!!.use { c.cloud.download(f.id, it) }; r.update(u, ContentValues().apply { put("is_pending", 0) }, null, null) } catch (e: Exception) { r.delete(u, null, null); throw e }
}
