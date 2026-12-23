package os.nexora

import android.content.*
import android.net.Uri
import android.os.*
import android.provider.AlarmClock
import android.speech.*
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.*
import java.util.Locale

/** NEXORA AI : écoute, comprend sur le téléphone, agit. Le mot « Nexora » n'est guetté que quand l'accueil est affiché. */
class Assistant(private val a: HomeActivity, private val sys: SystemControls, private val askMic: () -> Unit) {
    var open by mutableStateOf(false); private set
    var listening by mutableStateOf(false); private set
    var heard by mutableStateOf(""); private set
    var answer by mutableStateOf(""); private set
    private val ui = Handler(Looper.getMainLooper()); private var sr: SpeechRecognizer? = null; private var tts: TextToSpeech? = null; private var ttsReady = false; private var front = false; private var fails = 0
    private val prefs get() = a.nexora.prefs
    val available get() = SpeechRecognizer.isRecognitionAvailable(a)

    fun show(listen: Boolean) { open = true; heard = ""; answer = ""; if (listen) listen() else stop() }
    fun hide() { open = false; tts?.stop(); stop(); watch() }
    fun resume() { front = true; fails = 0; watch() }
    fun pause() { front = false; stop() }
    fun close() { ui.removeCallbacksAndMessages(null); sr?.destroy(); tts?.shutdown() }
    fun onMicAllowed() { if (open) listen() else watch() }
    fun onMicDenied() { prefs.putWake(false); answer = "Sans le micro, tu peux m’écrire." }
    private fun watch() { ui.removeCallbacksAndMessages(null); if (prefs.wake && front && !open && a.micAllowed() && available) ui.postDelayed({ if (front && !open) start() }, 400L shl fails.coerceAtMost(6)) }
    fun listen() { if (!available) { answer = "Ce téléphone n’a pas de reconnaissance vocale. Écris-moi."; return }; if (!a.micAllowed()) { askMic(); return }; tts?.stop(); start() }
    private fun stop() { ui.removeCallbacksAndMessages(null); listening = false; sr?.cancel() }
    private fun start() {
        val r = sr ?: SpeechRecognizer.createSpeechRecognizer(a).also { sr = it; it.setRecognitionListener(ear) }; r.cancel(); listening = open
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
    }
    private val ear = object : RecognitionListener {
        override fun onReadyForSpeech(b: Bundle?) {}; override fun onBeginningOfSpeech() {}; override fun onRmsChanged(v: Float) {}; override fun onBufferReceived(b: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onEvent(t: Int, b: Bundle?) {}
        override fun onPartialResults(b: Bundle?) { first(b)?.let { if (open) heard = it } }
        override fun onResults(b: Bundle?) { fails = 0; val t = first(b); listening = false; if (t == null) watch() else if (open) ask(t) else hear(t) }
        override fun onError(e: Int) { listening = false; if (open) { if (answer.isEmpty()) answer = "Je n’ai rien entendu. Touche le micro pour réessayer." } else { if (e != SpeechRecognizer.ERROR_NO_MATCH && e != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) fails++; watch() } }
        private fun first(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
    }
    fun hear(t: String) { val rest = afterWake(t); if (rest == null) watch() else { show(rest.isEmpty()); if (rest.isNotEmpty()) ask(rest) } }

    fun ask(t: String) {
        if (t.isBlank()) return; stop(); heard = t; val apps = a.nexora.apps
        when (val c = understand(t, apps.all.map { it.key to it.label })) {
            is Command.Open -> reply("J’ouvre ${c.name}.") { apps.find(c.key)?.let { apps.launch(it) }; hide() }
            is Command.Timer -> reply("Minuteur lancé.") { sys.go(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, c.seconds).putExtra(AlarmClock.EXTRA_SKIP_UI, true)) }
            is Command.Alarm -> reply("Alarme à %d h %02d.".format(c.hour, c.minute)) { sys.go(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, c.hour).putExtra(AlarmClock.EXTRA_MINUTES, c.minute).putExtra(AlarmClock.EXTRA_SKIP_UI, true)) }
            is Command.Torch -> if (sys.setTorch(c.on)) reply(if (c.on) "Lampe allumée." else "Lampe éteinte.") else reply("Je ne peux pas utiliser la lampe.")
            is Command.Volume -> { sys.changeVolume(c.percent / 100f); reply("Volume à ${c.percent} %.") }
            is Command.Dial -> reply("J’ouvre le téléphone.") { sys.go(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", c.number, null))); hide() }
            is Command.Say -> reply(c.text)
            is Command.Web -> reply("Je cherche ça sur le web.") { sys.go(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(c.query)))); hide() }
        }
    }
    private fun reply(t: String, then: (() -> Unit)? = null) { answer = t; speak(t); if (then != null) ui.postDelayed(then, 700) }
    private fun speak(t: String) { val s = tts; if (s != null) { if (ttsReady) s.speak(t, TextToSpeech.QUEUE_FLUSH, null, "n") } else tts = TextToSpeech(a) { ttsReady = it == TextToSpeech.SUCCESS; if (ttsReady) { tts?.setLanguage(Locale.FRANCE); if (open) tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "n") } } }
}
