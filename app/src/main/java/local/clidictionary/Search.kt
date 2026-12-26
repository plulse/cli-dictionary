package local.clidictionary

import kotlin.math.ln

/** Finds words by kanji, kana, romaji or English. No Android in this file. */
class Search(val dict: Dict) {
    /** A word that was found, how it was changed from its plain form, if it was, and the way of writing it that was asked for. */
    class Hit(val word: Word, val how: String = "", asked: ((Word.Way) -> Boolean)? = null) {
        val title = asked?.let { a -> word.forms.firstOrNull { !it.hidden && a(it) }?.text } ?: word.title
        val reading = if (title == word.title) word.reading else word.readings[0].text.takeIf { it != title } ?: ""
    }
    /** Some words with a heading. [part] is the piece of a longer text that they are for. */
    class Group(val title: String, val hits: List<Hit>)
    private class Found(val n: Int, val cost: Double, val how: String = "", val key: String = "")

    /** Lower is better. Words are numbered from the commonest, so each doubling of the number costs 1. */
    private fun cost(n: Int, more: Double) = ln(n + 32.0) / ln(2.0) + more
    private fun best(l: List<Found>, most: Int) = l.sortedBy { it.cost }.distinctBy { it.n }.take(most).map { f -> Hit(dict.word(f.n), f.how, if (f.key.isEmpty()) null else { w -> f.key in Dict.plain(w.text) }) }

    private fun exact(key: String) = dict.ways.find(key).map { Found(it.word, cost(it.word, japanese[it.quality]), "", key) }
    private fun changed(key: String, stems: Boolean = true): List<Found> = Verbs.plain(key).filter { stems || it.how != "stem" }.flatMap { g ->
        // A word that is written just like this comes first. For 行った, 行く is far more likely than 行う.
        dict.ways.find(g.word).filter { it.quality < 3 && Verbs.fits(dict.word(it.word), g.kinds) }.map { Found(it.word, cost(it.word, japanese[it.quality] + when { g.how == "stem" -> 4.0; g.kinds == Verbs.IKU -> 0.0; else -> 2.0 }), g.how, g.word) }
    }
    /** The words that [text] is a way to write, or a changed form of. */
    fun word(text: String, most: Int = 60, stems: Boolean = true): List<Hit> { val k = Dict.plain(text); return if (k.isEmpty()) emptyList() else best(exact(k) + changed(k, stems), most) }

    /** The commonest words written with a kanji. */
    fun with(kanji: String, not: Set<Int> = emptySet()) = best(dict.with(kanji).filter { it.word !in not }.map { Found(it.word, cost(it.word, japanese[it.quality]), "", kanji) }, 60)

    private fun starting(key: String, most: Int, not: Set<Int>): List<Hit> {
        val l = ArrayList<Found>()
        dict.ways.after(key, 20000) { more, posts -> for (p in posts) if (p.word !in not) l += Found(p.word, cost(p.word, japanese[p.quality] + more * .5), "", key) }
        return best(l, most)
    }

    fun english(text: String, most: Int = 60): List<Hit> {
        val all = words(text).ifEmpty { return emptyList() }
        val asked = all.filter { it !in small }.ifEmpty { all }
        val lists = asked.map { w -> dict.english.find(w) + (shorter(w).firstNotNullOfOrNull { s -> dict.english.find(s).ifEmpty { null } } ?: emptyList()) }
        if (lists.any { it.isEmpty() }) return emptyList()
        if (all.size == 1) return best(lists[0].map { Found(it.word, cost(it.word, english[it.quality])) }, most)
        // More than one word: those that have them all, and then the ones that have them together.
        fun costs(l: List<Dict.Post>) = HashMap<Int, Double>().also { m -> for (p in l) m.merge(p.word, english[p.quality], ::minOf) }
        var both: Map<Int, Double> = costs(lists[0])
        for (l in lists.drop(1)) { val m = costs(l); both = both.filterKeys { it in m }.mapValues { (k, v) -> maxOf(v, m.getValue(k)) } }
        val phrase = " " + (all.dropWhile { it in lead }.ifEmpty { all }).joinToString(" ") + " "
        return best(both.map { Found(it.key, cost(it.key, it.value)) }.sortedBy { it.cost }.take(400).map { f ->
            val near = dict.word(f.n).senses.withIndex().minOf { (i, s) -> s.means.minOfOrNull { m ->
                val t = " " + words(m.replace(brackets, " ")).dropWhile { it in lead }.joinToString(" ") + " "
                (if (t == phrase) 0.0 else if (phrase in t) 5.0 else 10.0) + if (i > 0) 2.0 else 0.0
            } ?: 12.0 }
            Found(f.n, cost(f.n, near))
        }, most)
    }
    /** Words such as "beams" are looked up as "beam" too. */
    private fun shorter(w: String) = buildList { if (w.endsWith("ies")) add(w.dropLast(3) + "y"); if (w.endsWith("es")) add(w.dropLast(2)); if (w.endsWith("s")) add(w.dropLast(1)); if (w.endsWith("ing")) { add(w.dropLast(3)); add(w.dropLast(3) + "e"); if (w.length > 5 && w[w.length - 4] == w[w.length - 5]) add(w.dropLast(4)) }; if (w.endsWith("ed")) { add(w.dropLast(2)); add(w.dropLast(1)); if (w.length > 4 && w[w.length - 3] == w[w.length - 4]) add(w.dropLast(3)) } }.filter { it.length > 1 }

