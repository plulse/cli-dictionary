package local.clidictionary

/** Kana from Latin letters. No Android in this file. */
object Romaji {
    private val kana = HashMap<String, String>().apply {
        fun row(c: String, k: String) = "aiueo".forEachIndexed { i, v -> if (k[i] != '-') put(c + v, k[i].toString()) }
        row("", "あいうえお"); row("k", "かきくけこ"); row("g", "がぎぐげご"); row("s", "さしすせそ"); row("z", "ざじずぜぞ"); row("t", "たちつてと"); row("d", "だぢづでど"); row("n", "なにぬねの")
        row("h", "はひふへほ"); row("b", "ばびぶべぼ"); row("p", "ぱぴぷぺぽ"); row("m", "まみむめも"); row("r", "らりるれろ"); row("y", "や-ゆ-よ"); row("w", "わ---を")
        fun small(c: String, k: String, all: Boolean = false) { put(c + "a", k + "ゃ"); put(c + "u", k + "ゅ"); put(c + "o", k + "ょ"); if (all) { put(c + "e", k + "ぇ") } }
        for ((c, k) in listOf("ky" to "き", "gy" to "ぎ", "ny" to "に", "hy" to "ひ", "by" to "び", "py" to "ぴ", "my" to "み", "ry" to "り")) small(c, k)
        for ((c, k) in listOf("sh" to "し", "sy" to "し", "ch" to "ち", "ty" to "ち", "cy" to "ち", "j" to "じ", "jy" to "じ", "zy" to "じ", "dy" to "ぢ")) small(c, k, true)
        put("shi", "し"); put("chi", "ち"); put("tsu", "つ"); put("ji", "じ"); put("fu", "ふ")
        put("fa", "ふぁ"); put("fi", "ふぃ"); put("fe", "ふぇ"); put("fo", "ふぉ"); put("va", "ゔぁ"); put("vi", "ゔぃ"); put("vu", "ゔ"); put("ve", "ゔぇ"); put("vo", "ゔぉ")
        put("wi", "うぃ"); put("we", "うぇ"); put("thi", "てぃ"); put("dhi", "でぃ"); put("dhu", "でゅ"); put("tsa", "つぁ"); put("she", "しぇ"); put("je", "じぇ"); put("che", "ちぇ"); put("-", "ー")
    }

    /** The kana for [s], or null if it isn't romaji. A line over a vowel is おう in some words, and with [bar] it is ー as in コーヒー. */
    fun kana(s: String, bar: Boolean = false): String? {
        val t = java.text.Normalizer.normalize(s.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFC).filter { it != ' ' }.map { if (bar && it in "āīūēōôû") "aiueoou"["āīūēōôû".indexOf(it)] + "-" else when (it) { 'ā' -> "aa"; 'ī' -> "ii"; 'ū' -> "uu"; 'ē' -> "ei"; 'ō', 'ô' -> "ou"; 'û' -> "uu"; else -> it.toString() } }.joinToString("")
        val out = StringBuilder(); var i = 0
        while (i < t.length) {
            val c = t[i]; val next = t.getOrNull(i + 1)
            if (c == 'n' && (next == null || next == '\'' || next !in "aiueoyn")) { out.append('ん'); i += if (next == '\'') 2 else 1; continue }
            // konnichiwa has ん and に. In "nn" at the end, both letters are one ん.
            if (c == 'n' && next == 'n') { out.append('ん'); i += if (i + 2 == t.length) 2 else 1; continue }
            if (c == 'm' && next != null && next in "bpm") { out.append('ん'); i++; continue }
            if (c == next && c !in "aiueon-" || c == 't' && t.startsWith("tch", i)) { out.append('っ'); i++; continue }
            val n = (4 downTo 1).firstOrNull { i + it <= t.length && t.substring(i, i + it) in kana } ?: return null
            out.append(kana[t.substring(i, i + n)]); i += n
        }
        return out.toString().ifEmpty { null }
    }

    /** Ways to read it if long sounds were left out or doubled: tokyo is とうきょう, and koohii is コーヒー. The first is [s] itself. */
    fun longer(s: String): List<String> {
        var l = listOf("")
        for ((i, c) in s.withIndex()) {
            val o = c in "おこごそぞとどのほぼぽもよろょ"; val u = c in "うくぐすずつづぬふぶぷむゆるゅ"; val before = s.getOrNull(i - 1)
            val same = before != null && (before.toString() + c).let { p -> row(p[0]) == p[1] }
            l = l.flatMap { x -> buildList { add(x + c); if (same) add(x + 'ー'); if ((o || u) && s.getOrNull(i + 1) !in listOf('う', 'お', 'ー')) add(x + c + 'う') } }
            if (l.size > 256) l = l.take(256)
        }
        return l
    }
    private fun row(c: Char) = when (c) { in "あかがさざただなはばぱまやらわゃ" -> 'あ'; in "いきぎしじちぢにひびぴみり" -> 'い'; in "うくぐすずつづぬふぶぷむゆるゅ" -> 'う'; in "えけげせぜてでねへべぺめれ" -> 'え'; in "おこごそぞとどのほぼぽもよろょ" -> 'お'; else -> ' ' }
}
