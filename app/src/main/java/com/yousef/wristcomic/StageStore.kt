package com.yousef.wristcomic

import android.content.Context
import android.content.Intent
import android.provider.Settings
import java.time.LocalDate

/** Tiny on-device store for the sleep-stage totals copied from the oraimo app. */
object StageStore {
    private const val FILE = "wristcomic_stages"
    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun savedPkg(c: Context): String? = sp(c).getString("pkg", null)
    fun setPkg(c: Context, pkg: String?) { sp(c).edit().putString("pkg", pkg).apply() }

    /** The reader only ever looks at the oraimo app. Anything else is ignored immediately. */
    fun isTarget(c: Context, pkg: String): Boolean {
        if (pkg == c.packageName) return false
        val saved = savedPkg(c)
        return if (saved != null) pkg == saved else pkg.contains("oraimo", ignoreCase = true)
    }

    fun detect(c: Context): Pair<String, String>? {
        val pm = c.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in pm.queryIntentActivities(intent, 0)) {
            val pkg = ri.activityInfo.packageName
            val label = ri.loadLabel(pm).toString()
            if (pkg.contains("oraimo", true) || label.contains("oraimo", true)) return pkg to label
        }
        return null
    }

    fun save(c: Context, date: LocalDate, s: Stages, lines: List<String>) {
        sp(c).edit()
            .putString("st_$date", "${s.deep},${s.light},${s.rem},${s.awake}")
            .putString("last_date", date.toString())
            .putString("debug", lines.joinToString("\n"))
            .apply()
    }

    fun saveDebug(c: Context, lines: List<String>) {
        sp(c).edit().putString("debug", lines.joinToString("\n")).apply()
    }

    fun debug(c: Context): String = sp(c).getString("debug", "") ?: ""

    private fun parse(v: String): Stages? {
        val p = v.split(",")
        if (p.size != 4) return null
        val n = p.map { it.toIntOrNull() ?: return null }
        return Stages(n[0], n[1], n[2], n[3])
    }

    fun loadAll(c: Context): Map<LocalDate, Stages> {
        val out = HashMap<LocalDate, Stages>()
        for ((k, v) in sp(c).all) {
            if (!k.startsWith("st_") || v !is String) continue
            val d = runCatching { LocalDate.parse(k.removePrefix("st_")) }.getOrNull() ?: continue
            parse(v)?.let { out[d] = it }
        }
        return out
    }

    fun lastCapture(c: Context): Pair<LocalDate, Stages>? {
        val d = sp(c).getString("last_date", null) ?: return null
        val ld = runCatching { LocalDate.parse(d) }.getOrNull() ?: return null
        val s = sp(c).getString("st_$d", null)?.let { parse(it) } ?: return null
        return ld to s
    }

    fun serviceEnabled(c: Context): Boolean {
        val v = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return v.contains(c.packageName + "/") && v.contains("SleepStageService")
    }
}
