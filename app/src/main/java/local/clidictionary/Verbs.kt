package local.clidictionary

/** Finds the plain form of a verb or adjective: 食べなかった comes from 食べる. It only suggests, and the word list says which are real. No Android in this file. */
object Verbs {
    // What kind of word something has to be for a rule to fit it. EVEN is a V5 verb that makes て and た the usual way, which 行く and 問う don't.
    private const val V1 = 1; private const val V5 = 2; private const val SURU = 4; private const val KURU = 8; private const val ADJ = 16; private const val TE = 32
    const val IKU = 64; private const val ARU = 128; private const val NOUN = 256; private const val STEM = 512; private const val TOU = 1024; private const val EVEN = 2048
    /** The end [from] of a word becomes [to]. The word before was one of [was], and the new one has to be one of [now]. */
    private class Rule(val from: String, val to: String, val was: Int, val now: Int, val name: String)
    private const val END = 1 shl 20

    private val rules: Map<Char, List<Rule>> = buildList {
        fun add(from: String, to: String, was: Int, now: Int, name: String) { add(Rule(from, to, if (was and V5 != 0 && was and IKU == 0) was or EVEN else was, now, name)) }
        // What follows 食べ and 書き. STEM stands for that part, and is then turned into the verb.
        for ((s, n) in listOf("ます" to "polite", "ました" to "polite, past", "ません" to "polite, not", "ませんでした" to "polite, past, not", "ましょう" to "polite, let's", "まして" to "polite, and", "ながら" to "while", "なさい" to "command", "そう" to "looks like", "つつ" to "while", "に" to "in order to")) add(s, "", END, STEM, n)
        add("たい", "", ADJ, STEM, "want to"); add("やすい", "", ADJ, STEM, "easy to"); add("にくい", "", ADJ, STEM, "hard to"); add("づらい", "", ADJ, STEM, "hard to"); add("すぎる", "", V1, STEM, "too much"); add("たがる", "", V5, STEM, "wants to")
        add("過ぎる", "", V1, STEM, "too much"); add("始める", "", V1, STEM, "begin to"); add("はじめる", "", V1, STEM, "begin to"); add("続ける", "", V1, STEM, "keep on"); add("終わる", "", V5, STEM, "finish")
        // What follows 食べて.
        for ((s, k, n) in listOf(Triple("いる", V1, "is doing"), Triple("おる", V5, "is doing"), Triple("ある", V5, "has been done"), Triple("しまう", V5, "completely"), Triple("おく", V5, "in advance"), Triple("みる", V1, "try"), Triple("いく", V5 or IKU, "go on"), Triple("くる", KURU, "come to"), Triple("くれる", V1, "for me"), Triple("あげる", V1, "for someone"), Triple("もらう", V5, "have someone do"), Triple("いただく", V5, "have someone do"), Triple("くださる", ARU, "for me"), Triple("ください", END, "please"), Triple("は", END, "if"), Triple("も", END, "even if"), Triple("から", END, "after"), Triple("ほしい", ADJ, "want someone to"), Triple("欲しい", ADJ, "want someone to")))
            for (t in listOf("て", "で")) add(t + s, t, k, TE, n)
        for ((s, t, k, n) in listOf(Four("てる", "て", V1, "is doing"), Four("でる", "で", V1, "is doing"), Four("とく", "て", V5, "in advance"), Four("どく", "で", V5, "in advance"), Four("ちゃう", "て", V5, "completely"), Four("じゃう", "で", V5, "completely"), Four("ちまう", "て", V5, "completely"), Four("ちゃ", "て", END, "if"), Four("じゃ", "で", END, "if"))) add(s, t, k, TE, n)

        /** One kind of verb: its plain end, and what the end becomes in each place. */
        fun verb(end: String, kind: Int, stem: String, not: String, old: String, te: String, ta: String, ba: String, will: String, orders: List<String>, voices: List<Triple<String, Int, String>>) {
            add(stem, end, STEM, kind, ""); if (stem.isNotEmpty()) add(stem, end, END, kind, "stem")
            add(not + "ない", end, ADJ, kind, "not"); add(not + "なきゃ", end, END, kind, "must"); add(not + "なくちゃ", end, END, kind, "must"); add(not + "ないで", end, END, kind, "without")
            add(old + "ず", end, END, kind, "without"); add(old + "ずに", end, END, kind, "without"); add(old + "ぬ", end, END, kind, "not")
            val even = if (kind == V5) EVEN else kind
            add(te, end, TE or END, even, "and"); add(ta, end, END, even, "past"); add(ta + "ら", end, END, even, "if"); add(ta + "り", end, END, even, "and such"); add(ta + "って", end, END, even, "even if")
            add(ba, end, END, kind, "if"); add(will, end, END, kind, "let's")
            for (o in orders) add(o, end, END, kind, "command")
            for ((s, k, n) in voices) add(s, end, k, kind, n)
        }
        verb("る", V1, "", "", "", "て", "た", "れば", "よう", listOf("ろ", "よ"), listOf(Triple("られる", V1, "can, or is done"), Triple("れる", V1, "can"), Triple("させる", V1, "make or let"), Triple("さす", V5, "make or let")))
        for (r in listOf("うわいえおってった", "くかきけこいていた", "ぐがぎげごいでいだ", "すさしせそしてした", "つたちてとってった", "ぬなにねのんでんだ", "ぶばびべぼんでんだ", "むまみめもんでんだ", "るらりれろってった")) {
            val (u, a, i, e, o) = r.take(5).map { it.toString() }; val te = r.substring(5, 7); val ta = r.substring(7)
            verb(u, V5, i, a, a, te, ta, e + "ば", o + "う", listOf(e), listOf(Triple(e + "る", V1, "can"), Triple(a + "れる", V1, "is done"), Triple(a + "せる", V1, "make or let"), Triple(a + "す", V5, "make or let")))
        }
        verb("する", SURU, "し", "し", "せ", "して", "した", "すれば", "しよう", listOf("しろ", "せよ"), listOf(Triple("される", V1, "is done"), Triple("させる", V1, "make or let"), Triple("できる", V1, "can"), Triple("出来る", V1, "can")))
        verb("くる", KURU, "き", "こ", "こ", "きて", "きた", "くれば", "こよう", listOf("こい"), listOf(Triple("こられる", V1, "can, or is done"), Triple("これる", V1, "can"), Triple("こさせる", V1, "make or let")))
        verb("来る", KURU, "来", "来", "来", "来て", "来た", "来れば", "来よう", listOf("来い"), listOf(Triple("来られる", V1, "can, or is done"), Triple("来れる", V1, "can"), Triple("来させる", V1, "make or let")))
        // 行く, and the few verbs such as くださる and 問う that don't follow their own row.
        for ((f, n) in listOf("って" to "and", "った" to "past", "ったら" to "if", "ったり" to "and such")) add(f, "く", if (f == "って") TE or END else END, IKU, n)
        add("い", "る", STEM or END, ARU, "")
        for ((f, n) in listOf("うて" to "and", "うた" to "past")) add(f, "う", if (f == "うて") TE or END else END, TOU, n)
        // 勉強する is only in the word list as 勉強.
        add("する", "", SURU or END, NOUN, "with する")

        for ((f, t) in listOf("" to "い", "良" to "いい", "よ" to "いい")) {
            add(f + "く", t, END, ADJ, "adverb"); add(f + "くて", t, END, ADJ, "and"); add(f + "かった", t, END, ADJ, "past"); add(f + "かったら", t, END, ADJ, "if"); add(f + "ければ", t, END, ADJ, "if"); add(f + "くない", t, ADJ, ADJ, "not")
            add(f + "さ", t, END, ADJ, "-ness"); add(f + "そう", t, END, ADJ, "looks"); add(f + "すぎる", t, V1, ADJ, "too"); add(f + "くなる", t, V5, ADJ, "become"); add(f + "くする", t, SURU, ADJ, "make it"); add(f + "かろう", t, END, ADJ, "probably"); add(f + "がる", t, V5, ADJ, "feels")
        }
        add("なさそう", "ない", END, ADJ, "looks"); add("なきゃ", "ない", END, ADJ, "must")
    }.groupBy { it.from.lastOrNull() ?: ' ' }
    private data class Four(val a: String, val b: String, val c: Int, val d: String)

