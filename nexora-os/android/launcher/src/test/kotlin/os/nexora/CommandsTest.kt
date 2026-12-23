package os.nexora
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class CommandsTest {
    private val apps = listOf("w" to "WhatsApp", "c" to "Appareil photo", "s" to "NEXORA Settings", "k" to "Calculatrice", "x" to "X", "m" to "Messages")
    private val at = Calendar.getInstance().apply { set(2026, 11, 23, 14, 5) }
    private fun go(s: String) = understand(s, apps, at)
    @Test fun `mot d'eveil`() {
        assertEquals("", afterWake("Nexora")); assertEquals("ouvre whatsapp", afterWake("Dis Nexora, ouvre WhatsApp")); assertEquals("allume la lampe", afterWake("ok nexaura allume la lampe"))
        listOf("bonjour à tous", "un texto rapide", "annexe", "le nez rouge").forEach { assertNull(it, afterWake(it)) }
    }
    @Test fun `ouvrir une app`() {
        listOf("ouvre WhatsApp", "Nexora, lance l’application WhatsApp.", "whatsapp", "ouvre whatsapp s'il te plaît").forEach { assertEquals(it, Command.Open("w", "WhatsApp"), go(it)) }
        assertEquals("c", (go("ouvre l’appareil photo") as Command.Open).key); assertEquals("c", (go("ouvre la caméra") as Command.Open).key); assertEquals("s", (go("ouvre les paramètres") as Command.Open).key)
        assertTrue(go("ouvre Machin") is Command.Say)
    }
    @Test fun `minuteur et alarme`() {
        assertEquals(Command.Timer(300), go("Minuteur 5 minutes")); assertEquals(Command.Timer(300), go("mets un minuteur de cinq minutes")); assertEquals(Command.Timer(5400), go("minuteur 1 heure 30 minutes")); assertEquals(Command.Timer(60), go("minuteur une minute"))
        assertTrue(go("minuteur") is Command.Say); assertEquals(Command.Alarm(7, 30), go("réveille-moi à 7h30")); assertEquals(Command.Alarm(7, 0), go("mets une alarme à sept heures")); assertEquals(Command.Alarm(6, 45), go("alarme à 6 heures 45"))
    }
    @Test fun `telephone`() {
        assertEquals(Command.Torch(true), go("Allume la lampe")); assertEquals(Command.Torch(false), go("éteins la lampe torche")); assertEquals(Command.Volume(40), go("volume à 40 %")); assertEquals(Command.Volume(0), go("coupe le son"))
        assertEquals(Command.Dial("0612345678"), go("appelle le 06 12 34 56 78")); assertEquals(Command.Say("Il est 14 h 05."), go("quelle heure est-il ?")); assertEquals(Command.Web("Qui a inventé le téléphone ?"), go("Qui a inventé le téléphone ?"))
    }
}
