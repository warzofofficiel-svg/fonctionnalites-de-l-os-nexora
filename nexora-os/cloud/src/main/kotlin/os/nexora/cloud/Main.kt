package os.nexora.cloud

import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.bodylimit.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.jvm.javaio.*
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Path
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlin.system.exitProcess

@Serializable data class Credentials(val email: String, val password: String, val device: String = "Appareil NEXORA") { override fun toString() = "Credentials" }
@Serializable data class Refresh(val refreshToken: String)
@Serializable data class Tokens(val accessToken: String, val refreshToken: String, val expiresIn: Long, val deviceId: String)
@Serializable data class PasswordChange(val current: String, val new: String)
@Serializable data class PasswordCheck(val password: String)
@Serializable data class Account(val email: String, val used: Long, val quota: Long)
@Serializable data class Device(val id: String, val name: String, val created: Long, val seen: Long, val current: Boolean)
@Serializable data class Change(val collection: String, val id: String, val baseRev: Long = 0, val data: String? = null)
@Serializable data class SyncRequest(val since: Long = 0, val changes: List<Change> = emptyList())
@Serializable data class Item(val collection: String, val id: String, val rev: Long, val data: String?)
@Serializable data class SyncResponse(val cursor: Long, val items: List<Item>, val conflicts: List<Item>, val hasMore: Boolean)
@Serializable data class CloudFile(val id: String, val name: String, val mime: String, val size: Long, val sha256: String, val created: Long)
@Serializable data class Problem(val code: String, val message: String)

class Config(val dir: Path, val masterKey: ByteArray, val quota: Long = 5L shl 30, val iterations: Int = 600_000, val trustProxy: Boolean = false, val now: () -> Long = System::currentTimeMillis)

/** Limite les essais par clé sur une fenêtre de 15 minutes. */
class Limiter(private val now: () -> Long) {
    private val hits = ConcurrentHashMap<String, List<Long>>()
    fun check(key: String, max: Int) {
        val t = now() - 900_000
        if (hits.size > 50_000) hits.entries.removeIf { it.value.last() < t }
        if (hits.compute(key) { _, l -> (l.orEmpty().filter { it > t } + now()).takeLast(max + 1) }!!.size > max) throw ApiError(429, "slow_down", "Trop d’essais. Attends 15 minutes.")
    }
    fun clear(key: String) { hits.remove(key) }
}

