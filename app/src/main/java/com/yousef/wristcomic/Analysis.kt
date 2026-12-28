package com.yousef.wristcomic

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class Stages(val deep: Int, val light: Int, val rem: Int, val awake: Int) {
    val total: Int get() = deep + light + rem + awake
}

data class Night(
    val wakeDate: LocalDate,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val minutes: Int,
    val avgHr: Double?,
    val minHr: Double?,
    val avgSpo2: Double?,
    val bedMin: Int,   // minutes since 12:00 noon (so 23:00 = 660, 01:00 = 780)
    val score: Int = 0,
    val stages: Stages? = null,
)

data class Day(
    val date: LocalDate,
    val steps: Long,
    val avgHr: Double?,
    val restingHr: Double?,
    val spo2: Double?,
    val workoutMin: Int,
    val sleepMin: Int?,
    val sleepScore: Int?,
    val tension: Int? = null,
)

data class Sedentary(val date: LocalDate, val gapMinutes: Int, val from: LocalTime, val to: LocalTime)

enum class Verdict { PUSH, NORMAL, EASY, REST, UNKNOWN }
enum class Illness { NONE, MILD, WARN }

data class Report(
    val today: LocalDate,
    val nights: List<Night>,
    val days: List<Day>,
    val lastNight: Night?,
    val sleepScore: Int?,
    val recovery: Int?,
    val baseRhr: Double?,
    val currentRhr: Double?,
    val baseSpo2: Double?,
    val sleepDebtMin: Int,
    val bestBed: Pair<LocalTime, LocalTime>?,
    val weekendDriftMin: Int?,
    val rhrSleepR: Double?,
    val acwr: Double?,
    val verdict: Verdict,
    val sedentary: Sedentary?,
    val illness: Illness,
    val tensionToday: Int?,
    val hasAnyData: Boolean,
    val history: List<Day> = emptyList(),
    val allNights: List<Night> = emptyList(),
)

object Analyzer {
    const val TARGET_SLEEP = 480

    fun bedToTime(bedMin: Double): LocalTime {
        val total = (((bedMin.roundToInt() + 720) % 1440) + 1440) % 1440
        return LocalTime.of(total / 60, total % 60)
    }

    private fun bedMinOf(z: ZonedDateTime): Int = ((z.hour * 60 + z.minute) - 720 + 1440) % 1440

    private fun List<Double>.med(): Double? {
        if (isEmpty()) return null
        val s = sorted()
        val m = s.size / 2
        return if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2
    }

    private fun List<Double>.pct(p: Double): Double? {
        if (isEmpty()) return null
        val s = sorted()
        return s[((s.size - 1) * p).toInt()]
    }

    private fun List<Double>.avgOrNull(): Double? = if (isEmpty()) null else average()

    private fun pearson(x: List<Double>, y: List<Double>): Double? {
        if (x.size < 6) return null
        val mx = x.average()
        val my = y.average()
        var sxy = 0.0
        var sxx = 0.0
        var syy = 0.0
        for (i in x.indices) {
            sxy += (x[i] - mx) * (y[i] - my)
            sxx += (x[i] - mx).pow(2)
            syy += (y[i] - my).pow(2)
        }
        if (sxx == 0.0 || syy == 0.0) return null
        return sxy / sqrt(sxx * syy)
    }

    private fun sleepScore(n: Night, baseHr: Double?, medBed: Double?): Int {
        val dur = if (n.minutes <= 600) 40.0 * minOf(n.minutes / TARGET_SLEEP.toDouble(), 1.0)
        else 40.0 - minOf((n.minutes - 600) / 30.0, 10.0)
        val reg = if (medBed == null) 15.0 else 25.0 * (1 - minOf(abs(n.bedMin - medBed) / 120.0, 1.0))
        val hr = if (n.avgHr == null || baseHr == null) 12.0
        else 20.0 * (1 - ((n.avgHr - baseHr).coerceIn(0.0, 10.0) / 10.0))
        val ox = if (n.avgSpo2 == null) 10.0 else 15.0 * ((n.avgSpo2 - 90.0) / 5.0).coerceIn(0.0, 1.0)
        return (dur + reg + hr + ox).roundToInt().coerceIn(0, 100)
    }

