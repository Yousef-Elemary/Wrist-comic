package com.yousef.wristcomic

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Slider
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

val SLAB = FontFamily(Font(R.font.alfa))
private fun slab(n: Int, col: Color = C.Ink) = TextStyle(color = col, fontFamily = SLAB, fontSize = n.sp, lineHeight = (n + 4).sp)

private val BASE = listOf("Water", "Focus", "Journal", "Sleep by 11", "8000 steps", "Workout")
private fun JSONObject.arr(k: String) = optJSONArray(k) ?: JSONArray().also { put(k, it) }
private fun JSONObject.obj(k: String) = optJSONObject(k) ?: JSONObject().also { put(k, it) }
private fun JSONArray.objs() = List(length()) { getJSONObject(it) }

private class Data(val root: JSONObject, val logs: JSONObject, val r: Report?) {
    val today: LocalDate = LocalDate.now()
    val start: LocalDate = LocalDate.parse(root.optString("start", "$today"))
    val habits = BASE + root.arr("habits").let { a -> List(a.length()) { a.getString(it) } }
    fun day(d: LocalDate) = root.obj("days").obj("$d")
    fun done(h: String, d: LocalDate): Boolean = when (h) {
        "Water" -> day(d).optInt("water") >= 8
        "Focus" -> day(d).optInt("focus") >= 50
        "Journal" -> day(d).optString("note").isNotBlank()
        "Sleep by 11" -> r?.allNights?.any { it.wakeDate == d.plusDays(1) && it.bedMin <= 660 } == true
        "8000 steps" -> r?.history?.any { it.date == d && it.steps >= 8000 } == true
        "Workout" -> logs.optJSONObject("$d")?.optJSONArray("logs")?.toString()?.contains("effort") == true ||
            r?.history?.any { it.date == d && it.workoutMin > 0 } == true
        else -> day(d).optBoolean(h)
    }
    /** Streak and Rest Passes. 7 kept days earn a pass; a pass covers one miss. */
    fun streak(h: String): Pair<Int, Int> {
        var s = 0; var pass = 0; var d = start
        while (d <= today) {
            if (done(h, d)) { s++; if (s % 7 == 0) pass++ }
            else if (d < today) { if (s > 0 && pass > 0) pass-- else s = 0 }
            d = d.plusDays(1)
        }
        return s to pass
    }
    fun pct(d: LocalDate) = habits.count { done(it, d) } * 100 / habits.size
    fun week() = (6L downTo 0L).map { today.minusDays(it) }
    fun open() = root.arr("tasks").objs().filter { it.optString("done").isEmpty() }
    fun late() = open().filter { LocalDate.parse(it.getString("due")) < today }
}

@Composable
fun Ring(pct: Int, label: String, color: Color) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val box = Size(size.width, size.height)
            drawArc(C.Line, 0f, 360f, false, Offset.Zero, box, style = Stroke(34f))
            drawArc(C.Card, 0f, 360f, false, Offset.Zero, box, style = Stroke(24f))
            drawArc(color, -90f, pct.coerceIn(0, 100) * 3.6f, false, Offset.Zero, box, style = Stroke(24f))
        }
        Text("$pct%", style = ink(20, FontWeight.Black))
    }
    Text(label, style = ink(12, FontWeight.Bold))
}

@Composable
private fun Input(value: String, label: String, change: (String) -> Unit) = OutlinedTextField(
    value, change, Modifier.fillMaxWidth(), label = { Text(label) },
    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = C.Ink, unfocusedTextColor = C.Ink))

private fun pickDate(c: Context, got: (LocalDate) -> Unit) {
    val n = LocalDate.now()
    DatePickerDialog(c, { _, y, m, d -> got(LocalDate.of(y, m + 1, d)) }, n.year, n.monthValue - 1, n.dayOfMonth).show()
}

