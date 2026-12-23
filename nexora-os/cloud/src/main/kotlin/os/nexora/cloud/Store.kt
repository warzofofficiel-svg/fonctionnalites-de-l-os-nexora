package os.nexora.cloud

import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.sql.DriverManager
import java.sql.ResultSet
import java.util.UUID
import kotlin.io.path.*

class ApiError(val status: Int, val code: String, message: String) : Exception(message)
class Session(val id: String, val userId: String)

/** Toutes les données d'un déploiement : une base SQLite et un dossier de fichiers chiffrés. */
class Store(dir: Path, private val vault: Vault, private val quota: Long, private val now: () -> Long) : AutoCloseable {
    private val blobs = dir.resolve("blobs").createDirectories()
    private val db = DriverManager.getConnection("jdbc:sqlite:${dir.resolve("nexora.db")}")

    init {
        db.createStatement().use { s ->
            listOf(
                "PRAGMA journal_mode=WAL", "PRAGMA foreign_keys=ON", "PRAGMA busy_timeout=5000", "PRAGMA secure_delete=ON",
                "CREATE TABLE IF NOT EXISTS users(id TEXT PRIMARY KEY, email TEXT UNIQUE NOT NULL, password TEXT NOT NULL, rev INTEGER NOT NULL DEFAULT 0, created INTEGER NOT NULL)",
                "CREATE TABLE IF NOT EXISTS sessions(id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users ON DELETE CASCADE, device TEXT NOT NULL, access TEXT UNIQUE NOT NULL, access_exp INTEGER NOT NULL, refresh TEXT UNIQUE NOT NULL, old_refresh TEXT, refresh_exp INTEGER NOT NULL, created INTEGER NOT NULL, seen INTEGER NOT NULL)",
                "CREATE INDEX IF NOT EXISTS old_refresh ON sessions(old_refresh)",
                "CREATE TABLE IF NOT EXISTS items(user_id TEXT NOT NULL REFERENCES users ON DELETE CASCADE, collection TEXT NOT NULL, id TEXT NOT NULL, rev INTEGER NOT NULL, data BLOB, PRIMARY KEY(user_id,collection,id))",
                "CREATE INDEX IF NOT EXISTS items_rev ON items(user_id,rev)",
                "CREATE TABLE IF NOT EXISTS files(id TEXT PRIMARY KEY, user_id TEXT NOT NULL REFERENCES users ON DELETE CASCADE, name BLOB NOT NULL, mime TEXT NOT NULL, size INTEGER NOT NULL, sha256 TEXT NOT NULL, created INTEGER NOT NULL)",
            ).forEach(s::execute)
        }
    }

    private fun exec(sql: String, vararg a: Any?): Int = synchronized(db) { db.prepareStatement(sql).use { p -> a.forEachIndexed { i, v -> p.setObject(i + 1, v) }; p.executeUpdate() } }
    private fun <T> rows(sql: String, vararg a: Any?, map: (ResultSet) -> T): List<T> = synchronized(db) {
        db.prepareStatement(sql).use { p -> a.forEachIndexed { i, v -> p.setObject(i + 1, v) }; p.executeQuery().use { r -> buildList { while (r.next()) add(map(r)) } } }
    }
    private fun <T> tx(f: () -> T): T = synchronized(db) {
        db.autoCommit = false
        try { f().also { db.commit() } } catch (e: Throwable) { db.rollback(); throw e } finally { db.autoCommit = true }
    }

    // --- comptes et appareils
    fun createUser(email: String, password: String): String {
        val id = UUID.randomUUID().toString()
        if (exec("INSERT OR IGNORE INTO users(id,email,password,created) VALUES(?,?,?,?)", id, email, password, now()) == 0) throw ApiError(409, "email_taken", "Un compte existe déjà avec cette adresse")
        return id
    }
    fun credentials(email: String) = rows("SELECT id,password FROM users WHERE email=?", email) { it.getString(1) to it.getString(2) }.firstOrNull()
    fun passwordOf(user: String) = rows("SELECT password FROM users WHERE id=?", user) { it.getString(1) }.first()
    fun emailOf(user: String) = rows("SELECT email FROM users WHERE id=?", user) { it.getString(1) }.first()
    fun changePassword(user: String, hash: String, keep: String) = tx { exec("UPDATE users SET password=? WHERE id=?", hash, user); exec("DELETE FROM sessions WHERE user_id=? AND id<>?", user, keep) }
    fun deleteUser(user: String) {
        val ids = rows("SELECT id FROM files WHERE user_id=?", user) { it.getString(1) }
        exec("DELETE FROM users WHERE id=?", user)
        ids.forEach { blobs.resolve(it).deleteIfExists() }
    }

