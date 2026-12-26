package local.clidictionary

import java.nio.ByteBuffer
import java.text.Normalizer
import java.util.zip.Inflater

/**
 * Reads words.dict, which tools/make_words.py writes. No Android in this file.
 *
 * The file is "CLID", the number 1, and the places of seven things: the date of the words, the words, the ways to write
 * them, the English words, the kanji in them, the facts about each kanji, and the end. Words are kept with the commonest
 * first, so the number of a word also says how common it is.
 */
class Dict(private val b: ByteBuffer) {
    private fun at(n: Int) = b.getInt(8 + 4 * n)
    init { require(b.getInt(0) == 0x434C4944 && b.getInt(4) == 1) { "not a word list" } }

    /** The date of JMdict that the words are from. */
    val date: String = String(bytes(at(0), at(1) - at(0)))
    /** Every way to write a word: kanji, kana, and the kinds that are only for searching. */
    val ways = Index(at(2))
    /** Every English word in a meaning. */
    val english = Index(at(3))
    /** Every kanji, with the commonest words written with it. */
    private val han = Index(at(4))

    private fun bytes(from: Int, n: Int) = ByteArray(n).also { val d = b.duplicate(); d.position(from); d.get(it) }
    private fun unpack(from: Int, n: Int): ByteArray {
        val i = Inflater(true); val out = java.io.ByteArrayOutputStream(n * 4); val part = ByteArray(16384)
        // The extra byte is what Inflater asks for when there is no zlib header.
        try { i.setInput(bytes(from, n) + 0); while (!i.finished()) { val k = i.inflate(part); if (k == 0 && (i.needsInput() || i.needsDictionary())) break; out.write(part, 0, k) } } finally { i.end() }
        return out.toByteArray()
    }

    // ---- words
    val size = b.getInt(at(1))
    private val blocks = object : LinkedHashMap<Int, List<String>>(64, .75f, true) { override fun removeEldestEntry(e: Map.Entry<Int, List<String>>) = this.size > 48 }
    private val starts = at(1) + 4
    private val body = starts + 4 * ((size + 63) / 64 + 1)
    fun word(n: Int): Word {
        val lines = synchronized(blocks) { blocks.getOrPut(n / 64) { val f = b.getInt(starts + n / 64 * 4); String(unpack(body + f, b.getInt(starts + n / 64 * 4 + 4) - f)).split('\n') } }
        return Word.read(n, lines[n % 64])
    }

    // ---- kanji
    private val kanji: Map<String, String> by lazy { String(unpack(at(5) + 4, at(6) - at(5) - 4)).split('\n').associateBy { it.substringBefore('\t') } }
    fun kanji(c: String): Kanji? = kanji[c]?.split('\t')?.let { f -> Kanji(f[0], f[1].toInt(), f[2].toIntOrNull() ?: 0, f[3], f[4].toIntOrNull() ?: 0, f[5].list(','), f[6].list(','), f[7]) }
    private fun String.list(c: Char) = if (isEmpty()) emptyList() else split(c)
    /** The commonest words written with a kanji. */
    fun with(c: String) = han.find(c)

    /** Where a word was found. [quality] is 0 for the best kind of match and 3 for the worst. */
    class Post(val word: Int, val quality: Int)

    /** Sorted keys in blocks of 16. Each key is kept without what it shares with the one before it. */
    inner class Index(private val from: Int) {
        val size = b.getInt(from)
        private val count = b.getInt(from + 4)
        private val body = from + 8 + 4 * count
        private var p = 0; private var key = ByteArray(64); private var long = 0; private var posts = 0; private var end = 0
        private fun int(): Int { var n = 0; var s = 0; while (true) { val x = b.get(p++).toInt(); n = n or (x and 127 shl s); if (x >= 0) return n; s += 7 } }
        private fun next() {
            val same = int(); val more = int(); long = same + more
            if (long > key.size) key = key.copyOf(long * 2)
            for (i in same until long) key[i] = b.get(p++)
            val n = int(); posts = p; end = p + n; p = end
        }
        private fun compare(k: ByteArray): Int { for (i in 0 until minOf(long, k.size)) { val d = (key[i].toInt() and 255) - (k[i].toInt() and 255); if (d != 0) return d }; return long - k.size }
        private fun block(n: Int) { p = body + b.getInt(from + 8 + 4 * n) }
        /** Goes to the first key that is not before [k]. Says how many keys are left from there. */
        private fun go(k: ByteArray): Int {
            var lo = 0; var hi = count - 1
            while (lo < hi) { val m = (lo + hi + 1) / 2; block(m); next(); if (compare(k) <= 0) lo = m else hi = m - 1 }
            block(lo); var left = size - lo * 16
            while (left > 0) { next(); if (compare(k) >= 0) return left; left-- }
            return 0
        }
        private fun read(): List<Post> { val back = p; p = posts; val out = ArrayList<Post>(); var n = 0; while (p < end) { val x = int(); n += x ushr 2; out += Post(n, x and 3) }; p = back; return out }
        @Synchronized fun find(k: String): List<Post> { val w = k.toByteArray(); return if (w.isNotEmpty() && go(w) > 0 && compare(w) == 0) read() else emptyList() }
        /** Every key that starts with [k] and is longer, up to [most] of them. [take] gets how much longer it is, and its words. */
        @Synchronized fun after(k: String, most: Int, take: (Int, List<Post>) -> Unit) {
            val w = k.toByteArray(); var left = go(w); var n = 0
            while (left > 0 && n++ < most) { if (long < w.size || w.indices.any { key[it] != w[it] }) return; if (long > w.size) take((long - w.size + 2) / 3, read()); if (--left > 0) next() }
        }
    }

