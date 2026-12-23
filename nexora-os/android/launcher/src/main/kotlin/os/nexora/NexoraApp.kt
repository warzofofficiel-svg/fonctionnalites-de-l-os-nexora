package os.nexora

import android.app.*
import android.content.*
import android.content.pm.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.service.notification.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.*
import org.json.*

class NexoraApp : Application() {
    val prefs by lazy { Prefs(this) }; val apps by lazy { Apps(this) }; val cloud by lazy { Cloud(this) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var syncing = false
    /** Envoie et reçoit la disposition de l'accueil. Silencieux : l'app Cloud montre les erreurs quand on y est. */
    suspend fun sync() {
        if (syncing || !cloud.signedIn) return; syncing = true
        try {
            val sent = prefs.export(); val r = cloud.syncDoc("launcher", "home", prefs.rev, sent, prefs.dirty)
            if (r != null) { val editedSince = prefs.export() != sent; if (!editedSince && r.data != null && r.data != sent) prefs.import(r.data!!); prefs.synced(r.rev, stillDirty = editedSince) }
            else if (prefs.export() == sent) prefs.synced(prefs.rev, false)
        } finally { syncing = false }
    }
}
val Context.nexora get() = applicationContext as NexoraApp

/** Réglages du launcher, observés par l'interface et synchronisés avec NEXORA Cloud. */
class Prefs(c: Context) {
    private val p = c.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    var home by mutableStateOf<List<String>?>(null); private set
    var dock by mutableStateOf<List<String>?>(null); private set
    var living by mutableStateOf(true); private set
    var themed by mutableStateOf(true); private set
    var wake by mutableStateOf(p.getBoolean("wake", false)); private set // propre à l'appareil : jamais synchronisé
    val rev get() = p.getLong("rev", 0); val dirty get() = p.getBoolean("dirty", false)
    init { p.getString("doc", null)?.let(::read) }
    private fun read(s: String) = JSONObject(s).let { o -> home = o.optJSONArray("home")?.list(); dock = o.optJSONArray("dock")?.list(); living = o.optBoolean("living", true); themed = o.optBoolean("themed", true) }
    fun export() = JSONObject().put("home", home?.let(::JSONArray)).put("dock", dock?.let(::JSONArray)).put("living", living).put("themed", themed).toString()
    fun import(s: String) { read(s); p.edit().putString("doc", export()).apply() }
    fun synced(rev: Long, stillDirty: Boolean) = p.edit().putLong("rev", rev).putBoolean("dirty", stillDirty).apply()
    fun forgetSync() = synced(0, false)
    private fun save() = p.edit().putString("doc", export()).putBoolean("dirty", true).apply()
    /** Première ouverture : on propose des apps présentes, sans marquer le document comme modifié. */
    fun defaults(h: List<String>, d: List<String>) { if (home == null) home = h; if (dock == null) dock = d; p.edit().putString("doc", export()).apply() }
    fun putHome(l: List<String>) { home = l.distinct(); save() }
    fun putDock(l: List<String>) { dock = l.distinct().take(4); save() }
    fun putLiving(b: Boolean) { living = b; save() }
    fun putThemed(b: Boolean) { themed = b; save() }
    fun putWake(b: Boolean) { wake = b; p.edit().putBoolean("wake", b).apply() }
    var widgets: List<Int> get() = p.getString("widgets", "")!!.split(",").mapNotNull { it.toIntOrNull() }; set(v) = p.edit().putString("widgets", v.joinToString(",")).apply()
    private fun JSONArray.list() = List(length()) { getString(it) }
}

class AppInfo(val key: String, val label: String, val pkg: String, val component: ComponentName, val user: UserHandle, val icon: ImageBitmap)

/** Apps réellement installées, tenues à jour quand on en ajoute ou en retire. */
class Apps(private val c: Context) {
    private val la = c.getSystemService(LauncherApps::class.java); private var job: Job? = null
    var all by mutableStateOf<List<AppInfo>>(emptyList()); private set
    fun find(key: String) = all.find { it.key == key }
    init {
        la.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(p: String, u: UserHandle) = reload(); override fun onPackageAdded(p: String, u: UserHandle) = reload(); override fun onPackageChanged(p: String, u: UserHandle) = reload()
            override fun onPackagesAvailable(p: Array<String>, u: UserHandle, r: Boolean) = reload(); override fun onPackagesUnavailable(p: Array<String>, u: UserHandle, r: Boolean) = reload()
        }, Handler(Looper.getMainLooper())); reload()
    }
    fun reload() { job?.cancel(); job = c.nexora.scope.launch { set(withContext(Dispatchers.Default) { load() }) } }
    fun set(l: List<AppInfo>) {
        all = l; if (l.isEmpty()) return
        fun pick(vararg w: String) = w.firstNotNullOfOrNull { x -> l.find { x in it.pkg.lowercase() }?.key }
        val dock = listOfNotNull(pick("dialer", "phone"), pick("messaging", "whatsapp"), pick("camera"), pick("chrome", "browser")).distinct()
        c.nexora.prefs.defaults(l.filter { it.pkg == c.packageName }.map { it.key } + l.filter { it.pkg != c.packageName && it.key !in dock }.take(6).map { it.key }, dock)
    }
    private fun load(): List<AppInfo> {
        val themed = c.nexora.prefs.themed; val me = Process.myUserHandle()
        return la.profiles.flatMap { u -> la.getActivityList(null, u).map { a ->
            AppInfo(a.componentName.flattenToString() + if (u == me) "" else "#${u.hashCode()}", a.label.toString(), a.componentName.packageName, a.componentName, u, art(a.getIcon(480), themed).asImageBitmap()) } }.sortedBy { plain(it.label) }
    }
    fun launch(a: AppInfo, o: Bundle? = null) = runCatching { la.startMainActivity(a.component, a.user, null, o) }.isSuccess
    fun details(a: AppInfo) = la.startAppDetailsActivity(a.component, a.user, null, null)
}

