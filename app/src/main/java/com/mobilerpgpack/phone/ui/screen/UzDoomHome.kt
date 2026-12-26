
package com.mobilerpgpack.phone.ui.screen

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.mobilerpgpack.phone.engine.engineinfo.utils.ui.DrawModsSupport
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
            .background(backgroundColor)
            .padding(innerPadding)
    ) {
        val landscapeLayout = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (landscapeLayout) 14.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // HEADER
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(panelShape)
                    .background(panelBackground)
                    .border(1.dp, panelBorder, panelShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        "UZDOOM",
                        color = accent,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        "ANDROID GAME LAUNCHER",
                        color = secondaryText,
                        fontSize = 9.sp,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onSettings,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "SETTINGS",
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (landscapeLayout) {
                // LANDSCAPE: IWAD + MODS SIDE BY SIDE
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // GAME / IWAD PANEL
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .clip(panelShape)
                            .background(panelBackground)
                            .border(1.dp, panelBorder, panelShape)
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "GAME / IWAD",
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )

                        Text(
                            "Select your game data",
                            color = secondaryText,
                            fontSize = 11.sp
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
                            "AVAILABLE GAMES  (${games.size})",
                            color = secondaryText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(backgroundColor)
                                .border(
                                    1.dp,
                                    Color(0xFF30343A),
                                    RoundedCornerShape(8.dp)
                                )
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
                                            if (isSelected) {
                                                selectedBackground
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .clickable {
                                            prefs.setStringValue(
                                                prefs.pathToUZDoomIWadFilePrefsKey,
                                                game.absolutePath
                                            )
                                        }
                                        .padding(
                                            horizontal = 10.dp,
                                            vertical = 12.dp
                                        ),
                                    color = if (isSelected) {
                                        Color.White
                                    } else {
                                        secondaryText
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (games.isEmpty()) {
                                item {
                                    Text(
                                        "No IWAD files found.\nAdd a game to begin.",
                                        modifier = Modifier.padding(12.dp),
                                        color = secondaryText,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    // MOD LOAD ORDER PANEL
                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .clip(panelShape)
                            .background(panelBackground)
                            .border(1.dp, panelBorder, panelShape)
                            .verticalScroll(rememberScrollState())
                            .padding(11.dp)
                    ) {
                        Text(
                            "MOD LOAD ORDER",
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )

                        Text(
                            "Top = loaded earlier",
                            color = secondaryText,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        DrawModsSupport(modsModel)
                    }
                }
            } else {
                // PORTRAIT LAYOUT
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(panelShape)
                        .background(panelBackground)
                        .border(1.dp, panelBorder, panelShape)
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        "AVAILABLE GAMES  (${games.size})",
                        color = secondaryText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(backgroundColor)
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
                                        if (isSelected) {
                                            selectedBackground
                                        } else {
                                            Color.Transparent
                                        }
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
                                    secondaryText
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (games.isEmpty()) {
                            item {
                                Text(
                                    "No IWAD files found.",
                                    modifier = Modifier.padding(12.dp),
                                    color = secondaryText,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // COMMAND LINE SETTINGS
            DrawCommandLinePreferences(
                prefs.uZDoomCommandLineArgsString,
                prefs.uZDoomCommandLineArgsPrefsKey.name
            )

            // BOTTOM ACTIONS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onMods,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "MODS",
                        color = accent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onLaunch,
                    modifier = Modifier
                        .weight(2f)
                        .height(54.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        "▶  PLAY",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}
