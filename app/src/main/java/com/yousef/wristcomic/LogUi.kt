package com.yousef.wristcomic

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

private val INK: Color get() = C.Ink
private val PAPER: Color get() = C.Surface
private val PALETTE = listOf(0xFF9E9E9E, 0xFF9AD7FF, 0xFF2F6BFF, 0xFFFF4D4D, 0xFFFFD21F, 0xFF4CC763, 0xFFB57BFF, 0xFFFF9A3D).map { Color(it) }

private fun load(c: Context) = JSONObject(c.getSharedPreferences("log", 0).getString("data", "{}")!!)
private fun JSONArray?.list(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }

@Composable
private fun Chip(text: String, on: Boolean = false, fill: Color = C.Card, click: () -> Unit) =
    Text(text, color = INK, fontWeight = FontWeight.Bold, modifier = Modifier
        .padding(end = 4.dp, bottom = 4.dp)
        .drawBehind { drawRect(C.Shadow, androidx.compose.ui.geometry.Offset(4.dp.toPx(), 4.dp.toPx())) }
        .background(if (on) C.Yellow else fill).border(if (on) 4.dp else 2.dp, INK)
        .clickable(onClick = click).padding(horizontal = 12.dp, vertical = 10.dp))

@Composable
private fun Chips(options: List<String>, sel: String, pick: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o -> Chip(o, o == sel) { pick(o) } }
    }