    /** A plain form, what kinds of word it can be, and how the word was made from it, in the order it was made. */
    class Guess(val word: String, val kinds: Int, val how: String)

    fun plain(s: String): List<Guess> {
        val out = ArrayList<Guess>(); val seen = HashSet<Pair<String, Int>>()
        fun step(w: String, kinds: Int, how: List<String>) {
            if (how.size > 8) return
            // Some rules, such as the ones for 食べ, have no end of their own to match.
            for (r in rules[w.last()].orEmpty() + rules[' '].orEmpty()) {
                if (r.was and kinds == 0 || !w.endsWith(r.from) || w.length == r.from.length && r.to.length < 2) continue
                val t = w.dropLast(r.from.length) + r.to; // The て of 食べている says nothing by itself.
                val h = if (r.name.isEmpty() || r.name == "and" && how.isNotEmpty()) how else listOf(r.name) + how
                if (!seen.add(t to r.now)) continue
                if (r.now and (STEM or TE) == 0) out += Guess(t, r.now, h.joinToString(", "))
                step(t, r.now, h)
            }
        }
        if (s.isNotEmpty() && s.length < 40) step(s, END or V1 or V5 or SURU or KURU or ADJ or TE or IKU or ARU or EVEN, emptyList())
        return out
    }

    /** Whether a word can be what the guess says it is. */
    fun fits(w: Word, kinds: Int) = w.senses.any { s -> s.kinds.any { kinds and of(it) != 0 } }
    private fun of(k: String) = when {
        k == "v5k-s" -> V5 or IKU; k == "v5aru" -> V5 or ARU or EVEN; k == "v5u-s" -> V5 or TOU; k.startsWith("v5") -> V5 or EVEN; k == "v1" || k == "v1-s" -> V1
        k == "vs-i" || k == "vs-s" || k == "vs-c" -> SURU; k == "vk" -> KURU; k == "vs" -> NOUN; k == "adj-i" || k == "adj-ix" || k == "aux-adj" -> ADJ; else -> 0
    }
}
