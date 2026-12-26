package local.clidictionary

import android.app.Activity
import android.app.AlertDialog
import android.app.SearchManager
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import java.util.Locale
import java.util.concurrent.Executors

/** The prompt at the bottom, and above it what was found, a word, a kanji or the words looked at lately. */
class Main : Activity() {
    /** A page on top of the search. [y] is how far down it was scrolled when another one was opened. */
    private class Page(val word: Int = -1, val kanji: String = "", val about: Boolean = false, var y: Int = 0)
    private val open = ArrayList<Page>()
    private var listAt = 0
    private lateinit var prompt: EditText
    private lateinit var scroll: ScrollView
    private lateinit var wipe: View
    private lateinit var search: Search
    private lateinit var pages: Pages
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var asked = 0
    private var found: Pair<String, List<Search.Group>> = "" to emptyList()
    private var quiet = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        search = Store.search(this)
        pages = Pages(this, search, { show(Page(word = it.n)) }, { show(Page(kanji = it)) }, { look(it) })
        prompt = EditText(this).apply {
            id = R.id.prompt; typeface = hack; setTextColor(FG); setHintTextColor(DIM); hint = "kanji, kana, romaji or english"; textSize = 16f; background = null; minHeight = dp(52); setPadding(0, 0, 0, 0)
            textLocale = Locale.JAPAN; setTextCursorDrawable(GradientDrawable().apply { setColor(FG); setSize(dp(2), 0) })
            isSingleLine = true; inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable) { if (!quiet) { open.clear(); listAt = 0; find() } }
            })
            setOnEditorActionListener { _, _, _ -> hideKeyboard(); true }
            // The page keeps the text itself. If the box did too, putting it back would count as typing and close the open word.
            isSaveEnabled = false
            // Touching the prompt on a word's page goes back to the search.
            setOnClickListener { if (open.isNotEmpty()) { open.clear(); draw() } }
        }
        wipe = button("x") { prompt.setText(""); showKeyboard() }.apply { minWidth = dp(48); gravity = android.view.Gravity.CENTER; contentDescription = "clear" }
        scroll = ScrollView(this).apply { id = R.id.page; isFillViewport = true }
        val root = column().apply {
            // Without this the prompt would take the focus, and open the keyboard, on its own.
            isFocusableInTouchMode = true
            addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f)); addView(line())
            addView(LinearLayout(context).apply { gravity = android.view.Gravity.CENTER_VERTICAL; addView(text("> ", size = 16f)); addView(prompt, LinearLayout.LayoutParams(0, WRAP, 1f)); addView(wipe) })
            setOnApplyWindowInsetsListener { v, i -> val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout()); v.setPadding(s.left + dp(10), s.top, s.right + dp(10), s.bottom); WindowInsets.CONSUMED }
        }
        setContentView(root)
        // The first use of the kanji unpacks them all, so that is done before anyone waits for it.
        worker.execute { search.dict.kanji("字") }
        if (b != null) {
            put(b.getString("q", ""))
            val w = b.getIntArray("words") ?: IntArray(0); val k = b.getStringArray("kanji") ?: emptyArray()
            // The words are renumbered when the word list is updated, so then the pages are left out.
            if (b.getString("date") == search.dict.date) for (i in w.indices) open += Page(w[i], k[i], w[i] < 0 && k[i].isEmpty())
            find()
        } else begin(intent)
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); if (i.action != Intent.ACTION_MAIN) begin(i) }
    override fun onSaveInstanceState(b: Bundle) {
        super.onSaveInstanceState(b); b.putString("q", prompt.text.toString()); b.putString("date", search.dict.date)
        b.putIntArray("words", open.map { it.word }.toIntArray()); b.putStringArray("kanji", open.map { it.kanji }.toTypedArray())
    }
    override fun onDestroy() { asked++; worker.shutdown(); super.onDestroy() }

    /** Starts with a word from another app, or with an empty prompt and the keyboard open. */
    private fun begin(i: Intent) {
        val q = i.getStringExtra(SearchManager.QUERY)?.trim()?.take(300)
        if (q.isNullOrEmpty()) { find(); showKeyboard(); return }
        look(q); val n = i.getIntExtra(WORD, -1); if (n in 0 until search.dict.size && search.dict.word(n).id == i.getIntExtra(ID, -1)) show(Page(word = n))
    }

    private fun put(q: String) { quiet = true; prompt.setText(q); prompt.setSelection(prompt.length()); quiet = false }
    /** Looks something up as if it had been typed. */
    private fun look(q: String) { put(q); open.clear(); listAt = 0; find(); hideKeyboard() }
    private fun find() {
        val q = prompt.text.toString(); val n = ++asked
        if (q.isBlank()) { found = "" to emptyList(); draw(); return }
        worker.execute { if (n == asked) { val g = search.all(q); runOnUiThread { if (n == asked) { found = q to g; draw() } } } }
    }

    private fun show(p: Page) {
        if (open.isEmpty()) listAt = scroll.scrollY else open.last().y = scroll.scrollY
        if (p.word >= 0) Store.add(this, search.dict.word(p.word))
        open += p; hideKeyboard(); draw()
    }
    private val goBack = OnBackInvokedCallback { back() }
    private var catching = false
    private fun back() { if (open.isNotEmpty()) open.removeAt(open.lastIndex) else prompt.setText(""); draw() }

    private fun draw() {
        val p = open.lastOrNull(); val q = prompt.text.toString()
        wipe.visibility = if (q.isEmpty()) View.INVISIBLE else View.VISIBLE
        val v = column().apply { setPadding(0, 0, 0, dp(16)) }
        if (p != null) v.addView(button("< back") { back() }.apply { layoutParams = LinearLayout.LayoutParams(WRAP, WRAP) })
        when {
            p == null && q.isBlank() -> start(v)
            p == null -> { v.addView(pages.found(found.second, found.first)); if (found.second.isEmpty()) v.addView(text(if (found.first == q) "nothing found" else "", DIM).apply { setPadding(dp(6), dp(16), 0, 0) }) }
            p.about -> about(v)
            p.word >= 0 -> v.addView(pages.word(search.dict.word(p.word)))
            else -> search.dict.kanji(p.kanji)?.let { v.addView(pages.kanji(it)) }
        }
        scroll.removeAllViews(); scroll.addView(v)
        val y = p?.y ?: listAt; scroll.scrollTo(0, 0); if (y > 0) scroll.post { scroll.scrollTo(0, y) }
        // With nothing to go back to, Android closes the app itself, with its own animation.
        val want = p != null || q.isNotEmpty()
        if (want != catching) { catching = want; if (want) onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, goBack) else onBackInvokedDispatcher.unregisterOnBackInvokedCallback(goBack) }
    }

    /** Before anything is typed: the words that were looked at. */
    private fun start(v: LinearLayout) {
        val l = Store.seen(this)
        v.addView(Panel(this, "recent").apply {
            if (l.isEmpty()) addView(text("Words you look at are kept here, on this phone only.", DIM).apply { setPadding(dp(6), dp(6), dp(6), dp(6)) })
            for (s in l) addView(pages.row(s.title, s.reading, s.means) { val w = search.word(s.title).firstOrNull { it.word.id == s.id }; if (w != null) show(Page(word = w.word.n)) else look(s.title) })
        })
        if (l.isNotEmpty()) v.addView(button("[ forget these ]") { AlertDialog.Builder(this).setMessage("Forget the words you looked at?").setPositiveButton("forget") { _, _ -> Store.forget(this); draw() }.setNegativeButton("cancel", null).show() })
        v.addView(button("[ about ]") { show(Page(about = true)) })
    }

    private fun about(v: LinearLayout) {
        v.addView(column().apply {
            setPadding(dp(6), 0, dp(6), 0)
            addView(text("CLI DICTIONARY ${packageManager.getPackageInfo(packageName, 0).versionName}", HI, 20f))
            addView(text("${"%,d".format(search.dict.size)} words, from ${search.dict.date}", DIM).apply { setPadding(0, dp(4), 0, dp(12)) })
            addView(text(assets.open("about.txt").bufferedReader().readText().trim(), FG, 14f).apply { setTextIsSelectable(true) })
        })
    }

    private fun showKeyboard() { prompt.requestFocus(); prompt.post { getSystemService(InputMethodManager::class.java).showSoftInput(prompt, 0); window.insetsController?.show(WindowInsets.Type.ime()) } }
    private fun hideKeyboard() { prompt.clearFocus(); getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(prompt.windowToken, 0) }

    companion object { const val WORD = "word"; const val ID = "id" }
}
