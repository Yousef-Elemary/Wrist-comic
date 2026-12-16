package com.yousef.wristcomic

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.time.LocalDate

/**
 * Reads on-screen text ONLY from the oraimo app, and only keeps sleep-stage totals
 * (plus the first lines of the screen, for the on-device debug panel). Everything stays on the phone.
 */
class SleepStageService : AccessibilityService() {
    private var last = 0L

    override fun onServiceConnected() {
        instance = this
        applyFilter()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() {}

    /** Once the oraimo package is known, ask Android to deliver events from that package only. */
    fun applyFilter() {
        val pkg = StageStore.savedPkg(this) ?: return
        val info = serviceInfo ?: return
        info.packageNames = arrayOf(pkg)
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (!StageStore.isTarget(this, pkg)) return
        val now = System.currentTimeMillis()
        if (now - last < 1500) return
        last = now

        val root = rootInActiveWindow ?: return
        val lines = ArrayList<String>()
        collect(root, lines, IntArray(1))
        if (lines.isEmpty() || StageParser.stageWordCount(lines) < 2) return

        val parsed = StageParser.parse(lines)
        if (parsed != null) StageStore.save(this, LocalDate.now(), parsed, lines.take(60))
        else StageStore.saveDebug(this, lines.take(60))
    }

    private fun collect(n: AccessibilityNodeInfo, out: MutableList<String>, count: IntArray) {
        if (count[0]++ > 800) return
        val t = n.text?.toString()?.trim().orEmpty()
        val d = n.contentDescription?.toString()?.trim().orEmpty()
        val s = if (t.isNotEmpty()) t else d
        if (s.isNotEmpty()) out.add(s.take(120))
        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            collect(c, out, count)
        }
    }

    companion object {
        @Volatile
        var instance: SleepStageService? = null
    }
}
