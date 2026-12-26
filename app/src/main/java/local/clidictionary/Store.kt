package local.clidictionary

import android.content.Context
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** The word list, and the words that were looked at. Those stay on this phone. */
object Store {
    @Volatile private var search: Search? = null
    /** Takes a few milliseconds the first time, because the file is read in place. */
    @Synchronized fun search(c: Context): Search = search ?: Search(Dict(open(c.applicationContext))).also { search = it }
    private fun open(c: Context): ByteBuffer = try {
        c.assets.openFd("words.dict").use { f -> FileInputStream(f.fileDescriptor).use { it.channel.map(FileChannel.MapMode.READ_ONLY, f.startOffset, f.length) } }
    } catch (e: java.io.IOException) { ByteBuffer.wrap(c.assets.open("words.dict").use { it.readBytes() }) }

    /** [id] is JMdict's own number for the word, which stays the same when the word list is updated. */
    class Seen(val id: Int, val title: String, val reading: String, val means: String)
    private fun prefs(c: Context) = c.getSharedPreferences("recent", Context.MODE_PRIVATE)
    fun seen(c: Context) = (prefs(c).getString("words", "") ?: "").split('\n').mapNotNull { l -> l.split('\t').takeIf { it.size == 4 }?.let { Seen(it[0].toIntOrNull() ?: return@mapNotNull null, it[1], it[2], it[3]) } }
    private fun keep(c: Context, l: List<Seen>) = prefs(c).edit().putString("words", l.joinToString("\n") { "${it.id}\t${it.title}\t${it.reading}\t${it.means}" }).apply()
    fun add(c: Context, w: Word) = keep(c, (listOf(Seen(w.id, w.title, w.reading, w.short.take(120).replace('\t', ' '))) + seen(c).filter { it.id != w.id }).take(100))
    fun forget(c: Context) = prefs(c).edit().clear().apply()
}
