package os.nexora

import android.content.Context
import android.security.keystore.*
import android.util.Base64
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*
import org.json.*
import java.io.*
import java.net.*
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

class CloudException(val status: Int, message: String) : Exception(message)
class CloudFile(val id: String, val name: String, val mime: String, val size: Long)
class CloudDevice(val id: String, val name: String, val current: Boolean)
class Account(val email: String, val used: Long, val quota: Long)
class SyncItem(val collection: String, val id: String, val rev: Long, val data: String?)

interface Sealer { fun seal(s: String): String; fun open(s: String): String }
/** Clé matérielle d'Android : les jetons ne sont lisibles que par cette app, sur ce téléphone. */
object KeystoreSealer : Sealer {
    private fun key(): SecretKey = KeyStore.getInstance("AndroidKeyStore").run { load(null); getKey("nexora-cloud", null) as SecretKey? } ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
        init(KeyGenParameterSpec.Builder("nexora-cloud", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes("GCM").setEncryptionPaddings("NoPadding").build()); generateKey() }
    override fun seal(s: String) = Cipher.getInstance("AES/GCM/NoPadding").run { init(Cipher.ENCRYPT_MODE, key()); Base64.encodeToString(iv + doFinal(s.toByteArray()), Base64.NO_WRAP) }
    override fun open(s: String) = Base64.decode(s, 0).let { b -> Cipher.getInstance("AES/GCM/NoPadding").run { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)); String(doFinal(b, 12, b.size - 12)) } }
}

/** Client NEXORA Cloud. Renouvelle seul sa session ; une seule demande de renouvellement à la fois. */
class Cloud(c: Context, private val sealer: Sealer = KeystoreSealer) {
    private val p = c.getSharedPreferences("cloud", Context.MODE_PRIVATE); private val lock = Mutex()
    val signedIn get() = p.contains("refresh")
    var server: String get() = p.getString("server", "")!!; set(v) = p.edit().putString("server", v.trim().trimEnd('/').let { if (it.isEmpty() || "://" in it) it else "https://$it" }).apply()
    private var access: String? = null