fun Application.nexoraCloud(c: Config) {
    val store = Store(c.dir, Vault(c.masterKey), c.quota, c.now); val passwords = Passwords(c.iterations); val limit = Limiter(c.now)
    monitor.subscribe(ApplicationStopped) { store.close() }
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; encodeDefaults = true }) }
    // Les fichiers sont limités par l'espace du compte ; tout le reste à 4 Mo.
    install(RequestBodyLimit) { bodyLimit { if (it.request.path() == "/v1/files") Long.MAX_VALUE else 4L shl 20 } }
    install(StatusPages) {
        exception<ApiError> { call, e -> call.respond(HttpStatusCode.fromValue(e.status), Problem(e.code, e.message!!)) }
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest, Problem("bad_request", "Requête invalide")) }
        exception<PayloadTooLargeException> { call, _ -> call.respond(HttpStatusCode.PayloadTooLarge, Problem("too_large", "Requête trop grande")) }
        exception<Throwable> { call, e -> call.application.environment.log.error("Erreur interne", e); call.respond(HttpStatusCode.InternalServerError, Problem("internal", "Erreur du serveur")) }
    }
    fun ApplicationCall.ip() = (if (c.trustProxy) request.header("X-Forwarded-For")?.substringAfterLast(',')?.trim() else null) ?: request.origin.remoteAddress
    fun ApplicationCall.auth() = request.header("Authorization")?.removePrefix("Bearer ")?.let(store::session) ?: throw ApiError(401, "invalid_token", "Reconnecte-toi")
    fun strong(p: String) { if (p.length !in 10..200) throw ApiError(400, "weak_password", "Choisis un mot de passe de 10 caractères ou plus") }
    fun label(s: String, max: Int, what: String) = s.filter { !it.isISOControl() }.trim().also { if (it.isEmpty() || it.length > max) throw ApiError(400, "bad_request", "$what invalide") }

    routing {
        get("/health") { call.respondText("ok") }
        route("/v1") {
            run {
                post("/accounts") {
                    val r = call.receive<Credentials>(); limit.check("new:${call.ip()}", 20)
                    val email = r.email.trim().lowercase()
                    if (email.length > 254 || !Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+").matches(email)) throw ApiError(400, "bad_email", "Adresse e-mail invalide")
                    strong(r.password); val device = label(r.device, 80, "Nom d’appareil")
                    val hash = withContext(Dispatchers.Default) { passwords.hash(r.password) }
                    call.respond(HttpStatusCode.Created, store.openSession(store.createUser(email, hash), device))
                }
                post("/sessions") {
                    val r = call.receive<Credentials>(); val email = r.email.trim().lowercase(); val key = "login:$email:${call.ip()}"
                    limit.check(key, 10); limit.check("ip:${call.ip()}", 100); limit.check("mail:$email", 200)
                    val u = store.credentials(email)
                    if (r.password.length > 200 || !withContext(Dispatchers.Default) { passwords.verify(r.password, u?.second) }) throw ApiError(401, "bad_credentials", "Adresse ou mot de passe incorrect")
                    limit.clear(key); call.respond(store.openSession(u!!.first, label(r.device, 80, "Nom d’appareil")))
                }
                post("/sessions/refresh") { call.respond(store.refresh(call.receive<Refresh>().refreshToken)) }
                get("/account") { val s = call.auth(); call.respond(Account(store.emailOf(s.userId), store.used(s.userId), c.quota)) }
                post("/account/password") {
                    val s = call.auth(); val r = call.receive<PasswordChange>(); strong(r.new); limit.check("pw:${s.userId}", 10)
                    val ok = withContext(Dispatchers.Default) { passwords.verify(r.current, store.passwordOf(s.userId)) }
                    if (!ok) throw ApiError(403, "bad_credentials", "Mot de passe actuel incorrect")
                    store.changePassword(s.userId, withContext(Dispatchers.Default) { passwords.hash(r.new) }, s.id); call.respond(HttpStatusCode.NoContent)
                }
                post("/account/delete") {
                    val s = call.auth(); limit.check("pw:${s.userId}", 10); val p = call.receive<PasswordCheck>().password
                    if (!withContext(Dispatchers.Default) { passwords.verify(p, store.passwordOf(s.userId)) }) throw ApiError(403, "bad_credentials", "Mot de passe incorrect")
                    store.deleteUser(s.userId); call.respond(HttpStatusCode.NoContent)
                }
                get("/devices") { call.respond(store.devices(call.auth())) }
                delete("/devices/{id}") { val s = call.auth(); if (!store.revoke(s.userId, call.parameters["id"]!!)) throw ApiError(404, "not_found", "Appareil introuvable"); call.respond(HttpStatusCode.NoContent) }
                post("/sync") {
                    val s = call.auth(); val r = call.receive<SyncRequest>()
                    if (r.changes.size > 500 || r.changes.any { it.collection.length !in 1..64 || it.id.length !in 1..200 || (it.data?.length ?: 0) > 256_000 }) throw ApiError(400, "bad_request", "Modifications invalides")
                    call.respond(store.sync(s.userId, r))
                }
            }
            get("/files") { call.respond(store.files(call.auth().userId)) }
            post("/files") {
                val s = call.auth(); val name = label(call.request.queryParameters["name"].orEmpty(), 255, "Nom de fichier"); val mime = call.request.contentType().withoutParameters().toString()
                val body = call.receiveChannel()
                call.respond(HttpStatusCode.Created, withContext(Dispatchers.IO) { store.upload(s.userId, name, mime, body.toInputStream()) })
            }
            get("/files/{id}") {
                val s = call.auth(); val f = store.file(s.userId, call.parameters["id"]!!)
                call.response.header("X-Content-Type-Options", "nosniff"); call.response.header("Content-Disposition", "attachment"); call.response.header("X-Nexora-Sha256", f.sha256)
                call.respondOutputStream(ContentType.parse(f.mime), contentLength = f.size) { store.download(s.userId, f.id, this) }
            }
            delete("/files/{id}") { store.deleteFile(call.auth().userId, call.parameters["id"]!!); call.respond(HttpStatusCode.NoContent) }
        }
    }
}

fun main() {
    val env = System.getenv()
    val key = env["NEXORA_MASTER_KEY"]?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
    if (key?.size != 32) { System.err.println("NEXORA_MASTER_KEY manquante ou invalide. Crée-la une fois avec : openssl rand -base64 32\nGarde-la en lieu sûr : sans elle, les données sont illisibles."); exitProcess(1) }
    val c = Config(Path.of(env["NEXORA_DATA"] ?: "data"), key, (env["NEXORA_QUOTA_GB"]?.toLong() ?: 5) shl 30, trustProxy = env["NEXORA_TRUST_PROXY"] == "1")
    embeddedServer(Netty, port = env["PORT"]?.toInt() ?: 8080, host = env["HOST"] ?: "127.0.0.1") { nexoraCloud(c) }.start(wait = true)
}