    companion object {
        /** One way of writing for all widths and both kinds of kana. plain() in tools/make_words.py does the same. */
        fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFKC).lowercase(java.util.Locale.ROOT).filter { it !in " ・-=’'." }.map { if (it in 'ァ'..'ヶ') it - 0x60 else it }.joinToString("")
        fun isKanji(c: Int) = Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN && c != '々'.code && c != '〇'.code && c != '〻'.code
        fun isKana(c: Int) = c in 0x3041..0x3096 || c in 0x30A1..0x30FC || c in 0xFF66..0xFF9F
        fun kanjiIn(s: String) = s.codePoints().filter(::isKanji).toArray().map { String(Character.toChars(it)) }.distinct()
    }
}

/** What is known about one kanji. [grade] is 1 to 6 for primary school, 8 for the rest of the common ones, 9 and 10 for names. */
class Kanji(val char: String, val strokes: Int, val grade: Int, val jlpt: String, val place: Int, val on: List<String>, val kun: List<String>, val means: String)

/** One entry of JMdict. */
class Word(val n: Int, val id: Int, val common: Boolean, val forms: List<Way>, val readings: List<Way>, val senses: List<Sense>) {
    /** A way to write or read it. [only] names the forms that a reading goes with, if not all. */
    class Way(val text: String, val marks: List<String>, val only: List<String> = emptyList()) { val hidden get() = marks.any { it == "sK" || it == "sk" } }
    class Sense(val kinds: List<String>, val marks: List<String>, val means: List<String>, val onlyFor: List<String>, val see: List<String>, val opposite: List<String>, val notes: List<String>, val from: List<String>)

    private val inKana = senses.firstOrNull()?.marks?.contains("uk") == true || forms.all { it.hidden }
    /** How it is normally written, and its reading if that is something else. */
    val title get() = if (inKana) readings[0].text else forms[0].text
    val reading get() = if (inKana) "" else readings[0].text
    /** All meanings on one line. */
    val short get() = senses.joinToString("; ") { it.means.take(3).joinToString(", ") }

    companion object {
        private fun parts(s: String, c: Char) = if (s.isEmpty()) emptyList() else s.split(c)
        fun read(n: Int, line: String): Word {
            val f = line.split('\t'); val common = f[0].startsWith('C')
            fun ways(s: String) = parts(s, '|').map { val p = it.split('~'); Way(p[0], parts(p.getOrElse(1) { "" }, ','), parts(p.getOrElse(2) { "" }, ',')) }
            return Word(n, f[0].removePrefix("C").toInt(), common, ways(f[1]), ways(f[2]), f.drop(3).map(::sense))
        }
        /** The parts of a sense that it doesn't always have start with a letter of their own, from E001 up. */
        private fun sense(s: String): Sense {
            val p = s.split('¦'); val more = HashMap<Char, String>(); val means = ArrayList<String>()
            for (x in p.drop(2)) when (x.firstOrNull()) {
                null -> {}
                in '\uE001'..'\uE007' -> more[x[0]] = x.substring(1)
                '\uE010' -> means += "literally: " + x.substring(1)
                in '\uE011'..'\uE013' -> means += x.substring(1)
                else -> means += x
            }
            fun list(c: Char) = parts(more[c] ?: "", '|')
            val from = list('\uE006').map { x -> val (flags, t) = x.split('~', limit = 2).let { it[0] to it.getOrElse(1) { "" } }; listOf(Tags.language(flags.take(3)), t).filter { it.isNotEmpty() }.joinToString(" ") + if ('w' in flags.drop(3)) ", made in Japan" else "" }
            return Sense(parts(p[0], ','), parts(p.getOrElse(1) { "" }, ','), means, list('\uE001') + list('\uE002'), list('\uE003'), list('\uE004'), parts(more['\uE005'] ?: "", '\u2028'), from)
        }
    }
}
