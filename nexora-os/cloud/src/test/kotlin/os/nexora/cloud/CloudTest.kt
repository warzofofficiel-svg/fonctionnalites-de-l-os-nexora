package os.nexora.cloud

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.*
import kotlin.random.Random
import kotlin.test.*

class CloudTest {
    private var time = 1_000_000L
    private val dir: Path = Files.createTempDirectory("nexora")
    private val pw = "motdepasse-solide"
    @AfterTest fun clean() { dir.toFile().deleteRecursively() }

    private fun cloud(quota: Long = 5L shl 20, f: suspend (HttpClient) -> Unit) = testApplication {
        application { nexoraCloud(Config(dir, ByteArray(32) { 7 }, quota, 1000, now = { time })) }
        f(createClient { install(ContentNegotiation) { json() } })
    }
    private suspend fun HttpClient.json(path: String, body: Any, t: Tokens? = null) = post(path) { contentType(ContentType.Application.Json); setBody(body); t?.let { bearerAuth(it.accessToken) } }
    private suspend fun HttpClient.join(mail: String = "a@nexora.test", device: String = "Téléphone 1"): Tokens = json("/v1/accounts", Credentials(mail, pw, device)).also { assertEquals(201, it.status.value) }.body()
    private suspend fun HttpClient.login(p: String = pw, device: String = "Téléphone 2") = json("/v1/sessions", Credentials("A@nexora.test", p, device))
    private suspend fun HttpClient.send(t: Tokens, name: String, b: ByteArray) = post("/v1/files") { parameter("name", name); bearerAuth(t.accessToken); contentType(ContentType.Image.JPEG); setBody(b) }
    private suspend fun HttpClient.see(path: String, t: Tokens) = get(path) { bearerAuth(t.accessToken) }