    fun analyze(raw: Raw, stageCaptures: Map<LocalDate, Stages> = emptyMap()): Report {
        val z = ZoneId.systemDefault()
        val now = Instant.now()
        val today = LocalDate.now(z)
        fun d(i: Instant): LocalDate = i.atZone(z).toLocalDate()

        val hr = raw.hr.flatMap { rec -> rec.samples.map { it.time to it.beatsPerMinute.toDouble() } }
        val spo = raw.spo2.map { it.time to it.percentage.value }

        // ---- nights (longest session per wake date) ----
        // Merge pieces of one night (gaps up to 2 hours), counting overlaps once.
        val merged = mutableListOf<Triple<Instant, Instant, Long>>()
        for (x in raw.sleep.sortedBy { it.startTime }) {
            val l = merged.lastOrNull()
            if (l != null && x.startTime <= l.second.plusSeconds(7200)) {
                val extra = max(0L, x.endTime.epochSecond - maxOf(x.startTime, l.second).epochSecond)
                merged[merged.lastIndex] = Triple(l.first, maxOf(l.second, x.endTime), l.third + extra)
            } else merged.add(Triple(x.startTime, x.endTime, x.endTime.epochSecond - x.startTime.epochSecond))
        }
        val rawNights = merged
            .filter { it.third >= 5400 }
            .groupBy { d(it.second) }
            .map { (date, list) ->
                val best = list.maxByOrNull { it.third }!!
                val st = best.first
                val en = best.second
                val hrs = hr.filter { it.first >= st && it.first <= en }.map { it.second }
                val sp = spo.filter { it.first >= st && it.first <= en }.map { it.second }
                val zs = st.atZone(z)
                val ze = en.atZone(z)
                Night(
                    wakeDate = date, start = zs, end = ze,
                    minutes = (best.third / 60).toInt(),
                    avgHr = hrs.avgOrNull(), minHr = hrs.pct(0.1), avgSpo2 = sp.avgOrNull(),
                    bedMin = bedMinOf(zs),
                )
            }
        val baseSleepHr = rawNights.mapNotNull { it.avgHr }.med()
        val medBed = rawNights.map { it.bedMin.toDouble() }.med()
        val baseNights = rawNights.map { it.copy(score = sleepScore(it, baseSleepHr, medBed)) }.sortedBy { it.wakeDate }
        // Match each captured stage breakdown to the night whose length fits best (within 30 min).
        val stageByWake = HashMap<LocalDate, Stages>()
        for ((capDate, st) in stageCaptures.toSortedMap()) {
            val best = baseNights
                .filter { it.wakeDate >= capDate.minusDays(2) && it.wakeDate <= capDate }
                .minByOrNull { abs(it.minutes - st.total) }
            if (best != null && abs(best.minutes - st.total) <= 30) stageByWake[best.wakeDate] = st
        }
        val nights = baseNights.map { n ->
            val st = stageByWake[n.wakeDate]
            if (st == null) n
            else n.copy(stages = st, score = (n.score * 0.9 + stagePts(st)).roundToInt().coerceIn(0, 100))
        }
        val nightByWake = nights.associateBy { it.wakeDate }

        // ---- days ----
        val hrByDay = hr.groupBy({ d(it.first) }, { it.second })
        val spoByDay = spo.groupBy({ d(it.first) }, { it.second })
        val rhrByDay = raw.rhr.groupBy({ d(it.time) }, { it.beatsPerMinute.toDouble() })
        val workByDay = raw.workouts.groupBy(
            { d(it.startTime) },
            { ((it.endTime.epochSecond - it.startTime.epochSecond) / 60).toInt() },
        )
        val allDays0 = (27 downTo 0).map { i ->
            val date = today.minusDays(i.toLong())
            val n = nightByWake[date]
            Day(
                date = date,
                steps = raw.stepsByDay[date] ?: 0L,
                avgHr = hrByDay[date]?.average(),
                restingHr = rhrByDay[date]?.average() ?: n?.minHr,
                spo2 = n?.avgSpo2 ?: spoByDay[date]?.average(),
                workoutMin = workByDay[date]?.sum() ?: 0,
                sleepMin = n?.minutes,
                sleepScore = n?.score,
            )
        }

        // ---- baselines ----
        val currentRhr = allDays0.takeLast(2).reversed().firstNotNullOfOrNull { it.restingHr }
        val baseRhr = allDays0.dropLast(1).mapNotNull { it.restingHr }.takeIf { it.size >= 7 }?.med()
        val tMap = tensionByDay(raw, hr, baseRhr, z)
        val allDays = allDays0.map { it.copy(tension = tMap[it.date]) }
        val baseSpo2 = nights.mapNotNull { it.avgSpo2 }.med()
        val lastNight = nights.lastOrNull { it.wakeDate >= today.minusDays(1) }

        // ---- load ratio (acute 3 completed days vs previous 21) ----
        fun load(day: Day) = day.workoutMin + day.steps / 200.0
        // Days with no steps and no workout are missing data, not rest days.
        fun recorded(days: List<Day>) = days.filter { it.steps > 0L || it.workoutMin > 0 }
        val acuteDays = recorded(allDays.subList(allDays.size - 4, allDays.size - 1))
        val chronicDays = recorded(allDays.subList(allDays.size - 25, allDays.size - 4))
        val chronic = if (chronicDays.size >= 10) chronicDays.map { load(it) }.average() else 0.0
        val acwr = if (acuteDays.size >= 2 && chronic > 5.0)
            acuteDays.map { load(it) }.average() / chronic else null

        // ---- recovery ----
        val rhrPts = if (currentRhr != null && baseRhr != null)
            40.0 - ((currentRhr - baseRhr + 2) * 3.5).coerceIn(0.0, 40.0) else 25.0
        val sleepPts = (lastNight?.score ?: 60) * 0.4
        val loadPts = if (acwr != null) 20.0 * (1 - (acwr - 1.0).coerceIn(0.0, 1.0)) else 15.0
        val recovery = if (currentRhr != null || lastNight != null)
            (rhrPts + sleepPts + loadPts).roundToInt().coerceIn(0, 100) else null
        val verdict = when {
            recovery == null -> Verdict.UNKNOWN
            recovery >= 75 -> Verdict.PUSH
            recovery >= 55 -> Verdict.NORMAL
            recovery >= 35 -> Verdict.EASY
            else -> Verdict.REST
        }

        // ---- sleep insights ----
        val debt = nights.filter { it.wakeDate > today.minusDays(7) }.sumOf { max(0, TARGET_SLEEP - it.minutes) }
        val bestBed = if (nights.size >= 5) {
            val top = nights.sortedByDescending { it.score }.take(max(3, nights.size / 3))
            val mb = top.map { it.bedMin.toDouble() }.med()!!
            bedToTime(mb - 30) to bedToTime(mb + 30)
        } else null

        val (weekend, weekday) = nights.partition {
            it.start.minusHours(6).toLocalDate().dayOfWeek in listOf(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        }
        val drift = if (weekend.size >= 2 && weekday.size >= 3) {
            val a = weekend.map { it.bedMin.toDouble() }.med()!!
            val b = weekday.map { it.bedMin.toDouble() }.med()!!
            (a - b).roundToInt()
        } else null

        val xs = mutableListOf<Double>()
        val ys = mutableListOf<Double>()
        for (n in nights) {
            val rh = allDays.firstOrNull { it.date == n.wakeDate }?.restingHr
            if (rh != null) { xs.add(n.minutes.toDouble()); ys.add(rh) }
        }
        val corr = pearson(xs, ys)

        // ---- illness early warning ----
        val lastSpo = lastNight?.avgSpo2
        val rhrDiff = if (currentRhr != null && baseRhr != null) currentRhr - baseRhr else null
        val spoDown = lastSpo != null && ((baseSpo2 != null && lastSpo <= baseSpo2 - 1.5) || lastSpo < 94.0)
        val illness = when {
            rhrDiff != null && rhrDiff >= 6 && spoDown -> Illness.WARN
            rhrDiff != null && rhrDiff >= 8 -> Illness.MILD
            else -> Illness.NONE
        }

        val hasAny = nights.isNotEmpty() || allDays.any { it.steps > 0 || it.avgHr != null }

        return Report(
            today = today, nights = nights.takeLast(14), days = allDays.takeLast(14),
            lastNight = lastNight, sleepScore = lastNight?.score, recovery = recovery,
            baseRhr = baseRhr, currentRhr = currentRhr, baseSpo2 = baseSpo2,
            sleepDebtMin = debt, bestBed = bestBed, weekendDriftMin = drift, rhrSleepR = corr,
            acwr = acwr, verdict = verdict, sedentary = sedentary(raw, today, now, z),
            illness = illness,
            tensionToday = allDays.takeLast(2).reversed().firstNotNullOfOrNull { it.tension },
            hasAnyData = hasAny,
            history = allDays, allNights = nights,
        )
    }

    /** Light touch (10 of 100 points): deep ~15%, REM ~20% of sleep, and little time awake. */
    private fun stagePts(s: Stages): Double {
        val asleep = max(1, s.deep + s.light + s.rem).toDouble()
        val deepP = s.deep / asleep
        val remP = s.rem / asleep
        val awakeP = s.awake / (asleep + s.awake)
        return 4 * (deepP / 0.15).coerceIn(0.0, 1.0) +
            4 * (remP / 0.20).coerceIn(0.0, 1.0) +
            2 * (1 - (awakeP / 0.15).coerceIn(0.0, 1.0))
    }

    /**
     * ROUGH tension guess, NOT a stress score (no HRV on this watch):
     * average heart rate while awake (9:00-22:00) and not moving, compared with your own resting baseline.
     */
    private fun tensionByDay(raw: Raw, hr: List<Pair<Instant, Double>>, baseRhr: Double?, z: ZoneId): Map<LocalDate, Int> {
        if (baseRhr == null || raw.steps.isEmpty()) return emptyMap()
        val origins = raw.hr.map { it.metadata.dataOrigin.packageName }.toSet()
        var recs = raw.steps.filter { it.count > 0 && (origins.isEmpty() || it.metadata.dataOrigin.packageName in origins) }
        if (recs.isEmpty()) recs = raw.steps.filter { it.count > 0 }
        if (recs.isEmpty()) return emptyMap()

        val padded = recs.map { (it.startTime.epochSecond - 180) to (it.endTime.epochSecond + 180) }.sortedBy { it.first }
        val merged = mutableListOf<LongArray>()
        for ((s, e) in padded) {
            if (merged.isNotEmpty() && s <= merged.last()[1]) merged.last()[1] = maxOf(merged.last()[1], e)
            else merged.add(longArrayOf(s, e))
        }
        val starts = merged.map { it[0] }
        fun active(t: Long): Boolean {
            var lo = 0
            var hi = starts.size - 1
            var idx = -1
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                if (starts[mid] <= t) { idx = mid; lo = mid + 1 } else hi = mid - 1
            }
            return idx >= 0 && t <= merged[idx][1]
        }

        val coverageStart = raw.steps.minOf { it.startTime }
        val byDay = hr
            .filter { (t, _) ->
                t >= coverageStart && t.atZone(z).hour in 9..21 && !active(t.epochSecond)
            }
            .groupBy({ it.first.atZone(z).toLocalDate() }, { it.second })

        return byDay.filter { it.value.size >= 20 }.mapValues { (_, v) ->
            val excess = v.average() - baseRhr
            ((excess - 10.0) * 4.0).coerceIn(0.0, 100.0).roundToInt()
        }
    }

