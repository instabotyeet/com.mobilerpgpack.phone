package com.mobilerpgpack.phone.launcher

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Process
import java.io.File
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Finds out after a game session whether it ended badly, and writes a readable report of why. */
internal object CrashReporter {
    private const val CLEAN = "clean"
    private const val RUNNING = "running"
    private val errorLine = Regex(
        "FATAL|fatal error|script error|execution could not continue|\\berrors? (while|found)|" +
            "unable to|could not|cannot |unknown (actor|class|identifier)|Fatal signal|VM execution aborted",
        RegexOption.IGNORE_CASE
    )

    private fun session(context: Context) = File(context.filesDir, "game_session")

    fun onGameStart(context: Context) {
        runCatching {
            LauncherFiles.engineLog.delete()
            session(context).writeText("$RUNNING\n${System.currentTimeMillis()}\n${Process.myPid()}")
        }
    }

    fun onGameExit(context: Context) {
        runCatching {
            val file = session(context)
            if (file.exists()) file.writeText(file.readText().replaceFirst(RUNNING, CLEAN))
        }
    }

    /** Called by the launcher. Returns true when the last session produced a new report. */
    fun collect(context: Context): Boolean = runCatching { check(context) }.getOrDefault(false)

    private fun check(context: Context): Boolean {
        val file = session(context)
        if (!file.exists()) return false
        val lines = file.readLines()
        file.delete()
        val startedAt = lines.getOrNull(1)?.toLongOrNull() ?: 0L
        val engineLog = tail(LauncherFiles.engineLog, 64 * 1024)
        val fatal = engineLog.lineSequence().any { it.startsWith("FATAL:") }
        val exit = exitInfo(context, startedAt)
        val userClosed = exit != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            (exit.reason == ApplicationExitInfo.REASON_USER_REQUESTED ||
                (exit.reason == ApplicationExitInfo.REASON_EXIT_SELF && exit.status == 0))
        val crashed = fatal || (lines.firstOrNull() == RUNNING && !userClosed)
        if (!crashed) return false

        // only the game's process: the launcher's own start would push the crash out of the log
        val pid = lines.getOrNull(2)?.toIntOrNull()
        val logcat = runCatching {
            val command = mutableListOf("logcat", "-d", "-v", "time", "-t", "400")
            if (pid != null) command += "--pid=$pid"
            ProcessBuilder(command)
                .redirectErrorStream(true).start().inputStream.bufferedReader().use { it.readText() }
        }.getOrDefault("")
        val errors = (engineLog.lineSequence() + logcat.lineSequence())
            .filter { errorLine.containsMatchIn(it) }.distinct().toList().takeLast(30)

        LauncherFiles.crashReport.writeText(buildString {
            appendLine("Game session of " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(startedAt)))
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
            appendLine("Ended: ${describe(exit)}")
            appendLine("\nMods (load order):")
            ModStore.load().forEach { appendLine("  " + File(it).name) }
            appendLine("\n=== LIKELY CAUSE ===")
            appendLine(errors.joinToString("\n").ifEmpty { "No error message was written. See the logs below." })
            appendLine("\n=== CRASH BACKTRACE ===")
            appendLine(exit?.let { backtrace(it) } ?: "Not available on this Android version.")
            appendLine("\n=== ENGINE LOG (end) ===")
            appendLine(engineLog.lines().takeLast(80).joinToString("\n"))
            appendLine("\n=== SYSTEM LOG (end) ===")
            appendLine(logcat.lines().takeLast(80).joinToString("\n"))
        })
        return true
    }

    private fun exitInfo(context: Context, startedAt: Long): ApplicationExitInfo? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(null, 0, 5)
            .firstOrNull { it.timestamp >= startedAt }
    }

    private fun backtrace(exit: ApplicationExitInfo): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return runCatching {
            exit.traceInputStream?.use { Tombstone.backtrace(it.readBytes()) }
        }.getOrNull()
    }

    private fun describe(exit: ApplicationExitInfo?): String {
        if (exit == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "unexpectedly"
        val reason = when (exit.reason) {
            ApplicationExitInfo.REASON_CRASH -> "app crash (Java)"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "engine crash (native)"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "Android closed it: out of memory"
            ApplicationExitInfo.REASON_ANR -> "froze (not responding)"
            ApplicationExitInfo.REASON_SIGNALED -> "killed by signal"
            ApplicationExitInfo.REASON_EXIT_SELF -> "engine stopped itself"
            else -> "reason ${exit.reason}"
        }
        return "$reason, status ${exit.status} ${exit.description.orEmpty()}"
    }

    private fun tail(file: File, bytes: Int): String {
        if (!file.exists()) return ""
        return RandomAccessFile(file, "r").use {
            val start = (it.length() - bytes).coerceAtLeast(0)
            it.seek(start)
            val buffer = ByteArray((it.length() - start).toInt())
            it.readFully(buffer)
            String(buffer)
        }
    }
}
