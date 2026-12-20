package zen.kana.app.data.crash

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import zen.kana.app.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pencatat crash lokal (r8).
 *
 * Menulis log ke filesDir/crash-logs/ saat terjadi uncaught exception, dan
 * mendeteksi sesi sebelumnya yang berakhir tanpa penanda berhenti normal
 * (mis. proses dibunuh sistem/OEM saat RAM tertekan oleh game) pada
 * pembukaan berikutnya. Log hanya berisi info perangkat/versi dan stack
 * trace — tanpa token, API key, URL pribadi, atau judul lagu.
 *
 * Pengguna bisa membagikan log terakhir dari Pengaturan → TENTANG → Log Crash.
 */
object CrashLogger {

    private const val DIR_NAME = "crash-logs"
    private const val MARKER_NAME = "last-session.txt"
    private const val MAX_LOG_FILES = 5
    private const val MAX_LOG_BYTES = 64 * 1024

    private const val STATUS_RUNNING = "running"
    private const val STATUS_CLEAN = "clean"
    private const val STATUS_CRASHED = "crashed"

    @Volatile
    private var installed = false

    fun logDir(context: Context): File = File(context.filesDir, DIR_NAME)

    /** File log crash/abnormal terbaru, atau null bila belum ada. */
    fun latestLogFile(context: Context): File? = runCatching {
        logDir(context).listFiles { f -> f.isFile && f.name.startsWith("crash-") }
            ?.maxByOrNull { it.lastModified() }
    }.getOrNull()

    fun clearLogs(context: Context) {
        runCatching {
            logDir(context).listFiles { f -> f.isFile && f.name.startsWith("crash-") }
                ?.forEach { runCatching { it.delete() } }
        }
    }

    /**
     * Pasang handler + periksa sesi sebelumnya. Dipanggil sekali dari
     * KanaApp.onCreate, sedini mungkin.
     */
    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        runCatching { checkPreviousSession(appContext) }
        runCatching { writeMarker(appContext, STATUS_RUNNING) }

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeCrashLog(appContext, thread, throwable) }
            runCatching { writeMarker(appContext, STATUS_CRASHED) }
            // Jangan menelan crash: rantai ke handler bawaan sistem.
            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    /** Tandai sesi berakhir normal (Activity finishing / service berhenti). */
    fun markCleanShutdown(context: Context) {
        runCatching { writeMarker(context.applicationContext, STATUS_CLEAN) }
    }

    private fun markerFile(context: Context): File = File(logDir(context), MARKER_NAME)

    private fun writeMarker(context: Context, status: String) {
        val dir = logDir(context)
        if (!dir.exists()) dir.mkdirs()
        markerFile(context).writeText(
            "status=$status\n" +
                "time=${System.currentTimeMillis()}\n" +
                "version=${BuildConfig.VERSION_NAME}\n"
        )
    }

    private fun checkPreviousSession(context: Context) {
        val marker = markerFile(context)
        if (!marker.exists()) return
        val lines = runCatching { marker.readLines() }.getOrDefault(emptyList())
        val status = lines.firstOrNull { it.startsWith("status=") }
            ?.substringAfter("status=")?.trim()
        val startedAt = lines.firstOrNull { it.startsWith("time=") }
            ?.substringAfter("time=")?.trim()?.toLongOrNull()
        if (status != STATUS_RUNNING) return

        // Sesi sebelumnya tidak sempat menandai berhenti normal dan tidak
        // tercatat crash: kemungkinan besar proses dibunuh sistem/OEM
        // (RAM tertekan, battery killer) atau force-stop oleh pengguna.
        val sb = StringBuilder()
        sb.appendLine("Kana Music — sesi sebelumnya berakhir tidak normal")
        sb.appendLine("Terdeteksi pada: ${formatTime(System.currentTimeMillis())}")
        if (startedAt != null) {
            sb.appendLine("Sesi sebelumnya dimulai: ${formatTime(startedAt)}")
        }
        appendDeviceInfo(sb)
        sb.appendLine()
        sb.appendLine(
            "Tidak ada exception yang tercatat, jadi ini bukan crash kode. " +
                "Kemungkinan proses dibunuh sistem/OEM (mis. RAM tertekan saat " +
                "bermain game, optimasi baterai agresif) atau aplikasi di-force-stop."
        )
        appendExitReason(context, sb)
        writeLogFile(context, sb.toString())
    }

    /** Alasan proses sebelumnya berakhir menurut sistem (Android 11+). */
    private fun appendExitReason(context: Context, sb: StringBuilder) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return
            val exits = am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
            val last = exits.firstOrNull() ?: return
            val reasonName = when (last.reason) {
                ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY (dibunuh karena RAM rendah)"
                ApplicationExitInfo.REASON_CRASH -> "CRASH"
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
                ApplicationExitInfo.REASON_ANR -> "ANR"
                ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED (force-stop pengguna)"
                ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
                ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
                ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
                ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
                ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
                ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
                ApplicationExitInfo.REASON_OTHER -> "OTHER"
                else -> "kode ${last.reason}"
            }
            sb.appendLine()
            sb.appendLine("Alasan keluar proses menurut sistem: $reasonName")
            sb.appendLine("Waktu keluar: ${formatTime(last.timestamp)}")
            last.description?.takeIf { it.isNotBlank() }?.let {
                sb.appendLine("Keterangan sistem: $it")
            }
            if (last.pss > 0) sb.appendLine("PSS saat keluar: ${last.pss / 1024} MB")
            if (last.rss > 0) sb.appendLine("RSS saat keluar: ${last.rss / 1024} MB")
        }
    }

    private fun writeCrashLog(context: Context, thread: Thread, throwable: Throwable) {
        val sb = StringBuilder()
        sb.appendLine("Kana Music — laporan crash")
        sb.appendLine("Waktu: ${formatTime(System.currentTimeMillis())}")
        appendDeviceInfo(sb)
        sb.appendLine("Thread: ${thread.name}")
        sb.appendLine()
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        sb.append(sw.toString())
        writeLogFile(context, sb.toString())
    }

    private fun appendDeviceInfo(sb: StringBuilder) {
        sb.appendLine("Versi aplikasi: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        sb.appendLine("Perangkat: ${Build.MANUFACTURER} ${Build.MODEL}")
        sb.appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    }

    private fun writeLogFile(context: Context, content: String) {
        val dir = logDir(context)
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        var file = File(dir, "crash-$stamp.txt")
        var suffix = 1
        while (file.exists()) {
            file = File(dir, "crash-$stamp-${suffix++}.txt")
        }
        val trimmed = if (content.length > MAX_LOG_BYTES) {
            content.take(MAX_LOG_BYTES) + "\n... (log dipotong)\n"
        } else {
            content
        }
        file.writeText(trimmed)
        pruneOldLogs(dir)
    }

    private fun pruneOldLogs(dir: File) {
        runCatching {
            val logs = dir.listFiles { f -> f.isFile && f.name.startsWith("crash-") }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            logs.drop(MAX_LOG_FILES).forEach { runCatching { it.delete() } }
        }
    }

    private fun formatTime(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(millis))
}
