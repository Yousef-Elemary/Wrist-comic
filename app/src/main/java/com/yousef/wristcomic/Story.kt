package com.yousef.wristcomic

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class Beat(val narration: String, val bubble: String, val sfx: String)
data class Quest(val emoji: String, val title: String, val text: String)

object Story {
    private val tf = DateTimeFormatter.ofPattern("h:mm a")
    fun fmt(t: LocalTime): String = t.format(tf)
    fun dur(min: Int): String = "${min / 60}h ${min % 60}m"
    private fun <T> List<T>.pick(seed: Int, salt: Int = 0): T = this[Math.floorMod(seed + salt * 7, size)]
    private fun Double.f1(): String = String.format(Locale.US, "%.1f", this)
    private fun Double.f0(): String = roundToInt().toString()

    fun sleep(r: Report, seed: Int): Beat {
        val n = r.lastNight ?: return Beat(
            "No sleep data. Either you didn't sleep, or the watch stayed home. Both are plot twists.",
            "Did I sleep? Nobody knows.", "???"
        )
        val s = r.sleepScore ?: 0
        val d = dur(n.minutes)
        return when {
            s >= 85 -> Beat(
                listOf(
                    "Last night's runtime: $d. Doctors are baffled. The bed is proud.",
                    "$d of actual sleep. Someone put the phone down. History is made."
                ).pick(seed),
                listOf("I feel like a freshly updated app.", "Is THIS what 'rested' feels like?").pick(seed, 1),
                "ZZZ-ENITH!"
            )
            s >= 65 -> Beat(
                listOf(
                    "$d. Respectable. The beige minivan of nights.",
                    "$d logged. Solid B+. Teacher writes: 'good effort'."
                ).pick(seed),
                listOf("Not bad. Not great. Moving on.", "7 out of 10, would sleep again.").pick(seed, 1),
                "ZZZ."
            )
            s >= 40 -> Beat(
                listOf(
                    "$d. The bed was available. The commitment was not.",
                    "$d. Sleep was attempted. Results: disputed."
                ).pick(seed),
                listOf("Tonight I sleep early. (Said that yesterday too.)", "I blame... everything.").pick(seed, 1),
                "YAWN!"
            )
            else -> Beat(
                listOf(
                    "$d. The pillow has filed a missing-person report.",
                    "Only $d. Your brain is running on 3% battery and spite."
                ).pick(seed),
                listOf("Sleep? Never met her.", "Coffee. Now. Don't talk.").pick(seed, 1),
                "ZOMBIE MODE"
            )
        }
    }

    fun recovery(r: Report, seed: Int): Beat {
        val x = r.recovery ?: return Beat(
            "Not enough data to judge recovery. The suspense is killing absolutely nobody.",
            "Wear me tonight, then we talk.", "?"
        )
        return when {
            x >= 75 -> Beat("Recovery $x%. Fully charged, like a phone that actually listens.", "Point me at something heavy.", "POW!")
            x >= 55 -> Beat("Recovery $x%. Charged enough to function, not enough to brag.", "I'm okay. Ask me after coffee.", "OK-ISH")
            x >= 35 -> Beat("Recovery $x%. The body politely requests a slower day.", "My legs have unionized.", "MEH!")
            else -> Beat("Recovery $x%. Your body just set an 'Out of Office' auto-reply.", "Do not disturb. Seriously.", "NOPE!")
        }
    }

    fun heart(r: Report, seed: Int): Beat {
        val cur = r.currentRhr
        val base = r.baseRhr
        if (cur == null || base == null) return Beat(
            "No resting heart rate to judge yet. Wear the watch overnight, hero.",
            "Thump? Thump? Anyone?", "..."
        )
        val diff = cur - base
        val c = cur.f0()
        val b = base.f0()
        return when {
            diff <= -2 -> Beat(
                "Resting heart rate: $c bpm, ${abs(diff).f0()} below your usual $b. Show-off.",
                "Calm. Efficient. Suspiciously zen.", "THUMP-thump"
            )
            diff < 2 -> Beat(
                "Resting heart rate: $c bpm, right on your $b baseline. Boringly stable (that's a compliment).",
                "Steady as a metronome.", "thump-thump"
            )
            diff < 6 -> Beat(
                "$c bpm, ${diff.f0()} above your usual $b. The heart is working overtime. Union rules apply.",
                "Something's up. Caffeine, stress, or last night.", "THUMP!"
            )
            else -> Beat(
                "$c bpm, ${diff.f0()} above your usual $b. Your heart is shouting. Maybe listen.",
                "Hello?? Rest?? Please??", "THUMP-THUMP-THUMP!"
            )
        }
    }