    fun openSession(user: String, device: String): Tokens {
        val t = Tokens(newToken(), newToken(), ACCESS_MS / 1000, UUID.randomUUID().toString())
        exec("INSERT INTO sessions VALUES(?,?,?,?,?,?,NULL,?,?,?)", t.deviceId, user, device, tokenHash(t.accessToken), now() + ACCESS_MS, tokenHash(t.refreshToken), now() + REFRESH_MS, now(), now())
        return t
    }
    /** Chaque jeton de renouvellement sert une fois. S'il revient, il a fuité : la session est fermée. */
    fun refresh(token: String): Tokens {
        val h = tokenHash(token)
        val fresh = tx {
            val id = rows("SELECT id FROM sessions WHERE refresh=? AND refresh_exp>?", h, now()) { it.getString(1) }.firstOrNull()
            if (id == null) { exec("DELETE FROM sessions WHERE old_refresh=?", h); null }
            else Tokens(newToken(), newToken(), ACCESS_MS / 1000, id).also {
                exec("UPDATE sessions SET access=?,access_exp=?,refresh=?,old_refresh=?,refresh_exp=?,seen=? WHERE id=?", tokenHash(it.accessToken), now() + ACCESS_MS, tokenHash(it.refreshToken), h, now() + REFRESH_MS, now(), id)
            }
        }
        return fresh ?: throw ApiError(401, "invalid_token", "Reconnecte-toi")
    }
    fun session(access: String) = rows("SELECT id,user_id FROM sessions WHERE access=? AND access_exp>?", tokenHash(access), now()) { Session(it.getString(1), it.getString(2)) }.firstOrNull()
    fun devices(s: Session) = rows("SELECT id,device,created,seen FROM sessions WHERE user_id=? AND refresh_exp>? ORDER BY seen DESC", s.userId, now()) { Device(it.getString(1), it.getString(2), it.getLong(3), it.getLong(4), it.getString(1) == s.id) }
    fun revoke(user: String, id: String) = exec("DELETE FROM sessions WHERE user_id=? AND id=?", user, id) > 0

    // --- synchronisation : chaque modification reçoit un numéro croissant propre au compte
    fun sync(user: String, r: SyncRequest): SyncResponse = tx {
        val conflicts = mutableListOf<Item>()
        for (c in r.changes) {
            val current = rows("SELECT rev,data FROM items WHERE user_id=? AND collection=? AND id=?", user, c.collection, c.id) { item(user, c.collection, c.id, it.getLong(1), it.getBytes(2)) }.firstOrNull()
            if ((current?.rev ?: 0) != c.baseRev) { conflicts += current ?: Item(c.collection, c.id, 0, null); continue }
            exec("UPDATE users SET rev=rev+1 WHERE id=?", user)
            val blob = c.data?.let { vault.seal(it.toByteArray(), "$user/${c.collection}/${c.id}") }
            exec("INSERT INTO items(user_id,collection,id,rev,data) VALUES(?,?,?,(SELECT rev FROM users WHERE id=?),?) ON CONFLICT DO UPDATE SET rev=excluded.rev,data=excluded.data", user, c.collection, c.id, user, blob)
        }
        val l = rows("SELECT collection,id,rev,data FROM items WHERE user_id=? AND rev>? ORDER BY rev LIMIT ${PAGE + 1}", user, r.since) { item(user, it.getString(1), it.getString(2), it.getLong(3), it.getBytes(4)) }
        val page = l.take(PAGE)
        SyncResponse(page.lastOrNull()?.rev ?: r.since, page, conflicts, l.size > PAGE)
    }
    private fun item(user: String, c: String, id: String, rev: Long, b: ByteArray?) = Item(c, id, rev, b?.let { String(vault.open(it, "$user/$c/$id")) })

    // --- fichiers
    fun used(user: String) = rows("SELECT COALESCE(SUM(size),0) FROM files WHERE user_id=?", user) { it.getLong(1) }.first()
    fun files(user: String) = rows("SELECT id,name,mime,size,sha256,created FROM files WHERE user_id=? ORDER BY created DESC", user) { file(user, it) }
    fun file(user: String, id: String) = rows("SELECT id,name,mime,size,sha256,created FROM files WHERE user_id=? AND id=?", user, id) { file(user, it) }.firstOrNull() ?: throw ApiError(404, "not_found", "Fichier introuvable")
    private fun file(user: String, r: ResultSet) = r.getString(1).let { CloudFile(it, String(vault.open(r.getBytes(2), "$user/$it/name")), r.getString(3), r.getLong(4), r.getString(5), r.getLong(6)) }

    fun upload(user: String, name: String, mime: String, input: InputStream): CloudFile {
        val id = UUID.randomUUID().toString(); val tmp = blobs.resolve("$id.part"); val md = MessageDigest.getInstance("SHA-256")
        var size = 0L
        val room = quota - used(user)
        try {
            tmp.outputStream().buffered().use { o -> vault.sealStream(input, o, "$user/$id") { size += it.size; if (size > room) throw full(); md.update(it) } }
            val f = CloudFile(id, name, mime, size, md.digest().hex(), now())
            tx {
                if (used(user) + size > quota) throw full() // deux envois en parallèle
                exec("INSERT INTO files VALUES(?,?,?,?,?,?,?)", id, user, vault.seal(name.toByteArray(), "$user/$id/name"), mime, size, f.sha256, f.created)
                Files.move(tmp, blobs.resolve(id))
            }
            return f
        } finally { tmp.deleteIfExists() }
    }
    private fun full() = ApiError(413, "quota_exceeded", "Espace NEXORA Cloud plein")
    fun download(user: String, id: String, out: OutputStream) = blobs.resolve(id).inputStream().buffered().use { vault.openStream(it, out, "$user/$id") }
    fun deleteFile(user: String, id: String) { if (exec("DELETE FROM files WHERE user_id=? AND id=?", user, id) == 0) throw ApiError(404, "not_found", "Fichier introuvable"); blobs.resolve(id).deleteIfExists() }
    override fun close() = db.close()

    private companion object { const val ACCESS_MS = 15 * 60_000L; const val REFRESH_MS = 60 * 86_400_000L; const val PAGE = 500 }
}
