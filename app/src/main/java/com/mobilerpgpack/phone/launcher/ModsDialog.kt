package com.mobilerpgpack.phone.launcher

import android.content.Context
import android.os.Environment
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val modAccent = Color(0xFFE04432)
private val modRow = Color(0xFF22262D)
private val modSecondary = Color(0xFF9DA3AA)
private val loadedBorder = Color(0xFF35B5E5)
private val loadedBackground = Color(0xFF1D4652)

private val modExtensions =
    setOf("wad", "iwad", "pk3", "pk7", "pkz", "pke", "zip", "ipk3", "ipk7", "deh", "bex")

/** The folder shown last, so the browser opens there again. */
private var lastFolder: File? = null

/** The mod list. ADD MODS turns the same window into a file browser. */
@Composable
internal fun ModsDialog(mods: List<String>, onChange: (List<String>) -> Unit, onClose: () -> Unit) {
    var browsing by remember { mutableStateOf(false) }
    Window(
        title = if (browsing) "ADD MODS (${mods.size} loaded)" else "MODS (${mods.size})",
        onClose = { if (browsing) browsing = false else onClose() },
        modifier = Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.92f)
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

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (mods.isEmpty()) "No mods loaded" else "${mods.size} loaded, lowest wins",
            modifier = Modifier.weight(1f),
            color = modSecondary, fontSize = 11.sp
        )
        OutlinedButton(
            onClick = onAdd,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text("+  ADD MODS", color = modAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (mods.isEmpty()) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("Tap ADD MODS to pick a .pk3 or .wad", color = modSecondary, fontSize = 12.sp)
        }
    } else {
        ReorderList(mods, onChange)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = { showGenerator = true },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) { Text("PBR", color = modAccent, fontSize = 11.sp) }
        Box(Modifier.weight(1f))
        if (mods.isNotEmpty()) {
            TextButton(onClick = { onChange(emptyList()) }) {
                Text("REMOVE ALL", color = modAccent, fontSize = 11.sp)
            }
        }
    }

    if (showGenerator) {
        PbrDialog(mods, onMade = { onChange((currentMods.value - it) + it) }) { showGenerator = false }
    }
}

/** The mod rows. Sliding the handle of a row up or down changes the load order. */
@Composable
private fun ColumnScope.ReorderList(mods: List<String>, onChange: (List<String>) -> Unit) {
    val currentMods = rememberUpdatedState(mods)
    val currentOnChange = rememberUpdatedState(onChange)
    val scroll = rememberScrollState()
    var dragged by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var viewport by remember { mutableIntStateOf(0) }
    val gap = with(LocalDensity.current) { 4.dp.toPx() }

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .onSizeChanged { viewport = it.height }
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        mods.forEachIndexed { index, path ->
            key(path) {
                var height by remember { mutableIntStateOf(0) }
                val handle = Modifier.pointerInput(path) {
                    detectDragGestures(
                        onDragStart = { dragged = path; offset = 0f },
                        onDragEnd = { dragged = null; offset = 0f },
                        onDragCancel = { dragged = null; offset = 0f }
                    ) { change, amount ->
                        change.consume()
                        offset += amount.y
                        val list = currentMods.value.toMutableList()
                        val from = list.indexOf(path)
                        val step = height + gap
                        if (from < 0 || height == 0) return@detectDragGestures
                        var to = from
                        while (offset > step / 2 && to < list.lastIndex) { to++; offset -= step }
                        while (offset < -step / 2 && to > 0) { to--; offset += step }
                        if (to != from) {
                            list.add(to, list.removeAt(from))
                            currentOnChange.value(list)
                        }
                        // a long list follows the finger past its top and bottom
                        val top = to * step + offset - scroll.value
                        if (top < 0f) offset += scroll.dispatchRawDelta(-step / 4)
                        else if (top + height > viewport) offset += scroll.dispatchRawDelta(step / 4)
                    }
                }
                Box(
                    Modifier
                        .onSizeChanged { height = it.height }
                        .zIndex(if (dragged == path) 1f else 0f)
                        .graphicsLayer { translationY = if (dragged == path) offset else 0f }
                ) {
                    ModRow(index, path, mods, onChange, dragged == path, handle)
                }
            }
        }
    }
}

@Composable
private fun ModRow(
    index: Int,
    path: String,
    mods: List<String>,
    onChange: (List<String>) -> Unit,
    lifted: Boolean,
    handle: Modifier
) {
    val file = remember(path) { File(path) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (lifted) loadedBackground else modRow),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "\u2261",
            modifier = handle.padding(horizontal = 14.dp, vertical = 8.dp),
            color = modSecondary, fontSize = 18.sp
        )
        Text("${index + 1}", color = modAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                file.name, color = Color.White, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (!file.exists()) Text("File not found", color = modAccent, fontSize = 9.sp)
        }
        Text(
            "\u2715",
            modifier = Modifier
                .clickable { onChange(mods - path) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            color = modAccent,
            fontSize = 16.sp
        )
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
        OutlinedButton(
            onClick = onDone,
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) { Text("OK", color = modAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }

    // a new list for each folder, so it starts at the top
    key(folder.absolutePath) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (parent != null) {
                item { BrowserRow("\u2b06  ..", "", false) { open(parent) } }
            }
            items(entries, key = { it.file.absolutePath }) { entry ->
                val path = entry.file.absolutePath
                if (entry.folder) {
                    BrowserRow("\ud83d\udcc1  ${entry.file.name}", "", false) { open(entry.file) }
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