    /** Kana first as it was typed, then with the long sounds that may be missing. */
    private fun romaji(text: String): List<Hit> {
        val k = Romaji.kana(text) ?: return emptyList()
        return word(k).ifEmpty { word(Romaji.kana(text, true) ?: "") }.ifEmpty { best(Romaji.longer(k).drop(1).flatMap { exact(it) }, 60) }
    }

    /** Everything to show for what was typed. */
    fun all(text: String): List<Group> {
        val q = text.trim().take(300); if (q.isEmpty()) return emptyList()
        if (q.codePoints().noneMatch { Dict.isKanji(it) || Dict.isKana(it) }) {
            val e = english(q); val r = romaji(q); val k = Romaji.kana(q)
            val more = if (e.isEmpty() && r.size < 5 && k != null && k.length > 1) starting(k, 30, r.map { it.word.n }.toSet()) else emptyList()
            val l = listOf(Group("meaning $q", e), Group(if (k == null) "" else "read as $k", r)).filter { it.hits.isNotEmpty() }
            return l + listOf(Group("starting with $k", more)).filter { it.hits.isNotEmpty() }
        }
        val key = Dict.plain(q); val w = word(q); val out = ArrayList<Group>()
        if (w.isNotEmpty()) out += Group("", w)
        val c = Dict.kanjiIn(q).singleOrNull()?.takeIf { it == q }
        if (c != null) { val more = with(c, w.map { it.word.n }.toSet()); if (more.isNotEmpty()) out += Group("with $c", more) }
        else {
            val more = if (key.isEmpty()) emptyList() else starting(key, 40, w.map { it.word.n }.toSet())
            if (more.isNotEmpty()) out += Group("starting with $q", more)
            if (w.isEmpty() && more.isEmpty()) out += parts(q)
        }
        return out
    }

    /** A longer text cut into words. At each place the longest word that fits is taken. */
    fun parts(text: String): List<Group> {
        val out = ArrayList<Group>(); var i = 0; val seen = HashSet<String>()
        while (i < text.length && out.size < 60) {
            val c = text.codePointAt(i)
            if (!Dict.isKanji(c) && !Dict.isKana(c)) { i += Character.charCount(c); continue }
            val run = text.substring(i).takeWhile { Dict.isKana(it.code) || it == '々' || Dict.isKanji(it.code) || it.isSurrogate() || it.isLetterOrDigit() && it.code > 127 }.take(18)
            var took = 0
            for (n in run.length downTo 1) {
                val t = run.substring(0, n); val kanaOnly = t.all { Dict.isKana(it.code) }
                val h = word(t, 3, !kanaOnly).filter { !kanaOnly || it.word.n < 30000 }
                if (h.isEmpty()) continue
                // A single kana is a particle such as は, and those are left out.
                if ((n > 1 || !kanaOnly) && t !in glue && seen.add(t)) out += Group(t, h)
                took = n; break
            }
            i += maxOf(took, Character.charCount(c))
        }
        return out
    }

    companion object {
        /** What it costs to be another way to write a word (1), a rare one (2) or a wrong one (3). */
        private val japanese = doubleArrayOf(0.0, 1.0, 5.0, 9.0)
        /** What it costs to be a later meaning (1), part of the first one (2) or part of a later one (3). */
        private val english = doubleArrayOf(0.0, 3.0, 5.0, 8.0)
        private val lead = setOf("to", "a", "an", "the", "be")
        private val small = "a an the to of in on at for by or and with from as is be it its that this not no into one".split(' ').toSet()
        private val glue = setOf("です", "ます", "でした", "だった", "から", "まで", "には", "では", "とは", "のは", "のが", "のを", "ので", "のに", "という")
        private val brackets = Regex("\\([^)]*\\)")
        fun words(s: String) = java.text.Normalizer.normalize(s.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFKD).filter { it != '\'' && it != '’' && Character.getType(it) != Character.NON_SPACING_MARK.toInt() }.let { Regex("[a-z0-9]+").findAll(it).map { m -> m.value }.toList() }
    }
}
