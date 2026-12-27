
package com.mobilerpgpack.phone.engine.engineinfo.utils.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mobilerpgpack.phone.R
import com.mobilerpgpack.phone.engine.engineinfo.utils.ModsModel
import com.mobilerpgpack.phone.ui.getButtonsColors
import com.mobilerpgpack.phone.ui.getOnBackgroundColor
import com.mobilerpgpack.phone.ui.getOnPrimaryColor
import com.mobilerpgpack.phone.ui.items.SwitchItem
import com.mobilerpgpack.phone.ui.items.prefsitems.DrawHorizontalDivider
import com.mobilerpgpack.phone.ui.items.prefsitems.PreferenceItem
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPath
import com.mobilerpgpack.phone.ui.items.prefsitems.RequestPathMode
import com.mobilerpgpack.phone.utils.getComposableNullableValue
import org.koin.androidx.compose.koinViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.io.File

private const val MAX_MODS_COUNT = 256

private fun normalizedModPath(path: String): String {
    return runCatching {
        File(path).canonicalPath
    }.getOrElse {
        File(path).absolutePath
    }
}

@Composable
fun DrawModsSupport(mods: ModsModel) {
    val buttonsColors = getButtonsColors()
    val onPrimaryColor = getOnPrimaryColor()

    mods.apply {
        DrawHorizontalDivider()

        val enableModsSupport =
            this.enableModsSupport.liveData.getComposableNullableValue()

        SwitchItem(
            stringResource(R.string.enable_separate_mods_support),
            this@apply.enableModsSupport.liveData
        ) {
            this@apply.enableModsSupport.value = it
            save()
        }

        DrawHorizontalDivider()

        if (enableModsSupport == true) {
            DrawExportAndImportModsUI(mods)
            DrawHorizontalDivider()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(modifier = Modifier.weight(0.8f)) {
                    RequestPath(
                        stringResource(R.string.path_to_mods_folder),
                        pathToModsFolder.liveData
                    ) {
                        pathToModsFolder.value = it
                        save()
                    }
                }

                val savedFolder =
                    pathToModsFolder.liveData.getComposableNullableValue()

                if (!savedFolder.isNullOrEmpty()) {
                    Button(
                        modifier = Modifier.padding(end = 4.dp),
                        onClick = {
                            pathToModsFolder.value = ""
                            save()
                        },
                        colors = buttonsColors
                    ) {
                        Text(
                            text = stringResource(R.string.clear),
                            textAlign = TextAlign.Center,
                            color = onPrimaryColor
                        )
                    }
                }
            }

            DrawHorizontalDivider()

            SwitchItem(
                stringResource(R.string.enable_mods_autoupdate),
                enableModsAutoUpdateInFolder.liveData
            ) {
                enableModsAutoUpdateInFolder.value = it
                save()
            }

            DrawHorizontalDivider()

            val modsCount =
                this.modsCountAsLiveData.getComposableNullableValue() ?: 0

            Row(
                modifier = Modifier.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("MOD LOAD ORDER")
                    Text("$modsCount / $MAX_MODS_COUNT slots")
                }

                Button(
                    enabled = modsCount < MAX_MODS_COUNT,
                    onClick = {
                        this@apply.modsCount =
                            (modsCount + 1).coerceAtMost(MAX_MODS_COUNT)
                        save()
                    },
                    colors = buttonsColors
                ) {
                    Text("+ ADD MOD", color = onPrimaryColor)
                }
            }

            DrawHorizontalDivider()

            if (modsCount > 0) {
                DrawModsLazyColumn(mods)
                DrawHorizontalDivider()
            }
        }
    }
}

