package local.clidictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

/** Looks things up in the real word list. */
class SearchTest {
    private fun titles(q: String, group: Int = 0) = s.all(q).getOrNull(group)?.hits?.map { it.title }.orEmpty()
    private fun first(q: String) = titles(q).firstOrNull()
    private fun how(q: String, w: String) = s.word(q).firstOrNull { it.title == w }?.how

    @Test fun kanjiKanaAndRomaji() {
        for (q in listOf("食べる", "たべる", "タベル", "ﾀﾍﾞﾙ", "taberu", "Taberu")) assertEquals(q, "食べる", first(q))
        assertEquals(listOf("神", "紙", "髪"), titles("かみ").take(3).sorted())
        assertEquals("コーヒー", first("koohii")); assertEquals("コーヒー", first("kōhī")); assertEquals("こんにちは", first("konnichiwa")); assertEquals("東京", s.all("tokyo").first { it.title.startsWith("read") }.hits[0].title)
        assertEquals("蜘蛛", first("蜘蛛")); assertEquals("くも", s.word("蜘蛛")[0].word.title)
    }
    @Test fun english() {
        for ((q, w) in listOf("water" to "水", "to eat" to "食べる", "steel" to "鋼", "Welding" to "溶接", "good morning" to "おはよう", "dictionary" to "辞書", "colour" to "色", "color" to "色", "the dog" to "犬", "I" to "私")) assertEquals(q, w, first(q))
        assertTrue(titles("bolts").toString(), "ボルト" in titles("bolts")); assertTrue(titles("take off").take(5).toString(), "脱ぐ" in titles("take off").take(5))
    }
    @Test fun changedWords() {
        for ((q, w, h) in listOf(Triple("食べなかった", "食べる", "not, past"), Triple("食べていませんでした", "食べる", "is doing, polite, past, not"), Triple("行った", "行く", "past"), Triple("行かなければ", "行く", "not, if"), Triple("勉強していた", "勉強", "with する, is doing, past"), Triple("来なかった", "来る", "not, past"), Triple("高くなかった", "高い", "not, past"),
            Triple("読める", "読む", "can"), Triple("飲まされた", "飲む", "make or let, is done, past"), Triple("いらっしゃいます", "いらっしゃる", "polite"), Triple("泳いで", "泳ぐ", "and"), Triple("書きたくない", "書く", "want to, not"), Triple("しました", "する", "polite, past"), Triple("見られる", "見る", "can, or is done"), Triple("問うた", "問う", "past"))) assertEquals(q, h, how(q, w))
        assertEquals("いい", s.word("よかった")[0].title); assertEquals("行く", first("行った"))
        // Endings that look right but aren't: 行く has no 行いた.
        assertEquals(null, how("行いた", "行く")); assertEquals(emptyList<String>(), s.word("犬なかった").map { it.title })
    }
    @Test fun aSentence() {
        val g = s.all("学校に行きました。昨日は雨が降っていたので、傘を持って行った。\nabc 123")
        assertEquals(listOf("学校", "行きました", "昨日", "雨が降っていた", "傘", "持って行った"), g.map { it.title }); assertEquals("行く", g[1].hits[0].title)
    }
    @Test fun kanjiAndTheirWords() {
        val k = s.dict.kanji("鋼")!!; assertEquals(16, k.strokes); assertTrue("コウ" in k.on); assertTrue(k.means.contains("steel")); assertTrue(s.with("鋼").all { "鋼" in it.title })
        assertTrue("a rare one", s.dict.kanji("鼠")!!.means.contains("rat")); assertEquals(null, s.dict.kanji("あ")); assertEquals("with 鋼", s.all("鋼")[1].title)
    }
    /** Every word can be read, and every way to write it leads back to it. */
    @Test fun theWholeList() {
        val d = s.dict; assertTrue(d.size > 200000); var ways = 0; val codes = HashSet<String>()
        for (n in 0 until d.size) {
            val w = d.word(n); assertTrue("$n has no reading", w.readings.isNotEmpty()); assertTrue("${w.title} has no meaning", w.senses.isNotEmpty() && w.senses.all { it.means.isNotEmpty() })
            for (x in w.senses) { codes += x.kinds; codes += x.marks; for (t in x.means + x.see + x.opposite + x.notes + x.from) assertTrue("${w.title}: $t", t.none { it in '\uE000'..'\uF8FF' || it == '¦' }) }
            if (n % 23 == 0) for (x in w.forms + w.readings) { ways++; val k = Dict.plain(x.text); if (k.isNotEmpty()) assertTrue("${x.text} doesn't lead to ${w.id}", d.ways.find(k).any { it.word == n }) }
        }
        assertTrue(ways > 10000)
        val bare = codes.filter { Tags.of(it) == it && it !in listOf("noun", "vulgar", "rare", "person", "place", "go") }; println("codes shown as they are: $bare")
    }
    @Test fun oddThings() {
        for (q in listOf("", " ", "・", "'", "。。。", "xyzzy", "😀", "ー", "っ", "n", "-", "a".repeat(400), "あ".repeat(400), "漢".repeat(400), "ab漢cd", "\u0000", "𠮟る", "%s", "ん")) { val t = System.nanoTime(); s.all(q); val ms = (System.nanoTime() - t) / 1000000; assertTrue("$q took $ms ms", ms < 3000) }
        assertEquals("叱る", s.word("𠮟る").firstOrNull()?.word?.forms?.first()?.text)
    }
    @Test fun isQuick() {
        val l = listOf("a", "k", "ka", "か", "し", "to", "water", "of the", "食べなかった", "水", "人", "i", "koukousei", "学校に行きました"); for (q in l) s.all(q)
        for (q in l) { val t = System.nanoTime(); s.all(q); val ms = (System.nanoTime() - t) / 1000000; println("$q: $ms ms"); assertTrue("$q took $ms ms", ms < 400) }
    }
    private companion object { val s = Search(Dict(ByteBuffer.wrap(File("src/main/assets/words.dict").readBytes()))) }
}
