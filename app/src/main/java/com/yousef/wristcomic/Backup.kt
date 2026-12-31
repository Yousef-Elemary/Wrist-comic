package com.yousef.wristcomic

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import org.json.JSONArray
import org.json.JSONObject

/** Saves the journal, planner and sleep stages to one JSON file, and restores them. */
object Backup {
    private val FILES = listOf("log", "planner", "wristcomic_stages")

    fun export(c: Context): String {
        val root = JSONObject()
        for (name in FILES) {
            val file = JSONObject()
            for ((key, v) in c.getSharedPreferences(name, Context.MODE_PRIVATE).all) {
                if (key == "debug" || v == null) continue   // raw screen text stays on the phone
                val type = when (v) {
                    is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is Set<*> -> "set"; else -> "s"
                }
                file.put(key, JSONObject().put("t", type).put("v", if (v is Set<*>) JSONArray(v.toList()) else v))
            }
            root.put(name, file)
        }
        return root.toString()
    }

    /** Reads the whole file before changing anything, so a bad file cannot wipe data. */
    fun restore(c: Context, text: String) {
        val root = JSONObject(text)
        val parsed = FILES.associateWith { name ->
            val file = root.getJSONObject(name)
            file.keys().asSequence().map { key ->
                val item = file.getJSONObject(key)
                val value: Any = when (item.getString("t")) {
                    "b" -> item.getBoolean("v")
                    "i" -> item.getInt("v")
                    "l" -> item.getLong("v")
                    "f" -> item.getDouble("v").toFloat()
                    "set" -> item.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                    else -> item.getString("v")
                }
                key to value
            }.toList()
        }
        for ((name, items) in parsed) {
            val edit = c.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            for ((key, v) in items) when (v) {
                is Boolean -> edit.putBoolean(key, v)
                is Int -> edit.putInt(key, v)
                is Long -> edit.putLong(key, v)
                is Float -> edit.putFloat(key, v)
                is Set<*> -> edit.putStringSet(key, v.map { it.toString() }.toSet())
                else -> edit.putString(key, v.toString())
            }
            edit.apply()
        }
    }
}

@Composable
fun BackupButtons(onRestored: () -> Unit) {
    val ctx = LocalContext.current
    fun say(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Backup.export(ctx).toByteArray()) }
        }.fold({ say("Backup saved") }, { say("Backup failed") })
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            Backup.restore(ctx, ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() })
        }.fold({ onRestored(); say("Restored") }, { say("That file is not a Wrist Comic backup") })
    }

    ComicButton("EXPORT BACKUP") { save.launch("wristcomic-backup.json") }
    ComicButton("RESTORE BACKUP", C.Blue) { open.launch(arrayOf("*/*")) }
}
