package local.clidictionary

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

// The colours and parts of CLI Launcher.
const val FG = 0xFF00EB46.toInt()
const val DIM = 0xFF00962D.toInt()
const val DARK = 0xFF005F1E.toInt()
const val HI = 0xFFC8FFD5.toInt()
const val WARN = 0xFFE6FF4D.toInt()
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()
val Context.hack: Typeface get() = resources.getFont(R.font.hack_regular)

/** No background until pressed. */
fun pressable(): Drawable = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_pressed), ColorDrawable(DARK))
    addState(intArrayOf(android.R.attr.state_focused), ColorDrawable(DARK))
    addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
}

fun Context.text(s: CharSequence, colour: Int = FG, size: Float = 15f) = TextView(this).apply {
    text = s; typeface = hack; setTextColor(colour); textSize = size
    // Some kanji are drawn differently in Chinese, so the phone has to be told that this is Japanese.
    textLocale = Locale.JAPAN
}

fun Context.button(s: CharSequence, tap: () -> Unit) = text(s, WARN).apply {
    gravity = Gravity.CENTER_VERTICAL; minHeight = dp(48); setPadding(dp(8), 0, dp(8), 0); background = pressable(); setOnClickListener { tap() }
}

fun Context.column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
fun Context.line() = View(this).apply { setBackgroundColor(DARK); layoutParams = LinearLayout.LayoutParams(MATCH, dp(1)) }

/** A box with its title set into the top edge. */
class Panel(c: Context, private val title: String) : LinearLayout(c) {
    private val edge = Paint().apply { color = DARK; style = Paint.Style.STROKE; strokeWidth = c.dp(1).toFloat() }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DIM; typeface = c.hack; textLocale = Locale.JAPAN; textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14f, c.resources.displayMetrics) }
    init {
        orientation = VERTICAL; setWillNotDraw(false); setPadding(c.dp(6), ink.textSize.toInt() + c.dp(4), c.dp(6), c.dp(6))
        layoutParams = LayoutParams(MATCH, WRAP).apply { topMargin = c.dp(10) }
    }
    override fun onDraw(g: Canvas) {
        val y = ink.textSize * .6f; val h = edge.strokeWidth / 2; val x = context.dp(16).toFloat(); val from = x - context.dp(6)
        // A long title, such as one with a whole sentence in it, is cut to fit.
        val t = android.text.TextUtils.ellipsize(title, android.text.TextPaint(ink), width - 2 * x, android.text.TextUtils.TruncateAt.END).toString()
        val to = x + ink.measureText(t) + context.dp(6); val r = width - h; val b = height - h
        g.drawLines(floatArrayOf(from, y, h, y, h, y, h, b, h, b, r, b, r, b, r, y, r, y, to, y), edge)
        g.drawText(t, x, ink.textSize * .95f, ink)
    }
}
