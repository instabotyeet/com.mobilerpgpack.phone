
package com.mobilerpgpack.phone.ui.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.mobilerpgpack.phone.engine.engineinfo.utils.UZDoomModsModel
import com.mobilerpgpack.phone.engine.engineinfo.utils.ui.DrawModsSupport
import com.mobilerpgpack.phone.ui.items.prefsitems.DrawCommandLinePreferences
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPath
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPathMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.core.qualifier.named
import java.io.File

private val accent = Color(0xFFB3261E)
private val panelBackground = Color(0xFF171717)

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
    onMods: () -> Unit,
    onLaunch: () -> Unit
) {
    val prefs: UZDoomPreferenceStorage =
        koinInject(named(EngineTypes.UZDoom.name))

    val engineInfo: IEngineInfo =
        koinInject(named(EngineTypes.UZDoom.name))

    val modsModel: UZDoomModsModel =
        koinInject(named(EngineTypes.UZDoom.toString()))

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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
    ) {
        val landscapeLayout = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "UZDOOM",
                    modifier = Modifier.weight(1f),
                    color = accent,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )

                OutlinedButton(onClick = onSettings) {
                    Text("SETTINGS", color = accent)
                }
            }

            if (landscapeLayout) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // IWAD PANEL
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .background(panelBackground)
                            .border(1.dp, accent)
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            "GAME / IWAD",
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )

                        RequestPath(
                            "Add game (IWAD)",
                            prefs.pathToUZDoomIWadFile,
                            prefs.pathToUZDoomIWadFilePrefsKey,
                            RequestPathMode.File,
                            requiredFileExtensions =
                                engineInfo.requiredResourceExtensions
                        )

                        Text(
                            "AVAILABLE GAMES",
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .border(1.dp, Color.DarkGray)
                        ) {
                            items(
                                games,
                                key = { it.absolutePath }
                            ) { game ->
                                val isSelected =
                                    game.absolutePath == current

                                Text(
                                    game.name,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isSelected) accent
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            prefs.setStringValue(
                                                prefs.pathToUZDoomIWadFilePrefsKey,
                                                game.absolutePath
                                            )
                                        }
                                        .padding(12.dp),
                                    color = if (isSelected) {
                                        Color.White
                                    } else {
                                        Color.LightGray
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // MOD PANEL
                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .background(panelBackground)
                            .border(1.dp, accent)
                            .verticalScroll(rememberScrollState())
                            .padding(9.dp)
                    ) {
                        Text(
                            "MOD LOAD ORDER",
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )

                        Text(
                            "Top = loaded earlier",
                            color = Color.LightGray,
                            fontSize = 11.sp
                        )

                        DrawModsSupport(modsModel)
                    }
                }
            } else {
                // PORTRAIT FALLBACK
                RequestPath(
                    "Add game (IWAD)",
                    prefs.pathToUZDoomIWadFile,
                    prefs.pathToUZDoomIWadFilePrefsKey,
                    RequestPathMode.File,
                    requiredFileExtensions =
                        engineInfo.requiredResourceExtensions
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .border(1.dp, accent)
                ) {
                    items(
                        games,
                        key = { it.absolutePath }
                    ) { game ->
                        val isSelected =
                            game.absolutePath == current

                        Text(
                            game.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) accent
                                    else Color.Transparent
                                )
                                .clickable {
                                    prefs.setStringValue(
                                        prefs.pathToUZDoomIWadFilePrefsKey,
                                        game.absolutePath
                                    )
                                }
                                .padding(14.dp),
                            color = if (isSelected) {
                                Color.White
                            } else {
                                Color.Gray
                            },
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            DrawCommandLinePreferences(
                prefs.uZDoomCommandLineArgsString,
                prefs.uZDoomCommandLineArgsPrefsKey.name
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onMods,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text("MODS", color = accent, fontSize = 16.sp)
                }

                Button(
                    onClick = onLaunch,
                    modifier = Modifier
                        .weight(2f)
                        .height(52.dp)
                ) {
                    Text(
                        "PLAY",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
