package com.mobilerpgpack.phone.launcher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import java.io.File

private val accent = Color(0xFFE04432)
private val panel = Color(0xFF171A1F)
private val secondary = Color(0xFF9DA3AA)

@Composable
internal fun Window(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = modifier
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
internal fun AccentButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
    ) { Text(text, fontWeight = FontWeight.Bold) }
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
