package com.mobilerpgpack.phone.launcher

import androidx.compose.foundation.horizontalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mobilerpgpack.phone.main.KoinModulesProvider
import com.mobilerpgpack.phone.utils.sharesprefs.SharedPrefsDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.core.qualifier.named
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.io.File

private val accent = Color(0xFFE04432)
private val panel = Color(0xFF171A1F)
private val row = Color(0xFF22262D)
private val secondary = Color(0xFF9DA3AA)

@Composable
private fun Window(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(panel)
                .border(1.dp, Color(0xFF49302D), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = accent, fontWeight = FontWeight.Black, fontSize = 17.sp,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("CLOSE", color = secondary) }
            }
            content()
        }
    }
}

@Composable
private fun AccentButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
internal fun ModsDialog(mods: List<String>, onChange: (List<String>) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentMods = androidx.compose.runtime.rememberUpdatedState(mods)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val (paths, skipped) = withContext(Dispatchers.IO) { ModStore.resolve(context, uris) }
            // added after the mods already there; one picked again is not listed twice
            onChange((currentMods.value + paths).distinct())
            if (skipped > 0) {
                Toast.makeText(context, "$skipped file(s) skipped: not a mod or unreadable", Toast.LENGTH_LONG).show()
            }
        }
    }

    var presets by remember { mutableStateOf(emptyMap<String, List<String>>()) }
    var presetName by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        presets = withContext(Dispatchers.IO) { ModPresets.load() }
    }
    fun storePresets(changed: Map<String, List<String>>) {
        presets = changed.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        ModPresets.save(presets)
    }

    var showGenerator by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        onChange(currentMods.value.toMutableList().apply { add(to.index, removeAt(from.index)) })
    }

    Window("MODS (${mods.size})", onClose) {
        if (presets.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                presets.forEach { (name, order) ->
                    OutlinedButton(
                        onClick = {
                            onChange(order)
                            presetName = name
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("$name (${order.size})", color = Color.White, fontSize = 12.sp) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            androidx.compose.material3.OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Preset name", fontSize = 11.sp) },
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp)
            )
            val name = presetName.trim()
            TextButton(
                enabled = name.isNotEmpty() && mods.isNotEmpty(),
                onClick = { storePresets(presets + (name to mods)) }
            ) { Text("SAVE", color = accent, fontSize = 11.sp) }
            TextButton(
                enabled = presets.containsKey(name),
                onClick = { storePresets(presets - name) }
            ) { Text("DELETE", color = secondary, fontSize = 11.sp) }
        }
        if (mods.isEmpty()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No mods yet.", color = secondary)
            }
        } else {
            Text("Drag the grip to reorder. Lower in the list wins.", color = secondary, fontSize = 11.sp)
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                itemsIndexed(mods, key = { _, path -> path }) { index, path ->
                    ReorderableItem(reorderState, key = path) { dragging ->
                        val file = remember(path) { File(path) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (dragging) Color(0xFF76271F) else row)
                                .padding(start = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${index + 1}", color = accent, fontWeight = FontWeight.Bold)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(file.name, color = Color.White, fontSize = 13.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                if (!file.exists()) Text("File not found", color = accent, fontSize = 10.sp)
                            }
                            TextButton(onClick = { onChange(currentMods.value - path) }) {
                                Text("REMOVE", color = accent, fontSize = 11.sp)
                            }
                            Text(
                                "⠿",
                                modifier = Modifier.draggableHandle().padding(horizontal = 12.dp, vertical = 8.dp),
                                color = Color(0xFFD5DCE4),
                                fontSize = 25.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        OutlinedButton(
            onClick = { showGenerator = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) { Text("PBR GENERATOR", color = accent, fontWeight = FontWeight.Bold) }
        if (showGenerator) {
            PbrDialog(mods, onMade = { onChange((currentMods.value - it) + it) }) { showGenerator = false }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (mods.isNotEmpty()) {
                OutlinedButton(onClick = { onChange(emptyList()) }, shape = RoundedCornerShape(10.dp)) {
                    Text("REMOVE ALL", color = accent)
                }
            }
            AccentButton("+ ADD MODS", Modifier.weight(1f)) { picker.launch(arrayOf("*/*")) }
        }
    }
}

@Composable
private fun PbrDialog(mods: List<String>, onMade: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var relief by remember { mutableStateOf(1f) }
    var displacement by remember { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var output by remember { mutableStateOf<File?>(null) }

    fun export(uri: android.net.Uri?, gldefsOnly: Boolean) {
        val file = output ?: return
        if (uri == null) return
        scope.launch {
            status = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)!!.use { PbrGenerator.export(file, gldefsOnly, it) }
                }
                "Exported."
            }.getOrElse { "Export failed: ${it.message}" }
        }
    }
    val pk3Exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { export(it, false) }
    val textExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { export(it, true) }

    fun start(sources: () -> List<String>) {
        if (working) return
        working = true
        status = "Reading..."
        scope.launch {
            status = runCatching {
                val result = withContext(Dispatchers.IO) {
                    PbrGenerator.generate(
                        sources().map { File(it) }.filter { it.isFile },
                        mods.map { File(it) }.filter { it.isFile },
                        PbrGenerator.Options(relief, displacement)
                    ) { done, total, name -> status = "${done + 1} / $total   $name" }
                }
                result.file?.let { onMade(it.absolutePath); output = it }
                buildString {
                    if (result.file == null) append("Nothing to make. Images must be PNG or JPG inside a zip or pk3.")
                    else append("Done: ${result.made} textures. ${result.file.name} is now in the mod list.")
                    if (result.reused > 0) append("\n${result.reused} maps taken from the pack itself.")
                    if (result.skipped > 0) append("\n${result.skipped} already had materials.")
                    if (result.failed > 0) append("\n${result.failed} could not be read.")
                }
            }.getOrElse { "Failed: ${it.message}" }
            working = false
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) start { ModStore.resolve(context, uris).first }
    }

    Window("PBR GENERATOR", { if (!working) onClose() }) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Buat normal, metallic, roughness, AO, displacement dan brightmap dari gambar tekstur, siap dengan gldefs.txt.",
                color = secondary, fontSize = 12.sp)
            Text("Relief: ${(relief * 100).toInt()}%", color = Color.White, fontSize = 13.sp)
            androidx.compose.material3.Slider(value = relief, onValueChange = { relief = it }, valueRange = 0.25f..2.5f)
            Text("Dalam mana bonggol dan celah.", color = secondary, fontSize = 11.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Displacement", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                androidx.compose.material3.Switch(checked = displacement, onCheckedChange = { displacement = it })
            }
            Text("Nampak ada kedalaman, tapi lagi berat.", color = secondary, fontSize = 11.sp)
            Text(status, color = Color.White, fontSize = 12.sp)
        }
        AccentButton("PICK ZIP / PK3", Modifier.fillMaxWidth()) { if (!working) picker.launch(arrayOf("*/*")) }
        AccentButton("SCAN LOADED MODS", Modifier.fillMaxWidth()) {
            start { mods.filterNot { PbrGenerator.isGenerated(it) } }
        }
        output?.let { file ->
            if (!working) {
                AccentButton("EXPORT PK3", Modifier.fillMaxWidth()) { pk3Exporter.launch(file.name) }
                AccentButton("EXPORT GLDEFS.TXT", Modifier.fillMaxWidth()) { textExporter.launch("gldefs.txt") }
            }
        }
    }
}

