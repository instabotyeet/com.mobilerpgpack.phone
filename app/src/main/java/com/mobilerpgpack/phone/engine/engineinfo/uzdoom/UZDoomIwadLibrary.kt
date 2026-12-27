
package com.mobilerpgpack.phone.engine.engineinfo.uzdoom

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.livedata.observeAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

private object UZDoomIwadFiles {
    fun readList(value: String): List<String> =
        value.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun saveList(paths: List<String>): String =
        paths.distinct().joinToString("\n")

    fun isIwad(file: File): Boolean {
        if (!file.isFile || file.length() < 4) return false
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(4)
                input.read(header) == 4 &&
                    String(header, Charsets.US_ASCII) == "IWAD"
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count <= 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun displayName(context: Context, uri: Uri): String {
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return cursor.getString(index) ?: "imported.wad"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "imported.wad"
    }

    fun import(context: Context, uri: Uri): File {
        val originalName = displayName(context, uri)
        require(originalName.substringAfterLast('.', "").equals("wad", true)) {
            "Only .wad files are supported: $originalName"
        }

        val folder = File(context.filesDir, "iwads")
        if (!folder.exists() && !folder.mkdirs()) {
            error("Cannot create IWAD folder")
        }

        val temp = File.createTempFile("iwad_import_", ".part", folder)
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Cannot open $originalName")

            input.use { source ->
                FileOutputStream(temp).use { destination ->
                    source.copyTo(destination, 64 * 1024)
                    destination.fd.sync()
                }
            }

            require(isIwad(temp)) {
                "Invalid IWAD header. PWAD files and damaged WADs are not accepted."
            }

            val hash = sha256(temp)
            val existing = folder.listFiles()?.firstOrNull {
                it.isFile && it.name.contains(hash.take(16))
            }
            if (existing != null) {
                temp.delete()
                return existing
            }

            val safeBase = originalName
                .substringBeforeLast('.', originalName)
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "IWAD" }

            val destination = File(folder, "${safeBase}_${hash.take(16)}.wad")
            if (destination.exists()) {
                temp.delete()
                return destination
            }

            if (!temp.renameTo(destination)) {
                temp.copyTo(destination, overwrite = true)
                temp.delete()
            }
            return destination
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }
}

@Composable
fun DrawUZDoomIwadLibrary(preferences: UZDoomPreferenceStorage) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val libraryText by preferences.uzDoomIWadLibrary.observeAsState("")
    val activePath by preferences.pathToUZDoomIWadFile.observeAsState("")
    val paths = remember(libraryText) {
        UZDoomIwadFiles.readList(libraryText)
            .filter { UZDoomIwadFiles.isIwad(File(it)) }
    }

    var status by remember { mutableStateOf("Import IWAD files (.wad)") }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    val results = mutableListOf<String>()
                    val errors = mutableListOf<String>()
                    uris.forEach { uri ->
                        try {
                            results += UZDoomIwadFiles.import(context, uri).absolutePath
                        } catch (e: Exception) {
                            errors += (e.message ?: "Import failed")
                        }
                    }
                    Pair(results, errors)
                }

                val updated = (UZDoomIwadFiles.readList(libraryText) + imported.first)
                    .distinct()
                preferences.setStringValue(
                    preferences.uzDoomIWadLibraryPrefsKey,
                    UZDoomIwadFiles.saveList(updated)
                )

                if (activePath.isBlank() && updated.isNotEmpty()) {
                    preferences.setStringValue(
                        preferences.pathToUZDoomIWadFilePrefsKey,
                        updated.first()
                    )
                }

                status = buildString {
                    append("Imported ${imported.first.size} IWAD(s).")
                    if (imported.second.isNotEmpty()) {
                        append(" Rejected: ")
                        append(imported.second.joinToString(" | "))
                    }
                }
            }
        }
    }

    // Migrate an existing valid single-IWAD setting into the library.
    LaunchedEffect(activePath, libraryText) {
        val oldFile = File(activePath)
        if (activePath.isNotBlank() &&
            UZDoomIwadFiles.isIwad(oldFile) &&
            activePath !in UZDoomIwadFiles.readList(libraryText)
        ) {
            preferences.setStringValue(
                preferences.uzDoomIWadLibraryPrefsKey,
                UZDoomIwadFiles.saveList(
                    UZDoomIwadFiles.readList(libraryText) + activePath
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("IWAD LIBRARY", fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))

        Button(onClick = { picker.launch(arrayOf("*/*")) }) {
            Text("IMPORT MULTIPLE IWADs")
        }

        Spacer(Modifier.height(6.dp))
        Text(status, fontSize = 12.sp)
        Text("${paths.size} valid IWAD(s)", fontSize = 12.sp)

        Spacer(Modifier.height(8.dp))

        if (paths.isEmpty()) {
            Text("No valid IWAD imported yet.")
        }

        paths.forEach { path ->
            val file = File(path)
            val selected = path == activePath

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    text = (if (selected) "▶ ACTIVE  " else "") + file.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            preferences.setStringValue(
                                preferences.pathToUZDoomIWadFilePrefsKey,
                                path
                            )
                            status = "Selected ${file.name}"
                        }
                        .padding(8.dp),
                    fontSize = 14.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            preferences.setStringValue(
                                preferences.pathToUZDoomIWadFilePrefsKey,
                                path
                            )
                            status = "Active IWAD: ${file.name}"
                        }
                    ) {
                        Text(if (selected) "ACTIVE" else "SELECT")
                    }

                    Button(
                        onClick = {
                            val updated = paths.filterNot { it == path }
                            preferences.setStringValue(
                                preferences.uzDoomIWadLibraryPrefsKey,
                                UZDoomIwadFiles.saveList(updated)
                            )

                            if (activePath == path) {
                                preferences.setStringValue(
                                    preferences.pathToUZDoomIWadFilePrefsKey,
                                    updated.firstOrNull() ?: ""
                                )
                            }
                            status = "Removed ${file.name} from library"
                        }
                    ) {
                        Text("REMOVE")
                    }
                }
            }
        }
    }
}
