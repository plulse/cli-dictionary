package local.clidictionary

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout

/** Draws what was found, a word, and a kanji. The main page and the box over other apps share it. [go] looks something up. */
class Pages(private val c: Context, private val search: Search, private val openWord: (Word) -> Unit, private val openKanji: (String) -> Unit, private val go: (String) -> Unit) {
    private fun mix(vararg parts: Triple<String, Int, Float>) = SpannableStringBuilder().apply {
        for ((t, colour, size) in parts) { val at = length; append(t); setSpan(ForegroundColorSpan(colour), at, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); if (size != 1f) setSpan(RelativeSizeSpan(size), at, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
    }
    private fun tappable(v: View, tap: () -> Unit) = v.apply { background = pressable(); setPadding(c.dp(6), c.dp(7), c.dp(6), c.dp(7)); isFocusable = true; setOnClickListener { tap() } }

    /** A word in a list: how it is written and read, and its meanings below. */
    fun row(title: String, reading: String, means: String, how: String = "", tap: () -> Unit): View = tappable(c.column().apply {
        addView(c.text(mix(Triple(title, HI, 1f), Triple(if (reading.isEmpty()) "" else "  $reading", FG, .8f), Triple(if (how.isEmpty()) "" else "  ($how)", WARN, .7f)), size = 19f))
        addView(c.text(means, DIM, 14f).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
    }, tap)
    private fun row(h: Search.Hit) = row(h.title, h.reading, h.word.short, h.how) { openWord(h.word) }

    /** Each group in its own box, with the first few words of it. */
    fun found(groups: List<Search.Group>, q: String, first: Int = 8): View = c.column().apply {
        q.trim().takeIf { t -> t.codePointCount(0, t.length) == 1 && Dict.isKanji(t.codePointAt(0)) }?.let { t -> search.dict.kanji(t)?.let { k -> addView(Panel(c, "kanji").apply { addView(kanjiRow(k)) }) } }
        // Two boxes at once share the space, so that the second can be seen without scrolling.
        for (g in groups) addView(Panel(c, g.title.ifEmpty { if (g.hits.size == 1) "1 word" else "${g.hits.size} words" }).apply {
            val now = if (groups.size > 1) minOf(first, 5) else first
            for (h in g.hits.take(now)) addView(row(h))
            if (g.hits.size > now) { lateinit var b: View; b = c.button("+ ${g.hits.size - now} more") { removeView(b); for (h in g.hits.drop(now)) addView(row(h)) }; addView(b) }
        })
    }

    private fun kanjiRow(k: Kanji) = tappable(LinearLayout(c).apply {
        gravity = Gravity.CENTER_VERTICAL; addView(c.text(k.char, HI, 30f)); addView(c.text(k.means.ifEmpty { "no meaning is known" }, FG, 14f).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(c.dp(14), 0, 0, 0) }, LinearLayout.LayoutParams(0, WRAP, 1f))
    }) { openKanji(k.char) }

    private fun title(t: String) = c.text(t, HI, 34f).apply { setTextIsSelectable(true); accessibilityDelegate = object : View.AccessibilityDelegate() { override fun onInitializeAccessibilityNodeInfo(v: View, i: AccessibilityNodeInfo) { super.onInitializeAccessibilityNodeInfo(v, i); i.isHeading = true } } }
    private fun small(t: String, colour: Int = DIM) = c.text(t, colour, 13f).apply { setPadding(0, c.dp(3), 0, 0) }
    fun copy(t: String) { c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("word", t)) }

    /** Everything about a word. */
    fun word(w: Word): View = c.column().apply {
        setPadding(c.dp(6), c.dp(6), c.dp(6), 0)
        addView(title(w.title))
        if (w.reading.isNotEmpty()) addView(c.text(w.reading, FG, 20f).apply { setTextIsSelectable(true) })
        if (w.common) addView(small("common word"))
        addView(LinearLayout(c).apply { addView(c.button("[ copy ]") { copy(w.title) }.apply { setPadding(0, 0, c.dp(20), 0) }); if (w.reading.isNotEmpty()) addView(c.button("[ copy reading ]") { copy(w.reading) }.apply { setPadding(0, 0, 0, 0) }) })
        var last = ""
        w.senses.forEachIndexed { i, s ->
            val kinds = Tags.of(s.kinds)
            if (kinds != last) addView(small(kinds).apply { setPadding(0, c.dp(10), 0, 0) }); last = kinds
            addView(LinearLayout(c).apply {
                setPadding(0, c.dp(5), 0, 0)
                if (w.senses.size > 1) addView(c.text("${i + 1}", DIM, 16f).apply { minWidth = c.dp(30) })
                addView(c.column().apply {
                    addView(c.text(s.means.joinToString("; "), FG, 16f).apply { setTextIsSelectable(true) })
                    if (s.marks.isNotEmpty()) addView(small(Tags.of(s.marks), if (s.marks.any { it in listOf("vulg", "derog", "sens", "X") }) WARN else DIM))
                    if (s.onlyFor.isNotEmpty()) addView(small("only for ${s.onlyFor.joinToString(", ")}"))
                    for (n in s.notes) addView(small(n))
                    if (s.from.isNotEmpty()) addView(small("from ${s.from.joinToString(", ")}"))
                    for ((name, l) in listOf("see" to s.see, "opposite" to s.opposite)) for (x in l) addView(c.button("$name ${x.replace(number, "")}") { go(x.substringBefore('・').takeIf { '・' in x && Dict.kanjiIn(x.substringBefore('・')).isNotEmpty() } ?: x.replace(number, "")) }.apply { textSize = 14f; setPadding(0, 0, c.dp(8), 0) })
                }, LinearLayout.LayoutParams(0, WRAP, 1f))
            })
        }
        val other = (w.forms + w.readings).filter { !it.hidden && it.text != w.title && it.text != w.reading }
        if (other.isNotEmpty()) addView(Panel(c, "also").apply { for (o in other) addView(c.text(mix(Triple(o.text, FG, 1f), Triple((listOf(Tags.of(o.marks)) + if (o.only.isEmpty()) "" else "only for ${o.only.joinToString(", ")}").filter { it.isNotEmpty() }.joinToString(", ").let { if (it.isEmpty()) "" else "  $it" }, DIM, .8f)), size = 17f).apply { setTextIsSelectable(true); setPadding(c.dp(6), c.dp(3), 0, c.dp(3)) }) })
        val k = Dict.kanjiIn(w.forms.firstOrNull { !it.hidden }?.text ?: "").mapNotNull { search.dict.kanji(it) }
        if (k.isNotEmpty()) addView(Panel(c, "kanji").apply { for (x in k) addView(kanjiRow(x)) })
    }

    /** Everything about a kanji, and the commonest words written with it. */
    fun kanji(k: Kanji): View = c.column().apply {
        setPadding(c.dp(6), c.dp(6), c.dp(6), 0)
        addView(c.text(k.char, HI, 72f).apply { setTextIsSelectable(true) })
        addView(c.text(k.means, FG, 17f).apply { setTextIsSelectable(true) })
        val facts = listOf(if (k.strokes == 1) "1 stroke" else "${k.strokes} strokes", when (k.grade) { 0 -> ""; in 1..6 -> "taught in grade ${k.grade}"; 8 -> "taught in high school"; else -> "used in names" }, if (k.jlpt.isEmpty()) "" else "about JLPT ${k.jlpt}")
        addView(small(facts.filter { it.isNotEmpty() }.joinToString(", ")))
        for ((name, l) in listOf("on" to k.on, "kun" to k.kun)) if (l.isNotEmpty()) addView(LinearLayout(c).apply { setPadding(0, c.dp(8), 0, 0); addView(c.text(name, DIM, 16f).apply { minWidth = c.dp(44) }); addView(c.text(l.joinToString("、"), FG, 18f).apply { setTextIsSelectable(true) }, LinearLayout.LayoutParams(0, WRAP, 1f)) })
        if (k.kun.any { '.' in it }) addView(small("what comes after the dot is written in kana"))
        addView(c.button("[ copy ]") { copy(k.char) }.apply { setPadding(0, 0, c.dp(20), 0) })
        // The kanji by itself was just shown, so only its words are left.
        val l = search.with(k.char); if (l.isNotEmpty()) addView(found(listOf(Search.Group("words with ${k.char}", l)), "", 20))
    }
    private companion object { val number = Regex("・\\d+$") }
}