@Composable
fun LogScreen(preset: String? = null, close: () -> Unit) {
    val ctx = LocalContext.current
    var data by remember { mutableStateOf(load(ctx).toString()) }
    val root = JSONObject(data)
    val days = root.optJSONObject("days") ?: JSONObject()
    val labels = root.optJSONObject("labels") ?: JSONObject()
    var month by remember { mutableStateOf(YearMonth.now()) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    val day = days.optJSONObject("$date") ?: JSONObject()
    val logs = day.optJSONArray("logs").list()
    val colors = day.optJSONArray("colors").list().map { it.toInt() }

    // Journal pages live in the planner store, the same place the Journal tab writes to.
    val planner = ctx.getSharedPreferences("planner", 0)
    var pages by remember { mutableStateOf(planner.getString("data", "{}")!!) }
    fun note(d: LocalDate) = JSONObject(pages).optJSONObject("days")?.optJSONObject("$d")?.optString("note") ?: ""
    fun saveNote(text: String) {
        val all = JSONObject(pages)
        val allDays = all.optJSONObject("days") ?: JSONObject()
        val page = allDays.optJSONObject("$date") ?: JSONObject()
        all.put("days", allDays.put("$date", page.put("note", text)))
        pages = all.toString()
        planner.edit().putString("data", pages).apply()
    }

    fun commit() {
        root.put("days", days.put("$date", day)).put("labels", labels)
        data = root.toString()
        ctx.getSharedPreferences("log", 0).edit().putString("data", data).apply()
    }

    var kind by remember { mutableStateOf(if (preset == "Habit") "Caffeine" else "Workout") }
    var type by remember { mutableStateOf(if (preset == "Judo") "Judo" else "Push") }
    var drink by remember { mutableStateOf("Coffee") }
    var cups by remember { mutableStateOf("1") }
    var mins by remember { mutableStateOf("60") }
    var effort by remember { mutableStateOf("6") }
    var time by remember { mutableStateOf(LocalTime.now().withSecond(0).withNano(0)) }

    Column(Modifier.fillMaxSize().background(PAPER).systemBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Chip("Back") { close() }
        if (preset != null) Chips(listOf("Today", "Yesterday"), if (date == LocalDate.now()) "Today" else "Yesterday") {
            date = if (it == "Today") LocalDate.now() else LocalDate.now().minusDays(1)
        }
        if (preset == null) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip("<") { month = month.minusMonths(1) }
            Text("${month.month} ${month.year}", color = INK, fontWeight = FontWeight.Black)
            Chip(">") { month = month.plusMonths(1) }
        }
        val blanks = month.atDay(1).dayOfWeek.value % 7
        val cells: List<Int?> = List(blanks) { null } + (1..month.lengthOfMonth()).toList()
        Row { listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { Text(it, Modifier.weight(1f), color = INK) } }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (week + List(7 - week.size) { null }).forEach { n ->
                    Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                        if (n != null) {
                            val d = month.atDay(n)
                            val o = days.optJSONObject("$d")
                            val cs = o?.optJSONArray("colors").list()
                            Row(Modifier.fillMaxSize().background(C.Card)) {
                                cs.forEach { Box(Modifier.weight(1f).fillMaxHeight().background(PALETTE[it.toInt()])) }
                            }
                            Box(Modifier.fillMaxSize().border(if (d == date) 4.dp else 1.dp, INK).clickable { date = d })
                            val dot = if ((o?.optJSONArray("logs")?.length() ?: 0) > 0 || note(d).isNotBlank() || photoFile(ctx, d).exists()) " •" else ""
                            Text("$n$dot", color = INK, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        // Legend: only colors you have named
        PALETTE.indices.filter { labels.optString("$it").isNotBlank() }.forEach { i ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(20.dp).background(PALETTE[i]).border(2.dp, INK))
                Text(labels.optString("$i"), color = INK)
            }
        }

        val vm: MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
        val state by vm.state.collectAsState()
        (state as? UiState.Ready)?.report?.history?.firstOrNull { it.date == date }?.let {
            Panel("Watch, $date", "Sleep score ${it.sleepScore ?: "?"}, resting HR ${it.restingHr?.toInt() ?: "?"}, steps ${it.steps}")
        }
        if (date <= LocalDate.now()) OutlinedTextField(note(date), { saveNote(it) }, Modifier.fillMaxWidth(),
            label = { Text("Journal page, $date") },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = INK, unfocusedTextColor = INK))
        if (date <= LocalDate.now()) DayPhoto(date)

        Text("Color $date (up to 2)", color = INK, fontWeight = FontWeight.Black)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PALETTE.forEachIndexed { i, p ->
                Chip(if (i in colors) "✓" else "  ", fill = p) {
                    val next = if (i in colors) colors - i else (colors + i).takeLast(2)
                    day.put("colors", JSONArray(next.map { "$it" })); commit()
                }
            }
        }
        colors.forEach { i ->
            OutlinedTextField(labels.optString("$i"), { labels.put("$i", it); commit() },
                label = { Text("Name color ${i + 1}") }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = INK, unfocusedTextColor = INK))
        }

        BackupButtons { data = load(ctx).toString(); pages = planner.getString("data", "{}")!! }
        }

        Text("Log it", color = INK, fontWeight = FontWeight.Black)
        Chips(listOf("Workout", "Caffeine", "Late screen"), kind) { kind = it }
        if (kind == "Workout") {
            Chips(listOf("Push", "Pull", "Upper", "Lower", "Judo", "Cardio"), type) { type = it }
            OutlinedTextField(type, { type = it }, label = { Text("Type (or write your own)") }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = INK, unfocusedTextColor = INK))
            Text("Minutes", color = INK); Chips(listOf("30", "45", "60", "90", "120"), mins) { mins = it }
            Text("How hard (1-10)", color = INK); Chips((1..10).map { "$it" }, effort) { effort = it }
        }
        if (kind == "Caffeine") {
            Chips(listOf("Coffee", "Espresso", "Tea", "Energy drink", "Cola"), drink) { drink = it }
            Text("Cups or cans", color = INK); Chips(listOf("0.5", "1", "2", "3", "4"), cups) { cups = it }
        }
        Chip(if (kind == "Late screen") "Screen off at $time" else "Time: $time") {
            TimePickerDialog(ctx, { _, h, m -> time = LocalTime.of(h, m) }, time.hour, time.minute, true).show()
        }
        Chip("Add to $date", fill = C.Mint) {
            val entry = when (kind) {
                "Workout" -> "$time $type, $mins min, effort $effort/10"
                "Caffeine" -> "$time $drink x $cups"
                else -> "Screen off at $time"
            }
            day.put("logs", JSONArray(logs + entry)); commit()
        }
        logs.forEachIndexed { i, l ->
            Chip("$l   ✕") { day.put("logs", JSONArray(logs.filterIndexed { j, _ -> j != i })); commit() }
        }
        Chip("Export my logs") {
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, data), "Export"))
        }
    }
}
