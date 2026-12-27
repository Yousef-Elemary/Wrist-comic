package com.yousef.wristcomic

import android.Manifest
import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.os.Build
import android.widget.RemoteViews
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.*
import java.util.Calendar
import kotlin.math.abs

val PAGES = listOf("Vision", "Today", "Habits", "To-do", "Goals", "Journal")

@Composable
fun Panel(title: String, body: String = "", click: (() -> Unit)? = null) =
    ComicPanel(if (click != null) Modifier.clickable(onClick = click) else Modifier, dots = C.Blue.copy(alpha = 0.2f)) {
        Text(title, style = ink(18, FontWeight.Black, italic = true))
        if (body.isNotEmpty()) Text(body, style = ink(14))
    }

private fun logs(c: Context): Map<LocalDate, List<String>> {
    val days = JSONObject(c.getSharedPreferences("log", 0).getString("data", "{}")!!).optJSONObject("days") ?: return emptyMap()
    return days.keys().asSequence().associate { k ->
        val a = days.getJSONObject(k).optJSONArray("logs")
        LocalDate.parse(k) to List(a?.length() ?: 0) { a!!.getString(it) }
    }
}
private fun at(l: String) = runCatching { LocalTime.parse(l.takeLast(5).takeIf { l.startsWith("Screen") } ?: l.take(5)) }.getOrNull()
private val HABITS: List<Pair<String, (String) -> Boolean>> = listOf(
    "Caffeine after 15:00" to { l -> " x " in l && (at(l)?.hour ?: 0) >= 15 },
    "Late screen (23:00+)" to { l -> l.startsWith("Screen") && (at(l)?.hour ?: 12).let { it >= 23 || it < 5 } },
    "Workout" to { l -> "effort" in l },
    "Hard workout (8+)" to { l -> Regex("effort (8|9|10)/").containsMatchIn(l) },
)

/** Sleep-score change on nights after a habit day. Needs 5 nights with and 5 without. */
private fun effects(r: Report, log: Map<LocalDate, List<String>>, recent: Boolean) = HABITS.map { (name, has) ->
    val (yes, no) = r.allNights.partition { n -> log[n.wakeDate.minusDays(1)].orEmpty().any(has) }
    val seen = !recent || yes.any { it.wakeDate > r.today.minusDays(7) }
    name to if (yes.size >= 5 && no.size >= 5 && seen) yes.map { it.score }.average() - no.map { it.score }.average() else null
}

private fun median(v: List<Double>) = v.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }
private fun wake(n: Night) = n.end.hour * 60 + n.end.minute
private fun hm(m: Int) = "${m / 60}h ${m % 60}m"
private fun clock(m: Int) = LocalTime.of(m / 60 % 24, m % 60).toString()

private fun metrics(r: Report): List<Triple<String, List<Double>, (Double) -> String>> {
    val past = r.history.filter { it.date < r.today }
    return listOf(
        Triple("Resting HR", past.mapNotNull { it.restingHr }, { v -> "${v.toInt()} bpm" }),
        Triple("Sleep", past.mapNotNull { it.sleepMin?.toDouble() }, { v -> hm(v.toInt()) }),
        Triple("SpO2", past.mapNotNull { it.spo2 }, { v -> "${v.toInt()}%" }),
        Triple("Steps", past.filter { it.steps > 0 }.map { it.steps.toDouble() }, { v -> "${v.toInt()}" }),
        Triple("Bedtime", r.allNights.map { it.bedMin.toDouble() }, { v -> Analyzer.bedToTime(v).toString() }),
        Triple("Wake time", r.allNights.map { wake(it).toDouble() }, { v -> clock(v.toInt()) }),
    )
}