    fun spo2(r: Report): String {
        val x = r.lastNight?.avgSpo2 ?: return "No overnight oxygen reading. The lungs refuse to comment."
        return when {
            x >= 95 -> "Oxygen averaged ${x.f1()}% overnight. Lungs doing their job without a performance review."
            x >= 92 -> "Oxygen averaged ${x.f1()}%: a bit low-ish. Wrist sensors are noisy, so watch the trend, not one night."
            else -> "Oxygen averaged ${x.f1()}% overnight. If this keeps showing up, talk to a doctor. Not a joke panel."
        }
    }

    fun steps(r: Report, seed: Int): Beat {
        val yest = r.days.getOrNull(r.days.size - 2)?.steps ?: 0L
        val n = String.format(Locale.US, "%,d", yest)
        val base = when {
            yest >= 10000 -> Beat("Yesterday: $n steps. Legs: gainfully employed.", "I walked. Like a protagonist.", "STOMP!")
            yest >= 6000 -> Beat("Yesterday: $n steps. Technically a walker.", "I move. Sometimes. On purpose.", "STEP.")
            yest >= 3000 -> Beat("Yesterday: $n steps. The couch sends a thank-you note.", "The couch and I are in a relationship.", "PLOP!")
            else -> Beat("Yesterday: $n steps. Either you hibernated or the watch took a day off.", "I was... conserving energy.", "SPLAT")
        }
        val s = r.sedentary
        return if (s != null) base.copy(
            narration = base.narration + " VILLAIN ALERT: ${s.gapMinutes} min without moving (${fmt(s.from)} to ${fmt(s.to)}). The chair is winning."
        ) else base
    }

    fun coach(r: Report): Pair<String, String> = when (r.verdict) {
        Verdict.PUSH -> "GREEN LIGHT" to "Recovery says go. Train hard, then eat like it matters."
        Verdict.NORMAL -> "NORMAL DAY" to "Do your normal session. Don't hero it."
        Verdict.EASY -> "TAKE IT EASY" to "Walk, mobility, technique work. Ego stays home today."
        Verdict.REST -> "REST DAY" to "Sleep, food, water. Rest is a workout where the only exercise is not exercising."
        Verdict.UNKNOWN -> "NO VERDICT" to "Not enough data yet. Wear the watch tonight and ask again tomorrow."
    }

    fun sideQuests(r: Report): List<Quest> {
        val out = mutableListOf<Quest>()
        out += if (r.sleepDebtMin >= 60) Quest(
            "💸", "Sleep debt",
            "You owe your bed ${dur(r.sleepDebtMin)} this week (vs 8h a night). It accepts partial payments: go to bed ~30 min earlier for a few nights."
        ) else Quest("✅", "Sleep debt", "${dur(r.sleepDebtMin)} this week. Practically solvent. Who are you?")

        out += r.bestBed?.let {
            Quest("🛏️", "Your golden bedtime", "Your best nights start between ${fmt(it.first)} and ${fmt(it.second)}. Be IN bed then, not 'around then'.")
        } ?: Quest("🛏️", "Your golden bedtime", "Need about 5 nights of data to find your best window. Keep wearing the watch.")

        r.weekendDriftMin?.let {
            out += if (abs(it) >= 60) Quest(
                "🌗", "Weekend drift",
                "Thu/Fri nights start ${abs(it)} min ${if (it > 0) "later" else "earlier"} than the rest. Social jet lag: free, with no souvenirs."
            ) else Quest("🌗", "Weekend drift", "Weekend vs weekday bedtime: within ${abs(it)} min. Disciplined. Weird.")
        }

        r.rhrSleepR?.let {
            val rs = it.f1()
            out += when {
                it <= -0.3 -> Quest("🫀", "Sleep vs resting HR", "In your data, more sleep goes with a lower next-day resting HR (r = $rs). Your heart says thanks.")
                it >= 0.3 -> Quest("🫀", "Sleep vs resting HR", "Odd: more sleep goes with a higher resting HR (r = $rs). Probably noise, keep collecting.")
                else -> Quest("🫀", "Sleep vs resting HR", "No clear link between sleep length and resting HR yet (r = $rs). The heart is playing it cool.")
            }
        }

        out += r.acwr?.let {
            val x = it.f1()
            when {
                it < 0.8 -> Quest("🏋️", "Training load", "Recent load is ${x}x your normal. Room to push if recovery agrees.")
                it <= 1.3 -> Quest("🏋️", "Training load", "Load ratio $x: right in the sweet spot.")
                it <= 1.6 -> Quest("🏋️", "Training load", "Load ratio $x: ramping up fast. Watch your recovery score.")
                else -> Quest("🏋️", "Training load", "Load ratio $x: that's a spike. Injuries love spikes.")
            }
        } ?: Quest("🏋️", "Training load", "Need about 3 weeks of activity data to compare your load.")
        return out
    }