    private fun sedentary(raw: Raw, today: LocalDate, now: Instant, z: ZoneId): Sedentary? {
        val origins = raw.hr.map { it.metadata.dataOrigin.packageName }.toSet()
        var recs = raw.steps.filter { it.count > 0 && (origins.isEmpty() || it.metadata.dataOrigin.packageName in origins) }
        if (recs.isEmpty()) recs = raw.steps.filter { it.count > 0 }
        if (recs.isEmpty()) return null

        var best: Sedentary? = null
        var bestMin = 0
        for (date in listOf(today, today.minusDays(1))) {
            val ws = date.atTime(9, 0).atZone(z).toInstant()
            var we = date.atTime(22, 0).atZone(z).toInstant()
            if (we.isAfter(now)) we = now
            if (!we.isAfter(ws)) continue
            val ivs = recs.filter { it.endTime.isAfter(ws) && it.startTime.isBefore(we) }.sortedBy { it.startTime }
            if (ivs.isEmpty()) continue
            var cursor: Instant? = null
            for (r in ivs) {
                val s = maxOf(r.startTime, ws)
                val e = minOf(r.endTime, we)
                val c = cursor
                if (c != null && s.isAfter(c)) {
                    val m = Duration.between(c, s).toMinutes().toInt()
                    if (m >= 90 && m > bestMin) {
                        bestMin = m
                        best = Sedentary(date, m, c.atZone(z).toLocalTime(), s.atZone(z).toLocalTime())
                    }
                }
                if (c == null || e.isAfter(c)) cursor = e
            }
        }
        return best
    }
}
