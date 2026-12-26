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
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobilerpgpack.phone.engine.EngineTypes
import com.mobilerpgpack.phone.engine.engineinfo.IEngineInfo
import com.mobilerpgpack.phone.engine.engineinfo.uzdoom.UZDoomPreferenceStorage
import com.mobilerpgpack.phone.ui.items.prefsitems.DrawCommandLinePreferences
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPath
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPathMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.core.qualifier.named
import java.io.File

private val accent = Color(0xFFB3261E)

// an IWAD by its header; .ipk3 and .iwad by name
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
    onMods: () -> Unit,
    onLaunch: () -> Unit
) {
    val prefs: UZDoomPreferenceStorage = koinInject(named(EngineTypes.UZDoom.name))
    val engineInfo: IEngineInfo = koinInject(named(EngineTypes.UZDoom.name))
    val selected by prefs.pathToUZDoomIWadFile.observeAsState()
    val current = selected.orEmpty()

    // the other games in the selected game's folder
    val games by produceState(emptyList<File>(), current) {
        value = withContext(Dispatchers.IO) {
            File(current).parentFile?.listFiles()
                ?.filter { it.isFile && isIWad(it) }
                ?.sortedBy { it.name.lowercase() }
                .orEmpty()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "UZDOOM", Modifier.weight(1f), color = accent, fontSize = 26.sp,
                fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace
            )
            OutlinedButton(onClick = onSettings) { Text("Settings", color = accent) }
        }

        RequestPath(
            "Add game (IWAD)",
            prefs.pathToUZDoomIWadFile,
            prefs.pathToUZDoomIWadFilePrefsKey,
            RequestPathMode.File,
            requiredFileExtensions = engineInfo.requiredResourceExtensions
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().border(1.dp, accent),
        ) {
            items(games, key = { it.absolutePath }) { game ->
                val isSelected = game.absolutePath == current
                Text(
                    game.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) accent else Color.Transparent)
                        .clickable {
                            prefs.setStringValue(prefs.pathToUZDoomIWadFilePrefsKey, game.absolutePath)
                        }
                        .padding(14.dp),
                    color = if (isSelected) Color.White else Color.Gray,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        DrawCommandLinePreferences(
            prefs.uZDoomCommandLineArgsString,
            prefs.uZDoomCommandLineArgsPrefsKey.name
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onMods, modifier = Modifier.weight(1f).height(56.dp)) {
                Text("Mods", color = accent, fontSize = 18.sp)
            }
            Button(onClick = onLaunch, modifier = Modifier.weight(2f).height(56.dp)) {
                Text("LAUNCH", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