    @Test fun `compte, doublon, mot de passe faible et mauvais mot de passe`() = cloud { c ->
        c.join()
        assertEquals(409, c.json("/v1/accounts", Credentials("a@nexora.test", pw)).status.value)
        assertEquals(400, c.json("/v1/accounts", Credentials("b@nexora.test", "court")).status.value)
        assertEquals(400, c.json("/v1/accounts", Credentials("pas-un-mail", pw)).status.value)
        assertEquals(401, c.login("mauvais-mot").status.value)
        assertEquals(200, c.login().status.value)
        assertEquals(401, c.get("/v1/account").status.value)
    }
    @Test fun `les essais sont limites puis rouverts`() = cloud { c ->
        c.join(); repeat(10) { assertEquals(401, c.login("mauvais-mot").status.value) }
        assertEquals(429, c.login().status.value); time += 901_000; assertEquals(200, c.login().status.value)
    }
    @Test fun `le jeton expire, se renouvelle, et sa reutilisation ferme la session`() = cloud { c ->
        val t = c.join(); time += 16 * 60_000; assertEquals(401, c.see("/v1/account", t).status.value)
        val n: Tokens = c.json("/v1/sessions/refresh", Refresh(t.refreshToken)).body(); assertEquals(200, c.see("/v1/account", n).status.value)
        assertEquals(401, c.json("/v1/sessions/refresh", Refresh(t.refreshToken)).status.value)
        assertEquals(401, c.see("/v1/account", n).status.value)
    }
    @Test fun `nouveau telephone, tout revient`() = cloud { c ->
        val a = c.join(); val photo = Random(1).nextBytes(2_500_000)
        c.json("/v1/sync", SyncRequest(0, listOf(Change("settings", "theme", data = "\"minuit\""), Change("home", "dock", data = "[1,2]"))), a)
        val f: CloudFile = c.send(a, "plage été.jpg", photo).body()
        val b: Tokens = c.login().body(); val s: SyncResponse = c.json("/v1/sync", SyncRequest(), b).body()
        assertEquals(listOf("\"minuit\"", "[1,2]"), s.items.map { it.data })
        assertEquals(listOf(f), c.see("/v1/files", b).body<List<CloudFile>>()); assertEquals("plage été.jpg", f.name)
        assertContentEquals(photo, c.see("/v1/files/${f.id}", b).bodyAsBytes()); assertEquals(sha256(photo).hex(), f.sha256)
    }
    @Test fun `conflit, suppression et curseur`() = cloud { c ->
        val a = c.join(); val b: Tokens = c.login().body()
        suspend fun s(t: Tokens, since: Long, vararg x: Change): SyncResponse = c.json("/v1/sync", SyncRequest(since, x.toList()), t).body()
        val r1 = s(a, 0, Change("notes", "1", 0, "v1")); assertEquals(1, r1.cursor)
        assertEquals("v2", s(b, 0, Change("notes", "1", 1, "v2")).items.single().data)
        val k = s(a, 1, Change("notes", "1", 1, "perdu")); assertEquals("v2", k.conflicts.single().data); assertEquals("v2", k.items.single().data)
        s(a, 2, Change("notes", "1", 2, null)); assertNull(s(b, 2).items.single().data); assertTrue(s(b, 3).items.isEmpty())
    }
    @Test fun `plus de 500 elements arrivent en plusieurs pages`() = cloud { c ->
        val a = c.join(); repeat(2) { p -> c.json("/v1/sync", SyncRequest(9999, List(400) { Change("n", "$p-$it", data = "x") }), a) }
        val p1: SyncResponse = c.json("/v1/sync", SyncRequest(), a).body(); val p2: SyncResponse = c.json("/v1/sync", SyncRequest(p1.cursor), a).body()
        assertTrue(p1.hasMore); assertFalse(p2.hasMore); assertEquals(800, (p1.items + p2.items).map { it.id }.toSet().size)
    }
    @Test fun `un compte ne voit jamais les donnees d'un autre`() = cloud { c ->
        val a = c.join(); val z = c.join("z@nexora.test"); val f: CloudFile = c.send(a, "secret.jpg", ByteArray(10)).body()
        c.json("/v1/sync", SyncRequest(0, listOf(Change("n", "1", data = "secret"))), a)
        assertEquals(404, c.see("/v1/files/${f.id}", z).status.value); assertEquals(404, c.delete("/v1/files/${f.id}") { bearerAuth(z.accessToken) }.status.value)
        assertEquals(404, c.delete("/v1/devices/${a.deviceId}") { bearerAuth(z.accessToken) }.status.value)
        assertTrue(c.json("/v1/sync", SyncRequest(), z).body<SyncResponse>().items.isEmpty())
    }
    @Test fun `gros fichier accepte, grosse requete refusee`() = cloud { c ->
        val a = c.join(); assertEquals(201, c.send(a, "film.mp4", ByteArray(4_500_000)).status.value)
        assertEquals(413, c.json("/v1/sync", SyncRequest(0, List(20) { Change("n", "$it", data = "x".repeat(250_000)) }), a).status.value)
    }
    @Test fun `espace plein, rien ne reste sur le disque`() = cloud(1_500_000) { c ->
        val a = c.join(); assertEquals(201, c.send(a, "1", ByteArray(1_000_000)).status.value); assertEquals(413, c.send(a, "2", ByteArray(1_000_000)).status.value)
        assertEquals(1, dir.resolve("blobs").listDirectoryEntries().size)
    }
    @Test fun `appareil revoque, mot de passe change, compte supprime`() = cloud { c ->
        val a = c.join(); val b: Tokens = c.login().body(); assertEquals(2, c.see("/v1/devices", a).body<List<Device>>().size)
        assertEquals(204, c.delete("/v1/devices/${b.deviceId}") { bearerAuth(a.accessToken) }.status.value); assertEquals(401, c.see("/v1/account", b).status.value)
        val d: Tokens = c.login().body(); assertEquals(403, c.json("/v1/account/password", PasswordChange("faux", "nouveau-mot-long"), a).status.value)
        assertEquals(204, c.json("/v1/account/password", PasswordChange(pw, "nouveau-mot-long"), a).status.value)
        assertEquals(401, c.see("/v1/account", d).status.value); assertEquals(401, c.login().status.value)
        c.send(a, "x", ByteArray(5)); assertEquals(204, c.json("/v1/account/delete", PasswordCheck("nouveau-mot-long"), a).status.value)
        assertEquals(401, c.login("nouveau-mot-long").status.value); assertTrue(dir.resolve("blobs").listDirectoryEntries().isEmpty())
    }
    @Test fun `rien n'est lisible sur le disque`() = cloud { c ->
        val a = c.join(); c.send(a, "NOMSECRET.jpg", "CONTENUSECRET".repeat(50).toByteArray()); c.json("/v1/sync", SyncRequest(0, listOf(Change("n", "1", data = "NOTESECRETE"))), a)
        val all = dir.walk().filter { it.isRegularFile() }.joinToString { String(it.readBytes(), Charsets.ISO_8859_1) }
        listOf("NOMSECRET", "CONTENUSECRET", "NOTESECRETE", pw, a.accessToken, a.refreshToken).forEach { assertFalse(it in all, "$it en clair") }
    }
    @Test fun `un fichier chiffre modifie ou coupe est refuse`() {
        val v = Vault(ByteArray(32)); val o = ByteArrayOutputStream(); v.sealStream(ByteArrayInputStream(ByteArray(2 shl 20) { 3 }), o, "a") {}
        val b = o.toByteArray(); fun open(x: ByteArray, aad: String = "a") = ByteArrayOutputStream().also { v.openStream(ByteArrayInputStream(x), it, aad) }
        assertEquals(2 shl 20, open(b).size()); assertFails { open(b.copyOf(b.size / 2)) }; assertFails { open(b, "b") }; assertFails { open(b.clone().also { it[100] = (it[100] + 1).toByte() }) }
        val half = b.copyOf(5 + (1 shl 20) + 28).also { it[4] = 1 }; assertFails { open(half) }
    }
}