    private class Reply(val status: Int, val body: String)
    private suspend fun http(method: String, path: String, token: String?, json: JSONObject? = null, upload: Pair<String, InputStream>? = null, sink: OutputStream? = null) = withContext(Dispatchers.IO) {
        if (server.isEmpty()) throw CloudException(0, "Entre l’adresse de ton serveur NEXORA Cloud")
        try {
            val h = URL(server + path).openConnection() as HttpURLConnection
            try {
                h.requestMethod = method; h.connectTimeout = 10_000; h.readTimeout = 60_000; h.instanceFollowRedirects = false; token?.let { h.setRequestProperty("Authorization", "Bearer $it") }
                if (json != null) { h.doOutput = true; h.setRequestProperty("Content-Type", "application/json"); h.outputStream.use { it.write(json.toString().toByteArray()) } }
                if (upload != null) { h.doOutput = true; h.setChunkedStreamingMode(1 shl 16); h.setRequestProperty("Content-Type", upload.first); h.outputStream.use { upload.second.copyTo(it) } }
                val ok = h.responseCode in 200..299
                if (ok && sink != null) { h.inputStream.use { it.copyTo(sink) }; Reply(h.responseCode, "") } else Reply(h.responseCode, (if (ok) h.inputStream else h.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty())
            } finally { h.disconnect() }
        } catch (e: IOException) { throw CloudException(0, "Serveur injoignable. Vérifie l’adresse et ta connexion.") }
    }
    private fun check(r: Reply): Reply { if (r.status !in 200..299) throw CloudException(r.status, runCatching { JSONObject(r.body).getString("message") }.getOrDefault("Erreur ${r.status}")); return r }
    private fun keep(r: Reply) { val o = JSONObject(r.body); access = o.getString("accessToken"); p.edit().putString("refresh", sealer.seal(o.getString("refreshToken"))).apply() }
    private suspend fun renew(old: String?): String = lock.withLock {
        access?.takeIf { it != old } ?: run {
            val r = http("POST", "/v1/sessions/refresh", null, JSONObject().put("refreshToken", sealer.open(p.getString("refresh", null) ?: throw CloudException(401, "Connecte-toi"))))
            if (r.status == 401) forget(); keep(check(r)); access!!
        }
    }
    private suspend fun call(method: String, path: String, json: JSONObject? = null, upload: Pair<String, () -> InputStream>? = null, sink: OutputStream? = null): String {
        var t = access ?: renew(null); suspend fun go() = upload?.second?.invoke().let { s -> try { http(method, path, t, json, s?.let { upload!!.first to it }, sink) } finally { s?.close() } }
        var r = go(); if (r.status == 401) { t = renew(t); r = go() }; return check(r).body
    }
    private fun forget() { access = null; p.edit().remove("refresh").remove("cursor").apply() }

    suspend fun signIn(email: String, password: String, device: String, create: Boolean) = keep(check(http("POST", if (create) "/v1/accounts" else "/v1/sessions", null, JSONObject().put("email", email).put("password", password).put("device", device))))
    suspend fun signOut() { try { devices().firstOrNull { it.current }?.let { revoke(it.id) } } catch (_: CloudException) { } finally { forget() } }
    suspend fun account() = JSONObject(call("GET", "/v1/account")).let { Account(it.getString("email"), it.getLong("used"), it.getLong("quota")) }
    suspend fun devices() = JSONArray(call("GET", "/v1/devices")).map { CloudDevice(it.getString("id"), it.getString("name"), it.getBoolean("current")) }
    suspend fun revoke(id: String) { call("DELETE", "/v1/devices/$id") }
    suspend fun files() = JSONArray(call("GET", "/v1/files")).map { CloudFile(it.getString("id"), it.getString("name"), it.getString("mime"), it.getLong("size")) }
    suspend fun upload(name: String, mime: String, open: () -> InputStream) { call("POST", "/v1/files?name=" + URLEncoder.encode(name, "UTF-8"), upload = mime to open) }
    suspend fun download(id: String, to: OutputStream) { call("GET", "/v1/files/$id", sink = to) }
    suspend fun delete(id: String) { call("DELETE", "/v1/files/$id") }

    /** Synchronise un document. Règle : si le cloud a changé entre-temps, c'est lui qui gagne. Renvoie la version à appliquer. */
    suspend fun syncDoc(collection: String, id: String, rev: Long, local: String, changed: Boolean): SyncItem? {
        suspend fun push(base: Long, data: String?): Pair<List<SyncItem>, List<SyncItem>> {
            val c = JSONArray(); if (data != null) c.put(JSONObject().put("collection", collection).put("id", id).put("baseRev", base).put("data", data))
            var since = rev; val all = mutableListOf<SyncItem>(); val bad = mutableListOf<SyncItem>(); var body = JSONObject().put("since", since).put("changes", c)
            while (true) { val o = JSONObject(call("POST", "/v1/sync", body)); all += o.getJSONArray("items").items(); bad += o.getJSONArray("conflicts").items(); since = o.getLong("cursor"); if (!o.getBoolean("hasMore")) break; body = JSONObject().put("since", since) }
            return all to bad
        }
        fun List<SyncItem>.mine() = lastOrNull { it.collection == collection && it.id == id }
        val (all, bad) = push(rev, if (changed) local else null)
        val r = bad.mine() ?: all.mine()
        return if (r == null && rev == 0L) push(0, local).first.mine() else r
    }
    private fun JSONArray.items() = map { SyncItem(it.getString("collection"), it.getString("id"), it.getLong("rev"), if (it.isNull("data")) null else it.getString("data")) }
}
fun <T> JSONArray.map(f: (JSONObject) -> T): List<T> = List(length()) { f(getJSONObject(it)) }
