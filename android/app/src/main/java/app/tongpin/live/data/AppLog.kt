package app.tongpin.live.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small on-device diagnostic log for troubleshooting (location, services). */
object AppLog {
    private const val MAX_BYTES = 512 * 1024
    private var file: File? = null
    private val format = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

    fun init(context: Context) {
        if (file == null) file = File(context.filesDir, "tongpin.log")
    }

    @Synchronized
    fun log(tag: String, message: String) {
        val target = file ?: return
        if (!Prefs.logEnabled) return
        runCatching {
            if (target.exists() && target.length() > MAX_BYTES) {
                val lines = target.readLines()
                target.writeText(lines.takeLast(lines.size / 2).joinToString("\n") + "\n")
            }
            target.appendText("${format.format(Date())} [$tag] $message\n")
        }
    }

    fun file(): File? = file

    fun sizeBytes(): Long = file?.takeIf { it.exists() }?.length() ?: 0L

    @Synchronized
    fun clear() {
        runCatching { file?.writeText("") }
    }
}