@Composable
private fun Card(title: String, color: Color = C.Card, body: @Composable ColumnScope.() -> Unit) =
    ComicPanel(bg = color, dots = C.Ink.copy(alpha = 0.12f)) {
        Text(title, style = slab(22))
        Spacer(Modifier.height(8.dp))
        body()
    }

@Composable
fun Planner(page: String, r: Report?, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("planner", 0) }
    var json by remember { mutableStateOf(prefs.getString("data", "{}")!!) }
    val logs = remember { JSONObject(ctx.getSharedPreferences("log", 0).getString("data", "{}")!!).optJSONObject("days") ?: JSONObject() }
    val x = Data(JSONObject(json), logs, r)
    fun save() {
        x.root.put("start", "${x.start}")
        json = x.root.toString()
        prefs.edit().putString("data", json).apply()
    }
    var text by remember(page) { mutableStateOf("") }
    var target by remember { mutableStateOf("30") }
    var per by remember { mutableStateOf("1") }
    var habit by remember { mutableStateOf("Workout") }
    var slot by remember { mutableStateOf("AM") }
    var step by remember { mutableIntStateOf(0) }
    fun addTask(due: LocalDate) {
        if (text.isBlank()) return
        x.root.arr("tasks").put(JSONObject().put("t", text).put("due", "$due").put("done", "").put("slot", slot))
        text = ""; save()
    }

    val tasks: @Composable () -> Unit = {
        val late = x.late()
        if (late.isNotEmpty()) Card("Late (${late.size})", Color(0xFFFFB3B3)) {
            late.forEach { Text("• ${it.getString("t")}", style = ink(15)) }
            ComicButton("MOVE ALL TO TODAY") { late.forEach { it.put("due", "${x.today}") }; save() }
        }
        Card("Tasks", C.Sky) {
            x.open().filter { it !in late && it.getString("due") >= "${x.today}" }.sortedBy { it.getString("due") }.forEach { t ->
                Chip("⬜ ${t.getString("t")}  (${t.getString("due")})")
                ComicButton("DONE", C.Blue) { t.put("done", "${x.today}"); save() }
            }
            Input(text, "New task") { text = it }
            Row { listOf("AM", "PM", "NIGHT").forEach { s -> ComicButton(s, if (s == slot) C.Red else C.Blue) { slot = s } } }
            Row { ComicButton("TODAY") { addTask(x.today) }; ComicButton("PICK DAY", C.Purple) { pickDate(ctx, ::addTask) } }
        }
    }

    val day = x.day(x.today)
    when (page) {
        "Today" -> {
            val energy = day.optInt("energy", r?.recovery ?: 50)
            val line = if (energy >= 70) "Good day for the hard thing." else if (energy >= 40) "Steady pace, hero." else "Our hero needs a nap."
            Hero(line)
            Card("Energy  $energy%") {
                Canvas(Modifier.fillMaxWidth().height(44.dp)) {
                    val w = size.width / 21
                    repeat(20) { i ->
                        val bar = Path().apply {
                            moveTo(i * w + w * 0.6f, 0f); lineTo(i * w + w * 1.4f, 0f)
                            lineTo(i * w + w * 0.8f, size.height); lineTo(i * w, size.height); close()
                        }
                        drawPath(bar, if (i < energy / 5) C.Yellow else Color(0xFF3A4256))
                        drawPath(bar, C.Line, style = Stroke(4f))
                    }
                }
                Slider(energy / 100f, { day.put("energy", (it * 100).toInt()); save() })
                Text(line, style = ink(13))
            }
            Row {
                Tile("Sleep ${r?.sleepScore ?: "?"}", C.Red, -1.5f, Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Tile("Recovery ${r?.recovery ?: "?"}", C.Blue, 1.5f, Modifier.weight(1f))
            }
            val late = x.late()
            if (late.isNotEmpty()) Card("Late (${late.size})", Color(0xFFFFB3B3)) {
                late.forEach { Text("• ${it.getString("t")}", style = ink(15)) }
                ComicButton("MOVE ALL TO TODAY") { late.forEach { it.put("due", "${x.today}") }; save() }
            }
            Card("Today's missions") {
                val list = x.root.arr("tasks").objs()
                    .filter { it.optString("done") == "${x.today}" || (it.optString("done") == "" && it.getString("due") == "${x.today}") }
                    .sortedBy { listOf("AM", "PM", "NIGHT").indexOf(it.optString("slot")) }
                if (list.isEmpty()) Text("No missions yet. Add one in To-do.", style = ink(14))
                list.forEach { t ->
                    val ok = t.optString("done") != ""
                    Row(Modifier.fillMaxWidth().clickable { t.put("done", if (ok) "" else "${x.today}"); save() }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp).background(if (ok) C.Line else Color.White).border(2.dp, C.Line), contentAlignment = Alignment.Center) {
                            if (ok) Text("✓", color = Color.White)
                        }
                        Text(t.optString("slot"), Modifier.padding(start = 10.dp).width(70.dp), style = slab(15))
                        Text(t.getString("t"), style = ink(15).copy(textDecoration = if (ok) TextDecoration.LineThrough else null))
                    }
                    Box(Modifier.fillMaxWidth().height(2.dp).background(C.Line))
                }
            }
        }
        "Habits" -> {
            Card("Habits", C.Yellow) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Ring(x.pct(x.today), "Habits", C.Red)
                    Ring(day.optInt("water") * 100 / 8, "Water", C.Blue)
                    Ring(day.optInt("focus"), "Focus (100 min)", C.Purple)
                }
                Label("Habits done, last 7 days (%)")
                ComicBars(x.week().map { x.pct(it).toFloat() }, C.Mint, x.week().map { it.dayOfWeek.name.take(1) }, goal = 100f)
                Label("Week at a glance")
                x.habits.forEach { h ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(h, Modifier.weight(1f), style = ink(13, FontWeight.Bold))
                        x.week().forEach { d ->
                            Box(Modifier.padding(2.dp).size(20.dp).background(if (x.done(h, d)) C.Yellow else C.Card).border(2.dp, C.Line))
                        }
                    }
                }
            }
            x.habits.forEach { h ->
                val (s, pass) = x.streak(h)
                val ok = x.done(h, x.today)
                Card((if (ok) "✅ " else "⬜ ") + h, if (ok) C.Mint else C.Card) {
                    Text("🔥 $s day streak   🎟 $pass rest pass", style = ink(13, FontWeight.Bold))
                    when (h) {
                        "Water" -> {
                            val g = day.optInt("water")
                            Text("$g of 8 glasses, ${g * 0.25} L", style = ink(15))
                            ComicMeter(g * 100 / 8, C.Blue)
                            ComicButton("+ POUR A GLASS", C.Blue) { day.put("water", g + 1); save() }
                        }
                        "Focus" -> {
                            Text("${day.optInt("focus")} of 50 minutes", style = ink(15))
                            ComicButton("+ 25 MIN DONE", C.Purple) { day.put("focus", day.optInt("focus") + 25); save() }
                        }
                        "Journal" -> Input(day.optString("note"), "One line about today") { day.put("note", it); save() }
                        "Sleep by 11", "8000 steps" -> Text("Ticks itself from your watch", style = ink(12))
                        "Workout" -> Text("Ticks itself from your watch or log", style = ink(12))
                        else -> ComicButton(if (ok) "UNDO" else "DONE", C.Blue) { day.put(h, !ok); save() }
                    }
                }
            }
            Card("New habit") {
                Input(text, "Habit name") { text = it }
                ComicButton("ADD HABIT") { if (text.isNotBlank() && text !in x.habits) { x.root.arr("habits").put(text); text = ""; save() } }
            }
        }
        "Goals" -> {
            x.root.arr("goals").objs().forEachIndexed { i, g ->
                val since = LocalDate.parse(g.getString("since"))
                val n = (0L..ChronoUnit.DAYS.between(since, x.today)).count { x.done(g.getString("habit"), since.plusDays(it)) }
                val have = n * g.getInt("per")
                val pct = (have * 100 / g.getInt("target")).coerceAtMost(100)
                Card(g.getString("name"), C.Sky) {
                    Text("$pct%", style = slab(34))
                    ComicMeter(pct, C.Yellow)
                    Text("$have of ${g.getInt("target")}", style = ink(14, FontWeight.Bold))
                    Text("Counts from: ${g.getString("habit")}", style = ink(12))
                    ComicButton("REMOVE") { x.root.arr("goals").remove(i); save() }
                }
            }
            Card("New goal", C.Yellow) {
                Input(text, "Goal, e.g. Run 21 km") { text = it }
                Input(target, "Target number") { target = it }
                Input(per, "Each habit day adds") { per = it }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    x.habits.forEach { h -> ComicButton(h, if (h == habit) C.Red else C.Blue) { habit = h } }
                }
                ComicButton("ADD GOAL") {
                    val t = target.toIntOrNull() ?: 0
                    if (text.isNotBlank() && t > 0) {
                        x.root.arr("goals").put(JSONObject().put("name", text).put("habit", habit).put("target", t)
                            .put("per", per.toIntOrNull() ?: 1).put("since", "${x.today}"))
                        text = ""; save()
                    }
                }
            }
        }
        "To-do" -> {
            tasks()
            val soon = x.open().filter { it.getString("due") > "${x.today}" }.size
            Caption("$soon upcoming missions")
            Card("Add an exam", C.Yellow) {
                Input(text, "Subject") { text = it }
                ComicButton("PICK EXAM DATE") {
                    pickDate(ctx) { d ->
                        if (text.isNotBlank()) { x.root.arr("exams").put(JSONObject().put("name", text).put("date", "$d")); text = ""; save() }
                    }
                }
            }
            x.root.arr("exams").objs().withIndex().sortedBy { it.value.getString("date") }.forEach { (i, e) ->
                val left = ChronoUnit.DAYS.between(x.today, LocalDate.parse(e.getString("date")))
                Card(e.getString("name"), if (left in 0..3) Color(0xFFFFB3B3) else C.Sky) {
                    Text(if (left < 0) "Finished" else if (left == 0L) "TODAY. Go!" else "$left days left", style = ink(28, FontWeight.Black))
                    Text(e.getString("date"), style = ink(13))
                    ComicButton("REMOVE") { x.root.arr("exams").remove(i); save() }
                }
            }
            r?.lastNight?.let { Card("Sleep check") { Ring((it.minutes * 100 / 480).coerceAtMost(100), "of 8 hours last night", C.Purple) } }
        }
        "Vision" -> {
            val gone = x.today.dayOfYear * 100 / x.today.lengthOfYear()
            Hero("You are your greatest project.")
            Card("My vision", C.Yellow) { Input(x.root.optString("vision"), "I am building...") { x.root.put("vision", it); save() } }
            Card("${x.today.year}: $gone% gone") {
                (0 until 52).chunked(13).forEach { row ->
                    Row { row.forEach { w -> Box(Modifier.weight(1f).height(18.dp).padding(2.dp).background(if (w < x.today.dayOfYear / 7) C.Red else C.Card).border(1.dp, C.Line)) } }
                }
            }
            ComicButton("READ TODAY'S COMIC") { go("") }
            ComicButton("TRENDS + GRAPHS", C.Purple) { go("Trends") }
            Caption("Theme")
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                THEMES.forEach { t -> ComicButton(t.name, if (t == C.theme) C.Red else C.Blue) { C.pick(ctx, t) } }
            }
        }
        "Journal" -> {
            Card("Today's page", C.Sky) {
                Input(day.optString("note"), "What happened today?") { day.put("note", it); save() }
                DayPhoto(x.today)
            }
            val past = x.root.obj("days").keys().asSequence().toList()
                .filter { it < "${x.today}" }.sortedDescending()
                .map { it to x.day(LocalDate.parse(it)).optString("note") }
                .filter { it.second.isNotBlank() || photoFile(ctx, LocalDate.parse(it.first)).exists() }
            if (past.isNotEmpty()) Card("Past pages") {
                past.forEachIndexed { i, (date, note) ->
                    Text(date, style = ink(13, FontWeight.Bold))
                    if (note.isNotBlank()) Text(note, style = ink(15))
                    // Only the newest pages show pictures, to save memory. Older ones are in the calendar.
                    if (i < 14) DayPhoto(LocalDate.parse(date), editable = false)
                    Spacer(Modifier.height(10.dp))
                }
            }
            ComicButton("LOG WORKOUT / CAFFEINE / CALENDAR", C.Purple) { go("Log + calendar") }
            Text("Sunday review", style = slab(24))
            val names = listOf("Look back", "Put it into words", "Loose ends", "The week ahead", "Close")
            val habitsDone = x.week().sumOf { d -> x.habits.count { x.done(it, d) } }
            val tasksDone = x.root.arr("tasks").objs().count { it.optString("done") >= "${x.week().first()}" }
            val focus = x.week().sumOf { x.day(it).optInt("focus") }
            Card("${step + 1} of 5: ${names[step]}", C.Yellow) { ComicMeter((step + 1) * 20, C.Red) }
            when (step) {
                0, 4 -> Card(if (step == 0) "Your week" else "Week wrapped", C.Mint) {
                    Ring(habitsDone * 100 / (7 * x.habits.size), "habits kept", C.Red)
                    Text("$habitsDone habits completed\n$tasksDone tasks done\n$focus focus minutes", style = ink(16, FontWeight.Bold))
                }
                1 -> Card("What happened?") { Input(x.root.optString("review"), "This week...") { x.root.put("review", it); save() } }
                else -> tasks()
            }
            Row {
                if (step > 0) ComicButton("BACK", C.Blue) { step-- }
                ComicButton(if (step < 4) "NEXT" else "START AGAIN") { step = (step + 1) % 5 }
            }
        }
    }
}

