package com.yousef.wristcomic

/**
 * Pulls deep / light / REM / awake durations out of the text lines on the oraimo Sleep screen.
 * The exact layout of that screen is unknown, so this is deliberately forgiving:
 * a stage label can carry its duration on the same line or on one of the next few lines.
 */
object StageParser {
    private val ic = RegexOption.IGNORE_CASE
    private val skip = Regex("""avg|average|goal|target|week|month""", ic)
    private val words = mapOf(
        "deep" to Regex("""\bdeep\b""", ic),
        "light" to Regex("""\blight\b""", ic),
        "rem" to Regex("""\brem\b""", ic),
        "awake" to Regex("""\bawake\b""", ic),
    )
    private val hm = Regex("""(\d{1,2})\s*(?:hours?|hrs?|h)(?![a-z])(?:\s*(\d{1,2})\s*(?:minutes?|mins?|m)(?![a-z]))?""", ic)
    private val mOnly = Regex("""(\d{1,3})\s*(?:minutes?|mins?|m)(?![a-z])""", ic)
    private val colon = Regex("""^\s*(\d{1,2}):(\d{2})\s*$""")

    /** How many distinct stage words appear on this screen (used to decide if it is the Sleep page). */
    fun stageWordCount(lines: List<String>): Int =
        words.values.count { re -> lines.any { re.containsMatchIn(it) } }

    private fun durationIn(s: String): Int? {
        hm.find(s)?.let { m ->
            val h = m.groupValues[1].toInt()
            val mm = m.groupValues[2].ifEmpty { "0" }.toInt()
            return h * 60 + mm
        }
        mOnly.find(s)?.let { return it.groupValues[1].toInt() }
        return null
    }

    private fun findStage(lines: List<String>, key: String): Int? {
        val re = words.getValue(key)
        for (i in lines.indices) {
            val l = lines[i]
            if (!re.containsMatchIn(l) || skip.containsMatchIn(l)) continue
            durationIn(l)?.let { return it }
            for (j in 1..3) {
                val n = lines.getOrNull(i + j) ?: break
                if (skip.containsMatchIn(n)) break
                if (words.any { (k, r) -> k != key && r.containsMatchIn(n) }) break
                colon.matchEntire(n)?.let { return it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
                durationIn(n)?.let { return it }
            }
        }
        return null
    }

    fun parse(lines: List<String>): Stages? {
        val deep = findStage(lines, "deep") ?: return null
        val light = findStage(lines, "light") ?: return null
        val rem = findStage(lines, "rem") ?: return null
        val awake = findStage(lines, "awake") ?: 0
        val all = listOf(deep, light, rem, awake)
        if (all.any { it < 0 || it > 900 }) return null
        val total = all.sum()
        if (total < 90 || total > 1000) return null
        return Stages(deep, light, rem, awake)
    }
}
