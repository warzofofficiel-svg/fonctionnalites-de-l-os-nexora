package os.nexora

import java.text.Normalizer
import java.util.Calendar

fun plain(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace('’', '\'').trim()

sealed interface Command {
    data class Open(val key: String, val name: String) : Command
    data class Timer(val seconds: Int) : Command
    data class Alarm(val hour: Int, val minute: Int) : Command
    data class Torch(val on: Boolean) : Command
    data class Volume(val percent: Int) : Command
    data class Dial(val number: String) : Command
    data class Say(val text: String) : Command
    data class Web(val query: String) : Command
}
private val WAKE = Regex("\\b(?:(?:dis|ok|hey|eh)\\s+)?ne[xck]+s?[aou]u?r+a[hs]?\\b[ ,.!?]*")
/** Renvoie ce qui suit « Nexora », ou null si le mot n'a pas été dit. */
fun afterWake(heard: String) = plain(heard).let { p -> WAKE.find(p)?.let { p.substring(it.range.last + 1).trim() } }

private val NUM = mapOf("un" to 1, "une" to 1, "deux" to 2, "trois" to 3, "quatre" to 4, "cinq" to 5, "six" to 6, "sept" to 7, "huit" to 8, "neuf" to 9, "dix" to 10, "quinze" to 15, "vingt" to 20, "trente" to 30, "quarante" to 40, "cinquante" to 50)
/** Comprend une demande en français, sur le téléphone. [apps] : clé et nom de chaque app installée. */
fun understand(text: String, apps: List<Pair<String, String>>, now: Calendar = Calendar.getInstance()): Command {
    var s = plain(text).trimEnd('.', '!', '?', ' '); s = afterWake(s)?.takeIf { it.isNotEmpty() } ?: s; s = s.replace(Regex("\\s*(s'il te plait|stp|merci)$"), "")
    val n = NUM.entries.fold(s) { a, (k, v) -> a.replace(Regex("\\b$k\\b(?=\\s+(?:heures?|minutes?|secondes?|min)\\b)"), "$v") }
    fun has(vararg w: String) = w.any { Regex("\\b$it").containsMatchIn(s) }
    if (has("minuteur", "compte a rebours") || Regex("\\bdans \\d+ (min|h|s)").containsMatchIn(n)) {
        val t = Regex("(\\d+)\\s*(h|m|s)(?:eures?|in|inutes?|ec|econdes?)?\\b").findAll(n).sumOf { it.groupValues[1].toInt() * when (it.groupValues[2]) { "h" -> 3600; "m" -> 60; else -> 1 } }
        return if (t in 1..86_400) Command.Timer(t) else Command.Say("Dis-moi la durée, par exemple « minuteur cinq minutes ».")
    }
    if (has("alarme", "reveil", "reveille")) Regex("(\\d{1,2})\\s*(?:h|:)(?:eures?)?\\s*(\\d{1,2})?").find(n)?.let { val h = it.groupValues[1].toInt(); val m = it.groupValues[2].toIntOrNull() ?: 0; if (h < 24 && m < 60) return Command.Alarm(h, m) }
    if (has("lampe", "torche")) return Command.Torch(!has("eteins", "eteindre", "coupe", "arrete"))
    if (has("volume", "le son")) { Regex("(\\d{1,3})").find(s)?.let { return Command.Volume(it.value.toInt().coerceIn(0, 100)) }; if (has("coupe", "silence")) return Command.Volume(0) }
    if (has("appelle", "compose")) Regex("\\+?\\d[\\d .-]{1,}").find(s)?.let { return Command.Dial(it.value.filter { c -> c.isDigit() || c == '+' }) }
    if (Regex("quelle heure|l'heure").containsMatchIn(s)) return Command.Say("Il est %d h %02d.".format(now[Calendar.HOUR_OF_DAY], now[Calendar.MINUTE]))
    if (Regex("quel jour|quelle date|la date").containsMatchIn(s)) return Command.Say("On est le " + java.text.SimpleDateFormat("EEEE d MMMM yyyy", java.util.Locale.FRANCE).format(now.time) + ".")
    val open = Regex("^(?:ouvre|ouvrir|lance|lancer|demarre|mets)\\s+(?:moi\\s+)?(?:l'app(?:lication)?\\s+)?(?:les |le |la |l'|mes |mon |ma )?(.+)").find(s)?.groupValues?.get(1)
    if (open != null) return match(open, apps)?.let { Command.Open(it.first, it.second) } ?: Command.Say("Je ne trouve pas « $open » sur ton téléphone.")
    match(s, apps, exact = true)?.let { return Command.Open(it.first, it.second) }
    return Command.Web(text.trim())
}
private fun match(q: String, apps: List<Pair<String, String>>, exact: Boolean = false): Pair<String, String>? {
    val alias = mapOf("appareil photo" to "camera", "camera" to "appareil photo", "parametres" to "nexora settings", "reglages" to "nexora settings", "cloud" to "nexora cloud", "internet" to "chrome")
    val l = apps.map { it to plain(it.second) }
    for (w in listOfNotNull(q, alias[q])) { l.find { it.second == w }?.let { return it.first }; if (!exact) (l.find { it.second.startsWith(w) } ?: l.find { w.length > 2 && w in it.second } ?: l.find { it.second.length > 2 && Regex("\\b${Regex.escape(it.second)}\\b").containsMatchIn(w) })?.let { return it.first } }
    return null
}