private val tile = android.graphics.LinearGradient(40f, 0f, 90f, 144f, intArrayOf(0xFF2B3F86.toInt(), 0xFF0C1536.toInt(), 0xFF04071A.toInt()), floatArrayOf(0f, .45f, 1f), android.graphics.Shader.TileMode.CLAMP)
/** Logo NEXORA : silhouette lumineuse sur verre sombre si l'app la fournit, sinon son icône d'origine en plein cadre. */
fun art(d: Drawable, themed: Boolean): Bitmap {
    val s = 144; val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val k = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val glow = RadialGradient(72f, 150f, 100f, 0xB02F74FF.toInt(), 0x002F74FF, android.graphics.Shader.TileMode.CLAMP)
    fun tile() { p.shader = tile; k.drawRect(0f, 0f, 144f, 144f, p); p.shader = glow; k.drawRect(0f, 0f, 144f, 144f, p) }
    val mono = if (themed && Build.VERSION.SDK_INT >= 33 && d is AdaptiveIconDrawable) d.monochrome else null
    fun Drawable.full() { setBounds(-s / 4, -s / 4, s + s / 4, s + s / 4); draw(k) }
    when {
        mono != null -> { tile(); val m = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val mk = Canvas(m); mono.mutate().setBounds(-s / 4, -s / 4, s + s / 4, s + s / 4); mono.draw(mk)
            mk.drawRect(0f, 0f, 144f, 144f, Paint().apply { shader = android.graphics.LinearGradient(0f, 34f, 0f, 112f, -1, 0xFF8FC2FF.toInt(), android.graphics.Shader.TileMode.CLAMP); xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }); k.drawBitmap(m, 0f, 0f, null) }
        d is AdaptiveIconDrawable -> { d.background?.full(); d.foreground?.full() }
        else -> { tile(); d.setBounds(22, 22, 122, 122); d.draw(k) }
    }
    return b
}

/** Notifications réelles, si l'utilisateur donne l'accès. */
class Notifications : NotificationListenerService() {
    override fun onListenerConnected() { me = this; refresh() }
    override fun onListenerDisconnected() { me = null; items = emptyList() }
    override fun onNotificationPosted(n: StatusBarNotification?) = refresh(); override fun onNotificationRemoved(n: StatusBarNotification?) = refresh()
    private fun refresh() { val l = runCatching { activeNotifications }.getOrNull().orEmpty().filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }.sortedByDescending { it.postTime }.map { n -> val e = n.notification.extras; Note(n.key, n.packageName, e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(), e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(), n.isClearable, n.notification.contentIntent) }.filter { it.title.isNotBlank() || it.text.isNotBlank() }; Handler(Looper.getMainLooper()).post { items = l } }
    companion object {
        private var me: Notifications? = null; var items by mutableStateOf<List<Note>>(emptyList())
        fun allowed(c: Context) = c.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(c, Notifications::class.java))
        fun dismiss(k: String) { me?.cancelNotification(k) }; fun clear() { me?.cancelAllNotifications() }
    }
}
class Note(val key: String, val pkg: String, val title: String, val text: String, val clearable: Boolean, val open: PendingIntent?)
