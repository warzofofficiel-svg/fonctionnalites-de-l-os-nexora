package os.nexora
import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.Process
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.io.File

/** Écrans réels, dessinés par le moteur graphique d'Android ; images dans build/ecrans. */
@RunWith(RobolectricTestRunner::class) @Config(qualifiers = "fr-w412dp-h892dp-xhdpi")
class ScreensTest {
    @get:Rule val r = createEmptyComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as NexoraApp
    private var act: android.app.Activity? = null
    private fun shot(n: String) { val w = act!!.window; val v = w.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); val t = android.os.HandlerThread("copie").apply { start() }; val done = java.util.concurrent.CountDownLatch(1)
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); android.view.PixelCopy.request(w, b, { done.countDown() }, android.os.Handler(t.looper)); Shadows.shadowOf(t.looper).idle(); assertTrue(done.await(20, java.util.concurrent.TimeUnit.SECONDS)); File("build/ecrans").mkdirs(); File("build/ecrans/$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; t.quit() }
    private fun step(ms: Long) { r.mainClock.advanceTimeBy(ms) }
    private fun fake(): List<AppInfo> { val names = listOf("Téléphone", "Messages", "Appareil photo", "Navigateur", "Musique", "Cartes", "Météo", "Agenda", "Horloge", "Galerie", "Vidéo", "Notes", "Banque", "Radio", "Santé", "Livres")
        fun own(icon: Int) = app.getDrawable(icon)!!
        val mine = listOf("NEXORA Settings" to os.nexora.launcher.R.mipmap.ic_settings, "NEXORA Cloud" to os.nexora.launcher.R.mipmap.ic_cloud).mapIndexed { i, (n, ic) -> AppInfo("me$i", n, app.packageName, ComponentName(app, if (i == 0) SettingsActivity::class.java else CloudActivity::class.java), Process.myUserHandle(), art(own(ic), false).asImageBitmap()) }
        return mine + names.mapIndexed { i, n -> val b = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888); Canvas(b).apply { drawColor(Color.HSVToColor(floatArrayOf(205f + i * 4, .75f, .35f + i % 4 * .15f))); drawText(n.take(1), 72f, 98f, Paint(1).apply { color = -1; textSize = 76f; textAlign = Paint.Align.CENTER }) }
            AppInfo("k$i", n, listOf("com.x.dialer", "com.x.messaging", "com.x.camera", "com.x.browser").getOrElse(i) { "com.x.a$i" }, ComponentName("p$i", "c"), Process.myUserHandle(), b.asImageBitmap()) } }
    private fun home(f: (HomeActivity) -> Unit) { r.mainClock.autoAdvance = false; val c = Robolectric.buildActivity(HomeActivity::class.java).setup(); act = c.get(); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(300); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); app.apps.set(fake()); step(1600); f(c.get()); c.pause().stop().destroy() }

    @Test fun accueil() = home { a -> shot("1-accueil"); r.onNodeWithContentDescription("NEXORA AI").assertIsDisplayed(); r.onNodeWithContentDescription("NEXORA Settings").assertIsDisplayed()
        r.onNodeWithContentDescription("NEXORA Cloud").performClick(); step(300); assertNotNull(a) }
    @Test fun tiroir() = home { r.onRoot().performTouchInput { swipeUp(startY = height * .5f, endY = height * .1f, durationMillis = 200) }; step(1200); r.onNodeWithText("Apps").assertIsDisplayed(); shot("2-apps")
        r.onNodeWithContentDescription("Rechercher une app").performTextInput("mete"); step(800); r.onNodeWithContentDescription("Météo").assertIsDisplayed(); r.onAllNodesWithContentDescription("Livres").assertCountEquals(0)
        it.onBackPressedDispatcher.onBackPressed(); step(1500); r.onAllNodesWithText("Apps").assertCountEquals(0) }
    @Test fun controle() = home { a -> r.onRoot().performTouchInput { swipeDown(startY = height * .2f, endY = height * .7f, durationMillis = 200) }; step(1200); r.onNodeWithText("Bluetooth").assertIsDisplayed()
        r.onNodeWithContentDescription("Volume").performTouchInput { click(androidx.compose.ui.geometry.Offset(centerX, height * .25f)) }; step(600); assertEquals(.75f, a.sys.volume, .1f); shot("3-controle")
        r.onNodeWithText("Bluetooth").performClick(); step(100); assertEquals("android.settings.BLUETOOTH_SETTINGS", Shadows.shadowOf(a).nextStartedActivity.action) }
    @Test fun nexoraAi() = home { a -> a.ai.hear("il fait beau"); assertFalse(a.ai.open); a.ai.hear("Nexora"); step(1000); assertTrue(a.ai.open); shot("4-ai"); a.ai.ask("minuteur cinq minutes"); Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1)); step(300)
        var i = Shadows.shadowOf(a).nextStartedActivity; while (i != null && i.action != "android.intent.action.SET_TIMER") i = Shadows.shadowOf(a).nextStartedActivity; assertEquals(300, i!!.getIntExtra("android.intent.extra.alarm.LENGTH", 0)) }
    @Test fun ranger() = home { r.onNodeWithContentDescription("Musique").performTouchInput { down(center); advanceEventTime(700); up() }; step(900); shot("5-menu"); r.onNodeWithText("Retirer de l’accueil").performClick(); step(900); assertFalse("k4" in app.prefs.home!!); assertTrue(app.prefs.dirty)
        val before = app.prefs.home!!; val k = before.first(); r.onNodeWithContentDescription("NEXORA Settings").performTouchInput { down(center); advanceEventTime(700); repeat(12) { moveBy(androidx.compose.ui.geometry.Offset(width * .16f, 0f)) }; up() }; step(900); assertNotEquals(0, app.prefs.home!!.indexOf(k)) }
    @Test fun reglages() { val c = Robolectric.buildActivity(SettingsActivity::class.java).setup(); act = c.get(); r.waitForIdle(); shot("6-settings"); r.onNodeWithContentDescription("Logos NEXORA").performClick(); r.waitForIdle(); assertFalse(app.prefs.themed); c.destroy() }
    @Test fun cloud() { val c = Robolectric.buildActivity(CloudActivity::class.java).setup(); act = c.get(); r.onNodeWithText("Créer un compte").performClick(); r.waitForIdle(); shot("7-cloud"); r.onNodeWithText("Créer mon compte").performClick(); r.waitUntil(5000) { r.onAllNodesWithText("Entre l’adresse de ton serveur NEXORA Cloud").fetchSemanticsNodes().isNotEmpty() }; c.destroy() }
}
