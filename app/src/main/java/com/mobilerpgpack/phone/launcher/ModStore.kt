package com.mobilerpgpack.phone.launcher

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import org.json.JSONArray
import java.io.File

/** Public folder of the launcher: survives reinstalls and is visible in any file manager. */
internal object LauncherFiles {
    val directory: File
        get() = File(Environment.getExternalStorageDirectory(), "UZDoomLauncher").apply { mkdirs() }

    val engineLog: File get() = File(File(directory, "logs").apply { mkdirs() }, "last_engine.log")
    val crashReport: File get() = File(File(directory, "logs").apply { mkdirs() }, "last_crash.txt")
}

/** The mod load order. The later a mod is in the list, the higher its priority. */
internal object ModStore {
    private val extensions = setOf("wad", "iwad", "pk3", "pk7", "pkz", "pke", "zip", "ipk3", "ipk7", "deh", "bex")

    private val listFile: File get() = File(LauncherFiles.directory, "mods.json")

    val exists: Boolean get() = listFile.exists()

    fun load(): List<String> = runCatching {
        val array = JSONArray(listFile.readText())
        List(array.length()) { array.getString(it) }
    }.getOrDefault(emptyList())

    fun save(mods: List<String>) {
        runCatching {
            val temp = File(listFile.parentFile, "mods.json.tmp")
            temp.writeText(JSONArray(mods).toString(2))
            if (!temp.renameTo(listFile)) {
                listFile.writeText(temp.readText())
                temp.delete()
            }
        }
    }

    /**
     * Turns the documents picked in the system file picker into file paths the engine can open.
     * A document without a path (cloud drive and the like) is copied into the launcher's mods folder.
     * Returns the paths and the count of documents that were not mods or could not be read.
     */
    fun resolve(context: Context, uris: List<Uri>): Pair<List<String>, Int> {
        var skipped = 0
        val paths = uris.mapNotNull { uri ->
            val path = runCatching {
                val name = displayName(context, uri)
                if (name.substringAfterLast('.', "").lowercase() !in extensions) {
                    null
                } else {
                    directPath(uri)?.takeIf { File(it).canRead() } ?: copy(context, uri, name)
                }
            }.getOrNull()
            if (path == null) skipped++
            path
        }
        return paths to skipped
    }

    private fun displayName(context: Context, uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: uri.lastPathSegment.orEmpty()

    private fun directPath(uri: Uri): String? {
        val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
        if (id.startsWith("raw:")) return id.removePrefix("raw:")
        if (uri.authority != "com.android.externalstorage.documents") return null
        val volume = id.substringBefore(':')
        val relative = id.substringAfter(':', "")
        val root = if (volume == "primary") {
            Environment.getExternalStorageDirectory().absolutePath
        } else {
            "/storage/$volume"
        }
        return "$root/$relative"
    }

    private fun copy(context: Context, uri: Uri, name: String): String? {
        val folder = File(LauncherFiles.directory, "mods").apply { mkdirs() }
        val temp = File.createTempFile("import", ".tmp", folder)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { input.copyTo(it) }
            } ?: return null
            var target = File(folder, name)
            var number = 2
            // a different file of the same name is kept, not overwritten
            while (target.exists() && target.length() != temp.length()) {
                target = File(folder, "${name.substringBeforeLast('.')}_${number++}.${name.substringAfterLast('.')}")
            }
            if (target.exists()) target.delete()
            return if (temp.renameTo(target)) target.absolutePath else null
        } finally {
            temp.delete()
        }
    }
}