    fun tips(r: Report): List<String> {
        val t = mutableListOf<String>()
        val n = r.lastNight
        if (n != null && n.minutes < 420) {
            val wake = n.end.toLocalTime()
            t += "You slept ${dur(n.minutes)}. To get 8h with your usual wake time (${fmt(wake)}), be in bed by ${fmt(wake.minusHours(8))}."
        }
        val sp = n?.avgSpo2
        if (sp != null && sp < 95) t += "Overnight SpO2 averaged ${sp.f1()}%. Try a cooler, ventilated room and sleeping on your side. Wrist readings are noisy, so judge the trend."
        val yest = r.days.getOrNull(r.days.size - 2)?.steps ?: 0L
        if (yest in 1..4999) t += "Yesterday: $yest steps. A 20-minute walk adds roughly 2,000. Cheap win."
        r.sedentary?.let { t += "Longest sit-in: ${it.gapMinutes} min. Stand up every 45-60 min, even for 2 minutes." }
        val cur = r.currentRhr
        val base = r.baseRhr
        if (cur != null && base != null && cur - base >= 3) {
            t += "Resting HR is ${(cur - base).f0()} bpm above your baseline. Hydrate, ease off late caffeine, and check tomorrow's number."
        }
        if (r.sleepDebtMin >= 120) t += "Sleep debt is ${dur(r.sleepDebtMin)}. Repay it gradually (30-45 min earlier), not with one 12-hour weekend coma."
        if (t.isEmpty()) t += "Nothing to nag about today. Suspicious. Keep it up."
        return t
    }

    fun stages(s: Stages): String {
        val asleep = (s.deep + s.light + s.rem).coerceAtLeast(1)
        val deepP = (s.deep * 100.0 / asleep).roundToInt()
        val remP = (s.rem * 100.0 / asleep).roundToInt()
        val a = when {
            deepP < 10 -> "Deep sleep $deepP%: the brain's cleaning crew barely clocked in."
            deepP >= 13 -> "Deep sleep $deepP%: the cleaning crew did overtime."
            else -> "Deep sleep $deepP%: the crew showed up and did the minimum."
        }
        val b = when {
            remP < 15 -> "REM $remP%: dreams were mostly reruns."
            remP <= 28 -> "REM $remP%: a healthy amount of weird dreams."
            else -> "REM $remP%: your brain binge-watched dreams."
        }
        return "$a $b Wrist stages are rough, so treat them like weather forecasts."
    }

    fun tension(r: Report, seed: Int): Beat {
        val x = r.tensionToday ?: return Beat(
            "Not enough still-and-awake heart data yet. This meter needs a few hours of you sitting around with the watch on.",
            "I was being mysterious.", "???"
        )
        return when {
            x < 25 -> Beat("Tension $x/100. Calm. Suspiciously monk-like.", "Inner peace is loading...", "AHHH.")
            x < 55 -> Beat("Tension $x/100. Normal human levels of low-grade worry.", "I'm fine. (Eye twitches.)", "hmm.")
            x < 80 -> Beat("Tension $x/100. Your heart is running a side hustle while you sit still. Caffeine? Deadlines? Group chat?", "I'm not stressed, I'm energized.", "BZZZT!")
            else -> Beat("Tension $x/100. Wired. Your heart treats sitting like a sprint.", "Everything is fine. EVERYTHING.", "KA-BOOM!")
        }
    }
}
