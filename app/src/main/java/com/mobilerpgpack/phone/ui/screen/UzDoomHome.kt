
package com.mobilerpgpack.phone.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.mobilerpgpack.phone.engine.EngineTypes
import com.mobilerpgpack.phone.engine.engineinfo.IEngineInfo
import com.mobilerpgpack.phone.engine.engineinfo.uzdoom.UZDoomPreferenceStorage
import com.mobilerpgpack.phone.engine.engineinfo.utils.UZDoomModsModel
import com.mobilerpgpack.phone.launcher.BackupDialog
import com.mobilerpgpack.phone.launcher.CrashDialog
import com.mobilerpgpack.phone.launcher.CrashReporter
import com.mobilerpgpack.phone.launcher.LastSession
import com.mobilerpgpack.phone.launcher.ModStore
import com.mobilerpgpack.phone.launcher.ModsDialog
import com.mobilerpgpack.phone.main.KoinModulesProvider
import com.mobilerpgpack.phone.ui.items.prefsitems.DrawCommandLinePreferences
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPath
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPathMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.core.qualifier.named
import java.io.File

private val accent = Color(0xFFE45A43)
private val backgroundColor = Color(0xFF0A0D12)
private val panelBackground = Color(0xFF151B24)
private val panelBorder = Color(0xFF27313D)
private val secondaryText = Color(0xFF929EAC)
private val selectedBackground = Color(0xFF263A43)
private val panelShape = RoundedCornerShape(18.dp)

private fun isIWad(file: File): Boolean {
    val name = file.name.lowercase()
    if (name.endsWith(".ipk3") || name.endsWith(".iwad")) return true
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
    val prefs: UZDoomPreferenceStorage = koinInject(named(EngineTypes.UZDoom.name))
    val engineInfo: IEngineInfo = koinInject(named(EngineTypes.UZDoom.name))
    val modsModel: UZDoomModsModel = koinInject(named(EngineTypes.UZDoom.toString()))
    val context = LocalContext.current

    var mods by remember { mutableStateOf(emptyList<String>()) }
    var showMods by remember { mutableStateOf(false) }
    var showBackup by remember { mutableStateOf(false) }
    var showCrash by remember { mutableStateOf(false) }
    var newCrash by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val (saved, crashed) = withContext(Dispatchers.IO) {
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
    val userFolder: File = koinInject(named(KoinModulesProvider.ROOT_USER_DIRECTORY_KEY))
    val scope = rememberCoroutineScope()
    var lastSession by remember { mutableStateOf<LastSession.Record?>(null) }
    var continuing by remember { mutableStateOf<LastSession.Record?>(null) }
    var launching by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        lastSession = withContext(Dispatchers.IO) { LastSession.load()?.takeIf { File(it.game).exists() } }
    }

    fun launch(game: String, order: List<String>, fromSave: Boolean) {
        if (launching) return
        launching = true
        scope.launch {
            withContext(Dispatchers.IO) { LastSession.start(game, order, userFolder, fromSave) }
            lastSession = withContext(Dispatchers.IO) { LastSession.load() }
            onLaunch()
            launching = false
        }
    }

    // the engine reads the selected game from the preferences: start only once it has changed there
    LaunchedEffect(continuing, current) {
        val record = continuing ?: return@LaunchedEffect
        if (record.game == current) {
            continuing = null
            launch(record.game, record.mods, true)
        }
    }
    val selectedName = current.substringAfterLast('/').ifBlank { "No game selected" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(innerPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Text("D", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("UZDOOM", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                Text("MOBILE GAME LAUNCHER", color = secondaryText, fontSize = 9.sp, letterSpacing = 1.4.sp)
            }
            HeaderButton(if (newCrash) "⚠ LOG" else "LOG", highlighted = newCrash) {
                newCrash = false
                showCrash = true
            }
            HeaderButton("BACKUP") { showBackup = true }
            HeaderButton("⚙", onClick = onSettings)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(panelShape)
                .background(panelBackground)
                .border(1.dp, panelBorder, panelShape)
                .padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("NOW PLAYING", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (current.isNotBlank()) Color(0xFF244638) else Color(0xFF343943))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(if (current.isNotBlank()) "READY" else "SETUP REQUIRED", color = Color(0xFFD8E9DF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                selectedName,
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (current.isNotBlank()) current else "Add an IWAD or IPK3 file to start your library.",
                color = secondaryText,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    RequestPath(
                        "＋  ADD GAME",
                        prefs.pathToUZDoomIWadFile,
                        prefs.pathToUZDoomIWadFilePrefsKey,
                        RequestPathMode.File,
                        requiredFileExtensions = engineInfo.requiredResourceExtensions
                    )
                }
                Button(
                    onClick = { launch(current, mods, false) },
                    enabled = current.isNotBlank(),
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFF343943),
                        disabledContentColor = secondaryText
                    )
                ) {
                    Text("▶  PLAY", fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                }
            }
        }

        lastSession?.let { record ->
            OutlinedButton(
                onClick = {
                    mods = record.mods
                    ModStore.save(record.mods)
                    prefs.setStringValue(prefs.pathToUZDoomIWadFilePrefsKey, record.game)
                    continuing = record
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "↻  CONTINUE  •  " + record.game.substringAfterLast('/') + "  •  " + record.mods.size + " mods",
                    color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("GAME LIBRARY", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(games.size.toString() + " games detected", color = secondaryText, fontSize = 10.sp)
            }
            OutlinedButton(
                onClick = { showMods = true },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Text("MODS  " + mods.size, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) selectedBackground else Color.Transparent)
                        .clickable {
                            prefs.setStringValue(prefs.pathToUZDoomIWadFilePrefsKey, game.absolutePath)
                        }
                        .padding(horizontal = 15.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) accent else Color(0xFF3A4654))
                    )
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            game.name,
                            color = if (isSelected) Color.White else Color(0xFFD5DCE4),
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            game.extension.uppercase().removePrefix(".") + "  •  " + (game.parentFile?.name ?: "Game folder"),
                            color = secondaryText,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSelected) {
                        Text("SELECTED", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    } else {
                        Text("›", color = secondaryText, fontSize = 22.sp)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF202833)))
            }
            if (games.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No games in this folder", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Use ADD GAME to locate a WAD, IWAD or IPK3 file.", color = secondaryText, fontSize = 10.sp)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                DrawCommandLinePreferences(
                    prefs.uZDoomCommandLineArgsString,
                    prefs.uZDoomCommandLineArgsPrefsKey.name
                )
            }
            Text("UZDOOM", color = Color(0xFF566170), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
        shape = RoundedCornerShape(9.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (highlighted) Color(0xFF63352F) else Color.Transparent
        )
    ) {
        Text(text, color = if (highlighted) Color.White else secondaryText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}
