package com.mobilerpgpack.phone.launcher

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The running generation or export. It lives as long as the app process, not the dialog, so closing
 * the dialog or Android recreating the screen does not stop it or lose the result.
 */
private object PbrJob {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    var working by mutableStateOf(false)
        private set
    var status by mutableStateOf("")
        private set
    var output by mutableStateOf<File?>(null)
        private set
    /** A made pk3 that still has to be put in the mod list. */
    var toAdd by mutableStateOf<String?>(null)

    /** After the app was restarted, the last made pk3 can still be exported. */
    fun recover() {
        if (output?.isFile == true) return
        output = File(LauncherFiles.directory, "mods").listFiles()
            ?.filter { PbrGenerator.isGenerated(it.name) && it.length() > 0 }
            ?.maxByOrNull { it.lastModified() }
    }

    fun generate(options: PbrGenerator.Options, mods: List<String>, sources: () -> List<String>) {
        start("Reading...") {
            val result = PbrGenerator.generate(
                sources().map { File(it) }.filter { it.isFile },
                mods.map { File(it) }.filter { it.isFile },
                options
            ) { done, total, name -> status = "${done + 1} / $total   $name" }
            result.file?.let { toAdd = it.absolutePath; output = it }
            buildString {
                if (result.file == null) append("Nothing to make. Images must be PNG or JPG inside a zip or pk3.")
                else append("Done: ${result.made} textures. ${result.file.name} is now in the mod list.")
                if (result.reused > 0) append("\n${result.reused} maps taken from the pack itself.")
                if (result.skipped > 0) append("\n${result.skipped} already had materials.")
                if (result.failed > 0) append("\n${result.failed} could not be read.")
            }
        }
    }

    /** Writes straight to the Download folder: no file picker, so the app is never left. */
    fun export(gldefsOnly: Boolean) {
        val file = output ?: return
        start("Exporting...") {
            val folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            folder.mkdirs()
            val name = if (gldefsOnly) "${file.nameWithoutExtension}_gldefs.txt" else file.name
            val target = File(folder, name)
            val temp = File(folder, "$name.tmp")
            try {
                temp.outputStream().use { PbrGenerator.export(file, gldefsOnly, it) }
                target.delete()
                check(temp.renameTo(target)) { "Cannot write $name" }
            } finally {
                temp.delete()
            }
            "Saved: Download/$name (${(target.length() + 1023) / 1024} KB)"
        }
    }

    private fun start(first: String, work: () -> String) {
        if (working) return
        working = true
        status = first
        scope.launch {
            status = withContext(Dispatchers.IO) {
                runCatching(work).getOrElse { "Failed: ${it.message ?: it.javaClass.simpleName}" }
            }
            working = false
        }
    }
}

@Composable
internal fun PbrDialog(mods: List<String>, onMade: (String) -> Unit, onClose: () -> Unit) {
    val context: Context = LocalContext.current.applicationContext
    var relief by remember { mutableStateOf(1f) }
    var displacement by remember { mutableStateOf(true) }
    val secondary = Color(0xFFB0B0B0)

    LaunchedEffect(Unit) { PbrJob.recover() }
    LaunchedEffect(PbrJob.toAdd) {
        PbrJob.toAdd?.let { onMade(it); PbrJob.toAdd = null }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            PbrJob.generate(PbrGenerator.Options(relief, displacement), mods) { ModStore.resolve(context, uris).first }
        }
    }

    Window("PBR GENERATOR", onClose) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Buat normal, metallic, roughness, AO, displacement dan brightmap dari gambar tekstur, siap dengan gldefs.txt.",
                color = secondary, fontSize = 12.sp)
            Text("Relief: ${(relief * 100).toInt()}%", color = Color.White, fontSize = 13.sp)
            Slider(value = relief, onValueChange = { relief = it }, valueRange = 0.25f..2.5f)
            Text("Dalam mana bonggol dan celah.", color = secondary, fontSize = 11.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Displacement", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(checked = displacement, onCheckedChange = { displacement = it })
            }
            Text("Nampak ada kedalaman, tapi lagi berat.", color = secondary, fontSize = 11.sp)
            Text(PbrJob.status, color = Color.White, fontSize = 12.sp)
        }
        if (!PbrJob.working) {
            AccentButton("PICK ZIP / PK3", Modifier.fillMaxWidth()) { picker.launch(arrayOf("*/*")) }
            AccentButton("SCAN LOADED MODS", Modifier.fillMaxWidth()) {
                PbrJob.generate(PbrGenerator.Options(relief, displacement), mods) {
                    mods.filterNot { PbrGenerator.isGenerated(it) }
                }
            }
            PbrJob.output?.let { file ->
                Text(file.name, color = secondary, fontSize = 11.sp)
                AccentButton("EXPORT PK3 KE DOWNLOAD", Modifier.fillMaxWidth()) { PbrJob.export(false) }
                AccentButton("EXPORT GLDEFS.TXT KE DOWNLOAD", Modifier.fillMaxWidth()) { PbrJob.export(true) }
            }
        }
    }
}