@Composable
fun Page(name: String, r: Report, add: (String) -> Unit) {
    val ctx = LocalContext.current
    val log = remember(name) { logs(ctx) }
    when (name) {
        "My baseline" -> metrics(r).forEach { (t, v, f) ->
            if (v.size < 7) Panel(t, "Still learning you (${v.size}/7)")
            else v.sorted().let { s -> Panel("$t: ${f(median(v))}", "Usual range ${f(s[s.size / 4])} to ${f(s[s.size * 3 / 4])}") }
        }
        "Trends" -> {
            val labels = r.days.map { it.date.dayOfWeek.name.take(1) }
            val nights = r.days.mapNotNull { it.sleepMin }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Ring(if (nights.isEmpty()) 0 else nights.count { it >= 420 } * 100 / nights.size, "Nights 7h+", C.Blue)
                Ring(if (r.days.isEmpty()) 0 else r.days.count { it.steps >= 8000 } * 100 / r.days.size, "Days 8k+ steps", C.Red)
            }
            Caption("Sleep, last 14 nights")
            ComicBars(r.days.map { it.sleepMin?.toFloat() }, C.Blue, labels, goal = 480f)
            Caption("Resting heart rate")
            ComicLine(r.days.map { it.restingHr?.toFloat() }, C.Red, " bpm", labels)
            Caption("Steps")
            ComicBars(r.days.map { it.steps.toFloat() }, C.Yellow, labels, goal = 8000f)
            listOf("My baseline", "Sleep + bedtime", "Trends + habits", "Weekly villain", "Recap issues").forEach {
            Caption(it); Page(it, r, add)
            }
        }
        "Sleep + bedtime" -> {
            if (r.allNights.size < 7) Panel("Consistency", "Still learning you (${r.allNights.size}/7)")
            else {
                val beds = r.allNights.map { it.bedMin.toDouble() }
                val wakes = r.allNights.map { wake(it).toDouble() }
                val off = (beds.map { abs(it - median(beds)) }.average() + wakes.map { abs(it - median(wakes)) }.average()) / 2
                val bed = (median(wakes).toInt() - 495 + 1440) % 1440
                Panel("Consistency ${(100 - off / 1.2).toInt().coerceIn(0, 100)}/100", "Bed and wake times move about ${off.toInt()} min from your usual.")
                Panel("Aim for bed at ${clock(bed)}", "8 hours before your usual wake time, plus 15 min to fall asleep.")
                val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
                Panel("Set wind-down reminder", "Daily, about 30 min before. Set it again after a reboot.") {
                    if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                    Reminder.set(ctx, (bed - 30 + 1440) % 1440)
                    android.widget.Toast.makeText(ctx, "Reminder set", 0).show()
                }
            }
        }
        "Trends + habits" -> {
            effects(r, log, false).forEach { (h, d) -> Panel(h, d?.let { "Next-night sleep score ${"%+.0f".format(it)}. A pattern, not proof." } ?: "Needs 5 nights with and 5 without.") }
        }
        "Weekly villain" -> {
            val v = effects(r, log, true).filter { (it.second ?: 0.0) < -3 }.minByOrNull { it.second!! }
            if (v == null) Panel("No villain unmasked", "Either you behaved or there isn't enough data.")
            else Panel("THE VILLAIN: ${v.first}", "Sleep score ${"%.0f".format(v.second)} on those nights. Prime suspect, not convicted.")
        }
        "Recap issues" -> listOf(7 to "Weekly issue", 28 to "Monthly issue").forEach { (days, t) ->
            val h = r.history.takeLast(days)
            val sc = h.mapNotNull { it.sleepScore }
            val best = h.filter { it.sleepScore != null }.maxByOrNull { it.sleepScore!! }
            val work = log.filterKeys { it > r.today.minusDays(days.toLong()) }.values.sumOf { v -> v.count { "effort" in it } }
            Panel(t, "Average sleep score: ${if (sc.isEmpty()) "?" else sc.average().toInt()}\nAverage steps: ${h.map { it.steps }.average().toInt()}\nWorkouts: $work\nBest night: ${best?.date ?: "?"}")
        }
    }
}

class Reminder : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val m = c.getSystemService(NotificationManager::class.java)
        m.createNotificationChannel(NotificationChannel("bed", "Wind-down", NotificationManager.IMPORTANCE_DEFAULT))
        m.notify(1, Notification.Builder(c, "bed").setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Wind down").setContentText("Put the phone down. The sequel can wait.").build())
    }
    companion object {
        fun set(c: Context, minute: Int) {
            val t = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, minute / 60); set(Calendar.MINUTE, minute % 60); set(Calendar.SECOND, 0)
                if (timeInMillis < System.currentTimeMillis()) add(Calendar.DATE, 1)
            }
            val p = PendingIntent.getBroadcast(c, 0, Intent(c, Reminder::class.java), PendingIntent.FLAG_IMMUTABLE)
            c.getSystemService(AlarmManager::class.java).setInexactRepeating(AlarmManager.RTC_WAKEUP, t.timeInMillis, AlarmManager.INTERVAL_DAY, p)
        }
    }
}

class ScoreWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val v = RemoteViews(c.packageName, R.layout.widget)
        v.setTextViewText(R.id.text, c.getSharedPreferences("widget", 0).getString("t", "Open Wrist Comic"))
        v.setOnClickPendingIntent(R.id.text, PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        m.updateAppWidget(ids, v)
    }
    companion object {
        fun push(c: Context, r: Report) {
            c.getSharedPreferences("widget", 0).edit().putString("t", "Sleep ${r.sleepScore ?: "?"}\nRecovery ${r.recovery ?: "?"}\nas of ${r.today}").apply()
            val m = AppWidgetManager.getInstance(c)
            ScoreWidget().onUpdate(c, m, m.getAppWidgetIds(ComponentName(c, ScoreWidget::class.java)))
        }
    }
}
