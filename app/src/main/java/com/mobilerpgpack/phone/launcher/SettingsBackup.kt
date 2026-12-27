package com.mobilerpgpack.phone.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mobilerpgpack.phone.utils.sharesprefs.SharedPrefsDao
import com.mobilerpgpack.phone.utils.sharesprefs.SharedPrefsEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.system.exitProcess

/** App settings (controls included), mod list and uzdoom.ini in one zip file. */
internal object SettingsBackup {
    private const val SETTINGS = "settings.json"
    private const val MODS = "mods.json"
    private const val INI = "uzdoom.ini"
    private const val PRESETS = "mod_presets.json"

    private fun iniFile(userFolder: File) = File(userFolder, "uzdoom_dev/$INI")

    suspend fun export(context: Context, dao: SharedPrefsDao, userFolder: File, uri: Uri) {
        val settings = JSONArray()
        dao.getAllEntries().forEach {
            settings.put(
                JSONObject().put("key", it.key).put("s", it.stringValue).put("i", it.intValue)
                    .put("b", it.booleanValue).put("d", it.doubleValue).put("f", it.floatValue.toDouble())
                    .put("l", it.longValue)
            )
        }
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot write the file")
        ZipOutputStream(output).use { zip ->
            fun add(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            add(SETTINGS, settings.toString().toByteArray())
            add(MODS, JSONArray(ModStore.load()).toString().toByteArray())
            add(PRESETS, JSONObject(ModPresets.load().mapValues { JSONArray(it.value) }).toString().toByteArray())
            iniFile(userFolder).takeIf { it.exists() }?.let { add(INI, it.readBytes()) }
        }
    }

    suspend fun import(context: Context, dao: SharedPrefsDao, userFolder: File, uri: Uri) {
        val files = HashMap<String, ByteArray>()
        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot read the file")
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == SETTINGS || entry.name == MODS || entry.name == PRESETS || entry.name == INI) {
                    files[entry.name] = zip.readBytes()
                }
            }
        }
        val settings = JSONArray(String(files[SETTINGS] ?: error("Not a settings backup")))
        for (index in 0 until settings.length()) {
            val item = settings.getJSONObject(index)
            dao.upsert(
                SharedPrefsEntry(
                    item.getString("key"), item.getString("s"), item.getInt("i"), item.getBoolean("b"),
                    item.getDouble("d"), item.getDouble("f").toFloat(), item.getLong("l")
                )
            )
        }
        files[MODS]?.let { bytes ->
            val array = JSONArray(String(bytes))
            ModStore.save(List(array.length()) { array.getString(it) })
        }
        files[PRESETS]?.let { bytes ->
            val json = JSONObject(String(bytes))
            ModPresets.save(json.keys().asSequence().associateWith { name ->
                val array = json.getJSONArray(name)
                List(array.length()) { array.getString(it) }
            })
        }
        files[INI]?.let { bytes ->
            iniFile(userFolder).apply { parentFile?.mkdirs() }.writeBytes(bytes)
        }
    }

    /** The settings are cached in memory: a new process reads the imported ones. */
    fun restart(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        exitProcess(0)
    }
}
