package os.nexora
import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import java.io.ByteArrayOutputStream

/** Parle au vrai serveur NEXORA Cloud. Lancé par ../test-all.sh, qui donne son adresse. */
@RunWith(RobolectricTestRunner::class)
class CloudSyncTest {
    private val url = System.getenv("NEXORA_TEST_SERVER"); private val clear = object : Sealer { override fun seal(s: String) = s; override fun open(s: String) = s }
    private class Phone(name: String, sealer: Sealer) { private val c = object : android.content.ContextWrapper(RuntimeEnvironment.getApplication()) { override fun getSharedPreferences(n: String, m: Int) = super.getSharedPreferences("$name-$n", m) }; val cloud = Cloud(c, sealer); val prefs = Prefs(c)
        suspend fun sync() { val sent = prefs.export(); val r = cloud.syncDoc("launcher", "home", prefs.rev, sent, prefs.dirty); if (r != null) { r.data?.takeIf { it != sent }?.let(prefs::import); prefs.synced(r.rev, false) } } }
    @Test fun `changer de telephone`() = runBlocking {
        assumeTrue("NEXORA_TEST_SERVER absent", url != null); val mail = "t${System.nanoTime()}@nexora.test"; val a = Phone("a", clear); val b = Phone("b", clear); a.cloud.server = url; b.cloud.server = url
        a.cloud.signIn(mail, "motdepasse-solide", "Téléphone A", true); a.prefs.defaults(listOf("x"), listOf("d")); a.sync(); assertTrue(a.prefs.rev > 0)
        a.prefs.putHome(listOf("whatsapp", "notes")); a.prefs.putThemed(false); assertTrue(a.prefs.dirty); a.sync(); assertFalse(a.prefs.dirty)
        val photo = ByteArray(5_000_000) { (it * 31).toByte() }; a.cloud.upload("été à la mer.jpg", "image/jpeg") { photo.inputStream() }
        // Nouveau téléphone : il propose sa disposition, celle du cloud la remplace.
        b.prefs.defaults(listOf("autre"), listOf("d")); b.cloud.signIn(mail, "motdepasse-solide", "Téléphone B", false); b.sync()
        assertEquals(listOf("whatsapp", "notes"), b.prefs.home); assertFalse(b.prefs.themed); val f = b.cloud.files().single(); assertEquals("été à la mer.jpg", f.name)
        assertArrayEquals(photo, ByteArrayOutputStream().also { b.cloud.download(f.id, it) }.toByteArray())
        // Les deux changent en même temps : le premier arrivé gagne, sans boucle.
        b.prefs.putHome(listOf("b")); a.prefs.putHome(listOf("a")); b.sync(); a.sync(); assertEquals(listOf("b"), a.prefs.home); a.prefs.putHome(listOf("a2")); a.sync(); b.sync(); assertEquals(listOf("a2"), b.prefs.home)
        // Après redémarrage de l'app, la session se renouvelle seule ; un appareil retiré est déconnecté.
        val a2 = Phone("a", clear); assertEquals(mail, a2.cloud.account().email); assertEquals(2, a2.cloud.devices().size)
        a2.cloud.revoke(a2.cloud.devices().first { !it.current }.id); try { b.cloud.files(); fail() } catch (e: CloudException) { assertEquals(401, e.status) }; assertFalse(b.cloud.signedIn)
        try { b.cloud.signIn(mail, "mauvais-mot-de-passe", "B", false); fail() } catch (e: CloudException) { assertEquals("Adresse ou mot de passe incorrect", e.message) }
        a2.cloud.signOut(); assertFalse(a2.cloud.signedIn)
    }
    @Test fun `serveur injoignable`() = runBlocking { val c = Phone("z", clear).cloud; c.server = "http://127.0.0.1:1"; try { c.signIn("a@b.c", "x", "d", false); fail() } catch (e: CloudException) { assertTrue(e.message!!.contains("injoignable")) } }
}
