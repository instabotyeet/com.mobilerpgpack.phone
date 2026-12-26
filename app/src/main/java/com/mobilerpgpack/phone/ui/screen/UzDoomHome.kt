
package com.mobilerpgpack.phone.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.mobilerpgpack.phone.launcher.BackupDialog
import com.mobilerpgpack.phone.launcher.CrashDialog
import com.mobilerpgpack.phone.launcher.CrashReporter
import com.mobilerpgpack.phone.launcher.ModStore
import com.mobilerpgpack.phone.launcher.ModsDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobilerpgpack.phone.engine.EngineTypes
import com.mobilerpgpack.phone.engine.engineinfo.IEngineInfo
import com.mobilerpgpack.phone.engine.engineinfo.uzdoom.UZDoomPreferenceStorage
import com.mobilerpgpack.phone.engine.engineinfo.utils.UZDoomModsModel
import com.mobilerpgpack.phone.ui.items.prefsitems.DrawCommandLinePreferences
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPath
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPathMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.core.qualifier.named
import java.io.File

private val accent = Color(0xFFE04432)
private val backgroundColor = Color(0xFF0B0D10)
private val panelBackground = Color(0xFF171A1F)
private val panelBorder = Color(0xFF49302D)
private val secondaryText = Color(0xFF9DA3AA)
private val selectedBackground = Color(0xFF76271F)

private val panelShape = RoundedCornerShape(12.dp)

private fun isIWad(file: File): Boolean {
    val name = file.name.lowercase()

    if (name.endsWith(".ipk3") || name.endsWith(".iwad")) {
        return true
    }

    if (!name.endsWith(".wad")) return false

    return runCatching {
        file.inputStream().use { input ->
            val magic = ByteArray(4)
            input.read(magic) == 4 && String(magic) == "IWAD"
        }
    }.getOrDefault(false)
}

@Composable
internal fun UzDoomHome(
    innerPadding: PaddingValues,
    onSettings: () -> Unit,
    onLaunch: () -> Unit
) {
    val prefs: UZDoomPreferenceStorage =
        koinInject(named(EngineTypes.UZDoom.name))

    val engineInfo: IEngineInfo =
        koinInject(named(EngineTypes.UZDoom.name))

    val modsModel: UZDoomModsModel =
        koinInject(named(EngineTypes.UZDoom.toString()))

    val context = LocalContext.current
    var mods by remember { mutableStateOf(emptyList<String>()) }
    var showMods by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    var showCrash by remember { mutableStateOf(false) }
    var newCrash by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val (saved, crashed) = withContext(Dispatchers.IO) {
            // the list of the old mods screen is taken over once
            if (!ModStore.exists) {
                ModStore.save(modsModel.mods.mapNotNull { it.pathToMod.value }.filter { it.isNotEmpty() })
            }
            ModStore.load() to CrashReporter.collect(context)
        }
        mods = saved
        newCrash = crashed
    }

    val selected by prefs.pathToUZDoomIWadFile.observeAsState()
    val current = selected.orEmpty()

    val games by produceState(emptyList<File>(), current) {
        value = withContext(Dispatchers.IO) {
            File(current).parentFile
                ?.listFiles()
                ?.filter { it.isFile && isIWad(it) }
                ?.sortedBy { it.name.lowercase() }
                .orEmpty()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(innerPadding)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "UZDOOM",
                color = accent,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f)
            )
            HeaderButton(if (newCrash) "⚠ IT CRASHED" else "LOG", highlighted = newCrash) {
                newCrash = false
                showCrash = true
            }
            HeaderButton("BACKUP") { showBackup = true }
            HeaderButton("SETTINGS", onClick = onSettings)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "GAMES (${games.size})",
                color = secondaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                RequestPath(
                    "Add game (IWAD)",
                    prefs.pathToUZDoomIWadFile,
                    prefs.pathToUZDoomIWadFilePrefsKey,
                    RequestPathMode.File,
                    requiredFileExtensions = engineInfo.requiredResourceExtensions
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(panelShape)
                .background(panelBackground)
                .border(1.dp, panelBorder, panelShape)
        ) {
            items(games, key = { it.absolutePath }) { game ->
                val isSelected = game.absolutePath == current
                Text(
                    game.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) selectedBackground else Color.Transparent)
                        .clickable {
                            prefs.setStringValue(prefs.pathToUZDoomIWadFilePrefsKey, game.absolutePath)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    color = if (isSelected) Color.White else secondaryText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (games.isEmpty()) {
                item {
                    Text(
                        "No IWAD files found. Use Add game.",
                        modifier = Modifier.padding(14.dp),
                        color = secondaryText,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                DrawCommandLinePreferences(
                    prefs.uZDoomCommandLineArgsString,
                    prefs.uZDoomCommandLineArgsPrefsKey.name
                )
            }
            OutlinedButton(
                onClick = { showMods = true },
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("MODS (${mods.size})", color = accent, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onLaunch,
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
            ) {
                Text("▶  PLAY", fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
        }
    }

    if (showMods) {
        ModsDialog(
            mods,
            onChange = {
                mods = it
                ModStore.save(it)
            },
            onClose = { showMods = false }
        )
    }
    if (showCrash) CrashDialog { showCrash = false }
    if (showBackup) BackupDialog { showBackup = false }
}

@Composable
private fun HeaderButton(text: String, highlighted: Boolean = false, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (highlighted) selectedBackground else Color.Transparent
        )
    ) {
        Text(text, color = if (highlighted) Color.White else accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
