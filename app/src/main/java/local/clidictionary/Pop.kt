package local.clidictionary

import android.app.Activity
import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.concurrent.thread

/** "CLI dictionary" in the menu of selected text: what was found, in a box over the other app. A tap opens the app itself. */
class Pop : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        // No picture of the text among the recent apps.
        setRecentsScreenshotEnabled(false)
        val s = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()?.take(300).orEmpty()
        val list = column(); val m = dp(10)
        list.addView(text("looking…", DIM))
        setContentView(column().apply {
            setPadding(m, m, m, 0); setBackgroundResource(R.drawable.chip)
            addView(ScrollView(context).apply { id = R.id.page; addView(list) }, LinearLayout.LayoutParams(MATCH, WRAP, 1f))
            addView(LinearLayout(context).apply { addView(button("[ open ]") { open(s) }.apply { setPadding(dp(6), 0, dp(20), 0) }); addView(button("[ close ]") { finish() }) })
        })
        window.setLayout((resources.displayMetrics.widthPixels * .94f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        thread {
            val search = Store.search(this); val g = search.all(s)
            runOnUiThread { if (!isDestroyed) {
                list.removeAllViews()
                val pages = Pages(this, search, { open(s, it) }, { open(it) }, { open(it) })
                // One word is shown whole. More are shown as a list.
                val one = g.firstOrNull()?.hits?.singleOrNull()
                if (g.isEmpty()) list.addView(text("nothing found for ${s.take(60)}", DIM).apply { setPadding(dp(6), dp(10), 0, dp(10)) })
                else if (one != null && (g.size == 1 || g[0].title.isEmpty())) { list.addView(pages.word(one.word)); Store.add(this, one.word) }
                else list.addView(pages.found(g, s, 4))
            } }
        }
    }
    private fun open(q: String, w: Word? = null) {
        startActivity(Intent(this, Main::class.java).setAction(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY, q).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).apply { if (w != null) { putExtra(Main.WORD, w.n); putExtra(Main.ID, w.id) } }); finish()
    }
}