@Composable
private fun Tile(text: String, color: Color, tilt: Float, modifier: Modifier) =
    ComicPanel(modifier, bg = color, rotate = tilt) { Text(text, style = slab(18, Color.White)) }

@Composable
private fun Hero(line: String) = Box(Modifier.fillMaxWidth().height(220.dp).border(3.dp, C.Line)) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color(0xFF2C5C9E))
        val moon = Offset(size.width * 0.77f, size.height * 0.35f)
        drawCircle(C.Line, size.height * 0.27f, moon + Offset(12f, 12f))
        drawCircle(Color(0xFFFFF2C2), size.height * 0.27f, moon)
        listOf(0.2f, 0.45f, 0.3f, 0.38f, 0.18f, 0.5f, 0.25f).forEachIndexed { i, h ->
            drawRect(Color(0xFF5A3A22), Offset(i * size.width / 7, size.height * (1 - h)), Size(size.width / 8, size.height * h))
        }
    }
    Text("CAPTAIN\nPULSE", Modifier.padding(start = 17.dp, top = 17.dp), style = slab(36, Color.Black))
    Text("CAPTAIN\nPULSE", Modifier.padding(start = 14.dp, top = 14.dp), style = slab(36, Color.White))
    Caption(line.uppercase(), Modifier.align(Alignment.BottomStart).padding(12.dp))
}

@Composable
fun TabBar(page: String, go: (String) -> Unit) =
    Row(Modifier.fillMaxWidth().background(Color.Black).navigationBarsPadding()) {
        PAGES.forEach {
            Box(Modifier.weight(1f).background(if (it == page) C.Yellow else Color.Black).clickable { go(it) }.padding(vertical = 14.dp),
                contentAlignment = Alignment.Center) {
                Text(it, style = slab(11, if (it == page) Color.Black else Color.White), maxLines = 1)
            }
        }
    }
