package local.clidictionary

import android.app.Activity
import android.app.SearchManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Uses the real screens at the Flip 7's size. Pictures go to app/build/shots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h960dp-420dpi")
class ScreenTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var a: Activity
    private lateinit var c: ActivityController<out Activity>
    @Before fun start() { Store.forget(app) }

    private fun main(i: Intent = Intent(Intent.ACTION_MAIN), saved: Bundle? = null) { c = Robolectric.buildActivity(Main::class.java, i).also { if (saved == null) it.setup() else it.setup(saved) }; a = c.get(); settle() }
    private fun views(v: View = a.window.decorView): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun texts() = views().filterIsInstance<TextView>().filter { it.isShown }.map { it.text.toString() }
    private fun has(t: String) = texts().any { t in it }.also { if (!it) println("no $t in ${texts()}") }
    /** Waits for the search, which is done on another thread. */
    private fun settle() { repeat(40) { Thread.sleep(10); shadowOf(Looper.getMainLooper()).idle() } }
    private fun type(s: String) { a.findViewById<EditText>(R.id.prompt).setText(s); settle() }
    private fun tap(t: String) { var v: View? = views().filterIsInstance<TextView>().firstOrNull { it.isShown && t in it.text } ?: error("no $t in ${texts()}"); while (v != null && !v.hasOnClickListeners()) v = v.parent as? View; v!!.performClick(); settle() }
    private fun back() { views().filterIsInstance<TextView>().first { it.text == "< back" }.performClick(); settle() }
    private fun shot(name: String) {
        val v = a.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        File("build/shots").mkdirs(); File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun findsAndOpensAWord() {
        main(); assertTrue(has("Words you look at")); type("食べなかった"); shot("1-changed"); assertTrue(has("(not, past)")); tap("食べる")
        assertTrue(has("to live on")); assertTrue(has("[ copy reading ]")); shot("2-word"); tap("[ copy ]")
        assertEquals("食べる", app.getSystemService(android.content.ClipboardManager::class.java).primaryClip!!.getItemAt(0).text); tap("eat; food"); assertTrue(has("9 strokes"))
    }
    @Test fun aWordItsKanjiAndBack() {
        main(); type("steel"); shot("3-english"); tap("鋼鉄"); assertTrue(has("[ copy ]")); shot("4-kanji-in-word")
        val row = views().filterIsInstance<TextView>().last { it.text.toString() == "鋼" }; (row.parent as View).performClick(); settle()
        assertTrue(texts().toString(), has("16 strokes")); shot("5-kanji"); back(); assertTrue(has("[ copy ]")); back(); assertTrue(has("はがね")); assertFalse(has("< back"))
    }
    @Test fun recentWords() {
        main(); type("sake"); shot("6-two-boxes"); tap("酒"); type(""); assertTrue(has("[ forget these ]")); assertTrue(has("酒")); shot("7-recent"); tap("酒"); assertTrue(has("alcohol")); assertEquals(1, Store.seen(app).size)
        Store.forget(app); assertEquals(0, Store.seen(app).size)
    }
    @Test fun aSentence() { main(); type("学校に行きました。昨日は雨が降っていた。"); shot("8-sentence"); assertTrue(has("行きました")); assertTrue(has("昨日")) }
    @Test fun moreAndNothing() { main(); type("water"); assertTrue(has("+ ")); val n = texts().size; tap(" more"); assertTrue(texts().size > n); type("xyzzy"); assertTrue(has("nothing found")) }
    @Test fun aSingleKanji() { main(); type("水"); assertTrue(has("with 水") || texts().size > 10); shot("9-one-kanji") }
    @Test fun aboutPage() { main(); tap("[ about ]"); assertTrue(has("edrdg.org/edrdg/licence.html")); shot("10-about") }
    @Test fun fromAnotherApp() {
        main(Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY, "溶接")); assertTrue(has("welding"))
        c.newIntent(Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY, "bolt")); settle(); assertTrue(has("ボルト"))
    }
    @Test fun survivesARestart() {
        main(); type("steel"); tap("鋼鉄"); val b = Bundle(); c.saveInstanceState(b); c.pause().stop().destroy()
        main(saved = b); assertTrue(has("[ copy ]")); back(); assertTrue(has("はがね"))
    }
    private fun pop(t: String) { c = Robolectric.buildActivity(Pop::class.java, Intent(Intent.ACTION_PROCESS_TEXT).putExtra(Intent.EXTRA_PROCESS_TEXT, t)).setup(); a = c.get(); settle() }
    @Test fun selectedText() {
        pop("溶接しました"); assertTrue(has("welding")); shot("11-selected-word"); pop("取扱説明書をよく読んでください。"); assertTrue(has("読む")); shot("12-selected-text")
        pop("xyzzy"); assertTrue(has("nothing found")); pop(""); assertTrue(has("[ close ]")); pop("water"); tap("[ open ]"); assertEquals("water", shadowOf(app).nextStartedActivity?.getStringExtra(SearchManager.QUERY) ?: shadowOf(a).nextStartedActivity.getStringExtra(SearchManager.QUERY))
    }
    @Test @Config(qualifiers = "w360dp-h380dp-420dpi") fun frontScreen() { main(); type("bolt"); shot("13-front"); assertTrue(has("ボルト")) }
    @Test fun noPermissions() { assertEquals(0, app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions?.size ?: 0) }
}