@Composable
internal fun CrashDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val report = remember {
        runCatching { LauncherFiles.crashReport.readText() }
            .getOrDefault("No crash has been recorded.")
    }
    Window("WHAT WENT WRONG", onClose) {
        SelectionContainer(Modifier.weight(1f).fillMaxWidth()) {
            Text(
                report,
                modifier = Modifier.verticalScroll(rememberScrollState()),
                color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("COPY", Modifier.weight(1f)) {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("crash", report.take(100_000)))
            }
            AccentButton("SHARE", Modifier.weight(1f)) {
                val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, report.take(100_000))
                context.startActivity(Intent.createChooser(intent, "Share crash report"))
            }
        }
    }
}

@Composable
internal fun BackupDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao: SharedPrefsDao = koinInject()
    val userFolder: File = koinInject(named(KoinModulesProvider.ROOT_USER_DIRECTORY_KEY))
    var status by remember { mutableStateOf("") }

    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) scope.launch {
            status = runCatching {
                withContext(Dispatchers.IO) { SettingsBackup.export(context, dao, userFolder, uri) }
                "Settings exported."
            }.getOrElse { "Export failed: ${it.message}" }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { SettingsBackup.import(context, dao, userFolder, uri) }
            }.onSuccess { SettingsBackup.restart(context) }
                .onFailure { status = "Import failed: ${it.message}" }
        }
    }

    Window("BACKUP SETTINGS", onClose) {
        Text("Saves app settings, button layout, mod list and uzdoom.ini. Import restarts the app.",
            color = secondary, fontSize = 12.sp)
        AccentButton("EXPORT", Modifier.fillMaxWidth()) { exporter.launch("uzdoom-settings.zip") }
        AccentButton("IMPORT", Modifier.fillMaxWidth()) { importer.launch(arrayOf("*/*")) }
        Text(status, color = Color.White, fontSize = 12.sp)
    }
}
