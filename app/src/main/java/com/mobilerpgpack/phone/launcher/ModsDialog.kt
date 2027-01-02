package com.mobilerpgpack.phone.launcher

import android.content.Context
import android.os.Environment
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.io.File

private val modAccent = Color(0xFFE04432)
private val modRow = Color(0xFF22262D)
private val modSecondary = Color(0xFF9DA3AA)
private val loadedBorder = Color(0xFF35B5E5)
private val loadedBackground = Color(0xFF1D4652)

private val modExtensions =
    setOf("wad", "iwad", "pk3", "pk7", "pkz", "pke", "zip", "ipk3", "ipk7", "deh", "bex")

/** The folder shown last, so the browser opens there again. */
private var lastFolder: File? = null

/** The mod list; ADD MODS turns the same window into a file browser. */
@Composable
internal fun ModsDialog(mods: List<String>, onChange: (List<String>) -> Unit, onClose: () -> Unit) {
    var browsing by remember { mutableStateOf(false) }
    Window(
        title = if (browsing) "ADD MODS (${mods.size} loaded)" else "MODS (${mods.size})",
        onClose = { if (browsing) browsing = false else onClose() },
        modifier = Modifier.fillMaxWidth(0.88f).fillMaxHeight(0.94f)
    ) {
        if (browsing) {
            ModBrowser(mods, onChange) { browsing = false }
        } else {
            ModList(mods, onChange) { browsing = true }
        }
    }
}

@Composable
private fun ColumnScope.ModList(mods: List<String>, onChange: (List<String>) -> Unit, onAdd: () -> Unit) {
    val currentMods = rememberUpdatedState(mods)
    var showGenerator by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        onChange(currentMods.value.toMutableList().apply { add(to.index, removeAt(from.index)) })
    }

    Row(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (mods.isEmpty()) {
                Text("No mods yet.", color = modSecondary, fontSize = 13.sp)
            } else {
                Text("Drag the grip to reorder. Lower in the list wins.", color = modSecondary, fontSize = 10.sp)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(mods, key = { _, path -> path }) { index, path ->
                    ReorderableItem(reorderState, key = path) { dragging ->
                        val file = remember(path) { File(path) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (dragging) Color(0xFF76271F) else modRow)
                                .padding(start = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${index + 1}", color = modAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(
                                    file.name, color = Color.White, fontSize = 12.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                if (!file.exists()) Text("File not found", color = modAccent, fontSize = 9.sp)
                            }
                            Text(
                                "✕",
                                modifier = Modifier
                                    .clickable { onChange(currentMods.value - path) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                color = modAccent,
                                fontSize = 16.sp
                            )
                            Text(
                                "⠿",
                                modifier = Modifier.draggableHandle().padding(horizontal = 12.dp, vertical = 4.dp),
                                color = Color(0xFFD5DCE4),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier.width(150.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AccentButton("+ ADD MODS", Modifier.fillMaxWidth(), onAdd)
            if (mods.isNotEmpty()) {
                SideButton("REMOVE ALL") { onChange(emptyList()) }
            }
            SideButton("PBR GENERATOR") { showGenerator = true }
            Presets(mods, onChange)
        }
    }
    if (showGenerator) {
        PbrDialog(mods, onMade = { onChange((currentMods.value - it) + it) }) { showGenerator = false }
    }
}

@Composable
private fun SideButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(text, color = modAccent, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Presets(mods: List<String>, onChange: (List<String>) -> Unit) {
    var presets by remember { mutableStateOf(emptyMap<String, List<String>>()) }
    var presetName by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        presets = withContext(Dispatchers.IO) { ModPresets.load() }
    }
    fun store(changed: Map<String, List<String>>) {
        presets = changed.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        ModPresets.save(presets)
    }

    OutlinedTextField(
        value = presetName,
        onValueChange = { presetName = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text("Preset name", fontSize = 11.sp) },
        textStyle = TextStyle(color = Color.White, fontSize = 13.sp)
    )
    val name = presetName.trim()
    Row {
        TextButton(
            enabled = name.isNotEmpty() && mods.isNotEmpty(),
            onClick = { store(presets + (name to mods)) }
        ) { Text("SAVE", color = modAccent, fontSize = 11.sp) }
        TextButton(
            enabled = presets.containsKey(name),
            onClick = { store(presets - name) }
        ) { Text("DELETE", color = modSecondary, fontSize = 11.sp) }
    }
    presets.forEach { (preset, order) ->
        SideButton("$preset (${order.size})") {
            onChange(order)
            presetName = preset
        }
    }
}

/** Internal storage and every SD card or USB drive that is mounted. */
private fun storageRoots(context: Context): List<File> {
    val removable = context.getExternalFilesDirs(null).filterNotNull()
        .map { File(it.absolutePath.substringBefore("/Android/data")) }
    return (listOf(Environment.getExternalStorageDirectory()) + removable).distinctBy { it.absolutePath }
}

private class Entry(val file: File, val folder: Boolean, val size: Long)

/** Folders first, then the files the engine can load. */
private fun listFolder(folder: File): List<Entry> =
    folder.listFiles().orEmpty()
        .filter { !it.name.startsWith(".") }
        .map { Entry(it, it.isDirectory, it.length()) }
        .filter { it.folder || it.file.extension.lowercase() in modExtensions }
        .sortedWith(compareBy<Entry> { !it.folder }.thenBy { it.file.name.lowercase() })

@Composable
private fun ColumnScope.ModBrowser(mods: List<String>, onChange: (List<String>) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val roots = remember { storageRoots(context) }
    var folder by remember {
        val start = lastFolder ?: mods.lastOrNull()?.let { File(it).parentFile }
        mutableStateOf(start?.takeIf { it.isDirectory } ?: roots.first())
    }
    val entries by produceState(emptyList<Entry>(), folder) {
        value = withContext(Dispatchers.IO) { listFolder(folder) }
    }
    fun open(target: File) {
        folder = target
        lastFolder = target
    }
    // nothing above a storage root can be read
    val parent = if (roots.any { it.absolutePath == folder.absolutePath }) null else folder.parentFile

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        roots.forEachIndexed { index, root ->
            OutlinedButton(
                onClick = { open(root) },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    if (index == 0) "INTERNAL" else if (roots.size == 2) "SD CARD" else "SD ${root.name}",
                    color = Color.White, fontSize = 11.sp
                )
            }
        }
        Text(
            folder.absolutePath,
            modifier = Modifier.weight(1f),
            color = modSecondary, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        AccentButton("OK", onClick = onDone)
    }

    // a new list for each folder, so it starts at the top
    key(folder.absolutePath) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (parent != null) {
                item { BrowserRow("⬆  ..", "", false) { open(parent) } }
            }
            items(entries, key = { it.file.absolutePath }) { entry ->
                val path = entry.file.absolutePath
                if (entry.folder) {
                    BrowserRow("📁  ${entry.file.name}", "", false) { open(entry.file) }
                } else {
                    val loaded = path in mods
                    BrowserRow(entry.file.name, Formatter.formatShortFileSize(context, entry.size), loaded) {
                        onChange(if (loaded) mods - path else mods + path)
                    }
                }
            }
            if (entries.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text("No folders or mods here", color = modSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

/** Blue frame = the mod is loaded. */
@Composable
private fun BrowserRow(name: String, detail: String, loaded: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(5.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (loaded) loadedBackground else modRow)
            .border(2.dp, if (loaded) loadedBorder else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name,
            modifier = Modifier.weight(1f),
            color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(detail, modifier = Modifier.padding(start = 8.dp), color = modSecondary, fontSize = 10.sp)
    }
}