@Composable
private fun DrawModsLazyColumn(mods: ModsModel) {
    val lazyListState = rememberLazyListState()
    val buttonsColors = getButtonsColors()
    val onPrimaryColor = getOnPrimaryColor()
    val onBackgroundColor = getOnBackgroundColor()

    val reorderableLazyListState =
        rememberReorderableLazyListState(lazyListState) { from, to ->
            mods.apply {
                this.mods.apply {
                    add(to.index, removeAt(from.index))
                }
                updateComposeModsList()
                save()
            }
        }

    mods.apply {
        val modsCollection =
            modsComposeCollection.observeAsState(emptyList()).value

        LazyColumn(
            modifier = Modifier
                .heightIn(max = 300.dp)
                .padding(top = 2.dp, bottom = 2.dp),
            state = lazyListState,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            itemsIndexed(
                modsCollection,
                key = { _, mod -> mod.key }
            ) { index, mod ->

                ReorderableItem(
                    reorderableLazyListState,
                    key = mod.key
                ) {
                    val currentMod = remember(mod) {
                        mutableStateOf(mod)
                    }.value

                    var duplicateWarning by remember(mod.key) {
                        mutableStateOf(false)
                    }

                    val pathToMod =
                        currentMod.pathToMod.liveData
                            .getComposableNullableValue("") ?: ""

                    val modFile = remember(pathToMod) {
                        if (pathToMod.isBlank()) null
                        else File(pathToMod)
                    }

                    Column {
                        DrawHorizontalDivider()

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(0.88f)) {
                                RequestPath(
                                    "Mod ${index + 1}",
                                    currentMod.pathToMod.liveData,
                                    requestMode = RequestPathMode.File,
                                    requiredFileExtensions = allowedModsExtensions
                                ) { selectedPath ->

                                    val nonNullSelectedPath =
                                        selectedPath?.takeIf { it.isNotBlank() }
                                            ?: return@RequestPath

                                    val selectedNormalized =
                                        normalizedModPath(nonNullSelectedPath)

                                    val duplicate = mods.mods.any { existing ->
                                        existing !== currentMod &&
                                            existing.pathToMod.value.isNotBlank() &&
                                            normalizedModPath(
                                                existing.pathToMod.value
                                            ) == selectedNormalized
                                    }

                                    if (duplicate) {
                                        duplicateWarning = true
                                    } else {
                                        duplicateWarning = false
                                        currentMod.pathToMod.value =
                                            nonNullSelectedPath
                                        save()
                                    }
                                }
                            }

                            Column {
                                if (pathToMod.isNotBlank()) {
                                    Button(
                                        onClick = {
                                            currentMod.pathToMod.value = ""
                                            save()
                                        },
                                        colors = buttonsColors
                                    ) {
                                        Text(
                                            text = stringResource(R.string.clear),
                                            textAlign = TextAlign.Center,
                                            color = onPrimaryColor
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        this@apply.mods -= currentMod
                                        --modsCount
                                        updateComposeModsList()
                                        save()
                                    },
                                    colors = buttonsColors
                                ) {
                                    Text(
                                        text = stringResource(R.string.delete),
                                        textAlign = TextAlign.Center,
                                        color = onPrimaryColor
                                    )
                                }
                            }

                            Icon(
                                modifier = Modifier
                                    .draggableHandle()
                                    .weight(0.12f),
                                imageVector = Icons.Default.DragHandle,
                                contentDescription = "Drag to change load order",
                                tint = onBackgroundColor
                            )
                        }

                        if (duplicateWarning) {
                            Text("DUPLICATE: This mod is already in the list.")
                        }

                        if (pathToMod.isBlank()) {
                            Text("EMPTY SLOT")
                        } else if (modFile?.isFile == true) {
                            val sizeMB =
                                modFile.length() / (1024.0 * 1024.0)

                            Text(
                                "READY  |  ${modFile.name}  |  %.2f MB".format(sizeMB)
                            )
                        } else {
                            Text(
                                "MISSING FILE  |  ${modFile?.name ?: pathToMod}"
                            )
                        }

                        DrawHorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawExportAndImportModsUI(modsModel: ModsModel) {
    val modsExporterViewModel: ModsExporterViewModel =
        koinViewModel()

    modsModel.apply {
        val allowedModsTypesExtensions = retain {
            listOf("json")
        }

        val modsCount =
            this.modsCountAsLiveData.getComposableNullableValue() ?: 0

        val createFileLauncher =
            rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument(
                    "application/json"
                )
            ) { uri: Uri? ->
                if (uri != null) {
                    modsExporterViewModel.exportMods(
                        uri = uri,
                        text = this.toString()
                    )
                }
            }

        RequestPath(
            stringResource(R.string.import_mods),
            previousSavedPath = "",
            requestMode = RequestPathMode.File,
            requiredFileExtensions = allowedModsTypesExtensions
        ) { pathToFile ->
            modsExporterViewModel.importMods(this, pathToFile)
        }

        if (modsCount > 0) {
            DrawHorizontalDivider()

            PreferenceItem(stringResource(R.string.export_mods)) {
                createFileLauncher.launch(this.jsonFileName)
            }
        }
    }
}
