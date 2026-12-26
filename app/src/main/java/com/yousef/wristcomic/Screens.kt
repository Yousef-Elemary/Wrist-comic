package com.yousef.wristcomic

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ComicApp(onOpen: (String) -> Unit, vm: MainViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { vm.refresh() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    Box(Modifier.fillMaxSize().background(C.Paper).glow().halftone(C.Blue.copy(alpha = 0.16f), 16f)) {
        when (val s = state) {
            is UiState.Loading -> CenterPanel("INKING THE PANELS...", "Reading your wrist's diary. Please hold.", "WHOOSH!", null) {}
            is UiState.NoHealthConnect -> CenterPanel(
                if (s.needsUpdate) "HEALTH CONNECT NEEDS AN UPDATE" else "NO HEALTH CONNECT",
                "Our hero reads data through Health Connect. Install or update it, then come back.",
                "ERROR!", "OPEN PLAY STORE"
            ) {
                try {
                    ctx.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (e: Exception) { /* no Play Store */ }
            }
            is UiState.NeedsPermission -> CenterPanel(
                "OUR HERO HAS NO POWERS!",
                "Allow read access to sleep, heart rate, SpO2, steps and workouts. Data stays on this phone.",
                "BZZT!", "GRANT POWERS"
            ) { launcher.launch(HC.permissions) }
            is UiState.Failed -> CenterPanel(
                "PLOT HOLE", "Something broke: ${s.message}", "OOPS!", "TRY AGAIN"
            ) { vm.refresh() }
            is UiState.Ready -> ReadyScreen(
                s.report, s.allGranted, onOpen,
                onRefresh = { vm.refresh() },
                onGrant = { launcher.launch(HC.permissions) },
            )
        }
    }
}

/** Soft colour pools behind the see-through panels of Neon Glass. */
private fun Modifier.glow(): Modifier = if (C.theme.name != "Neon Glass") this else drawBehind {
    listOf(Triple(0.9f, 0.1f, C.Red), Triple(0.05f, 0.5f, Color(0xFF23F0FF)), Triple(0.85f, 0.9f, C.Purple)).forEach { (x, y, col) ->
        val at = Offset(size.width * x, size.height * y)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.7f), Color.Transparent), at, size.width * 0.7f), size.width * 0.7f, at)
    }
}

@Composable
fun CenterPanel(title: String, text: String, sfx: String, button: String?, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        ComicPanel(bg = C.Yellow, dots = C.Red.copy(alpha = 0.3f), rotate = -1f) {
            Sfx(sfx, C.Red, 30.sp)
            Spacer(Modifier.height(8.dp))
            Text(title, style = ink(22, FontWeight.Black))
            Spacer(Modifier.height(8.dp))
            Caption(text, bg = C.Card)
            if (button != null) {
                Spacer(Modifier.height(14.dp))
                ComicButton(button, C.Red, onClick)
            }
        }
    }
}

@Composable
fun ReadyScreen(r: Report, allGranted: Boolean, onOpen: (String) -> Unit, onRefresh: () -> Unit, onGrant: () -> Unit) {
    val seed = r.today.toEpochDay().toInt()
    val parts = mutableListOf<Pair<String, @Composable () -> Unit>>()
    fun part(name: String, body: @Composable () -> Unit) { parts.add(name to body) }
    part("Cover") { Cover(r, onRefresh) }
    if (!r.hasAnyData) part("No data") {
        ComicPanel(bg = C.Card) {
            Sfx("CRICKETS...", C.Blue, 28.sp)
            Caption("No data yet. Open the oraimo app, sync your watch, then hit NEXT ISSUE.")
        }
    } else {
        if (r.illness != Illness.NONE) part("Breaking news") { IllnessPanel(r) }
        part("Sleep") { SleepChapter(r, seed) }
        part("Recovery") { RecoveryChapter(r, seed) }
        part("Heart and lungs") { HeartChapter(r, seed) }
        part("Steps") { StepsChapter(r, seed) }
        part("Side quests") { SideQuests(r) }
        part("Coach") { CoachChapter(r) }
        part("Tension") { TensionChapter(r, seed) }
    }
    part("Sleep stages") { SequelChapter() }
    if (!allGranted) part("Permissions") {
        ComicPanel(bg = C.Card) {
            Caption("Some powers are still locked, so a few panels may be empty.")
            Spacer(Modifier.height(10.dp))
            ComicButton("GRANT MORE POWERS", C.Blue, onGrant)
        }
    }
    part("Fine print") { FinePrint() }

    val ctx = LocalContext.current
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    BackHandler(open) { open = false }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            items(parts.size) { parts[it].second() }
        }
        if (open) LazyColumn(Modifier.fillMaxSize().background(C.Paper), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Panel("In this comic") }
            items(parts.size) { i -> Panel(parts[i].first) { open = false; scope.launch { list.animateScrollToItem(i) } } }
            item { Panel("Extra pages") }
            items(PAGES.size) { i -> Panel(PAGES[i]) { onOpen(PAGES[i]) } }
            item { Panel("Themes") }
            items(THEMES.size) { i ->
                val t = THEMES[i]
                Panel(if (t == C.theme) "✓ ${t.name}" else t.name) { C.pick(ctx, t) }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            ComicButton(if (open) "CLOSE" else "MENU", C.Red) { open = !open }
        }
    }
}

@Composable
fun Cover(r: Report, onRefresh: () -> Unit) {
    val date = r.today.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault()))
    ComicPanel(bg = C.Yellow, dots = C.Red.copy(alpha = 0.35f), rotate = -1f) {
        Text("ISSUE #${r.today.dayOfYear}  •  $date", style = ink(12, FontWeight.Black))
        Spacer(Modifier.height(6.dp))
        Text("THE ADVENTURES OF", style = ink(16, FontWeight.Black, italic = true))
        Sfx("CAPTAIN PULSE!", C.Red, 38.sp)
        Text("(that's you. The watch is the narrator.)", style = ink(12, FontWeight.Medium, italic = true))
        Spacer(Modifier.height(8.dp))
        Text("⌚ 🫀 🫁 😴", fontSize = 40.sp)
        Spacer(Modifier.height(8.dp))
        Caption("Now with real data. Sarcasm not clinically approved.", bg = C.Card)
        Spacer(Modifier.height(12.dp))
        ComicButton("NEXT ISSUE ↻", C.Blue, onRefresh)
    }
}

@Composable
fun IllnessPanel(r: Report) {
    val diff = ((r.currentRhr ?: 0.0) - (r.baseRhr ?: 0.0)).toInt()
    val text = if (r.illness == Illness.WARN)
        "Resting HR is $diff bpm above your baseline AND overnight SpO2 dipped (${String.format(Locale.US, "%.1f", r.lastNight?.avgSpo2 ?: 0.0)}%). That combo can show up when the body is fighting something. Rest, fluids, and if you feel unwell or it lasts for days, see a doctor."
    else
        "Resting HR is $diff bpm above your baseline. Often it's poor sleep, caffeine, stress or a hard session. If it stays high for several days or you feel ill, get it checked."
    ComicPanel(bg = Color(0xFFFFB3B3), dots = C.Red.copy(alpha = 0.4f), rotate = 1f) {
        Sfx("BREAKING NEWS!", C.Red, 28.sp)
        Spacer(Modifier.height(6.dp))
        Caption(text, bg = C.Card)
        Spacer(Modifier.height(6.dp))
        Text("Trends, not a diagnosis.", style = ink(12, FontWeight.Bold, italic = true))
    }
}

@Composable
fun SleepChapter(r: Report, seed: Int) {
    val beat = Story.sleep(r, seed)
    val labels = r.days.map { it.date.dayOfWeek.name.take(1) }
    val n = r.lastNight
    ComicPanel(bg = C.Sky, dots = C.Blue.copy(alpha = 0.4f)) {
        ChapterBanner("CH.1", "The Night Shift", C.Yellow)
        Caption(beat.narration)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            Starburst(r.sleepScore?.toString() ?: "?", "SLEEP SCORE", C.Yellow, Modifier.size(130.dp))
            Spacer(Modifier.width(8.dp))
            Bubble(beat.bubble, Modifier.weight(1f).padding(top = 10.dp), tailLeft = true)
        }
        Sfx(beat.sfx, C.Red, 24.sp, rotate = 4f)
        if (n != null) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("💤 ${Story.dur(n.minutes)}")
                n.avgHr?.let { Chip("💓 ${it.toInt()} bpm") }
                n.avgSpo2?.let { Chip("🫁 ${it.toInt()}%") }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "In bed ${Story.fmt(n.start.toLocalTime())}  →  up ${Story.fmt(n.end.toLocalTime())}",
                style = ink(12, FontWeight.Bold)
            )
        }
        n?.stages?.let { st ->
            Spacer(Modifier.height(8.dp))
            StageBar(st)
            Spacer(Modifier.height(6.dp))
            Caption(Story.stages(st), bg = C.Card)
        }
        Label("Last 14 nights  (red dashes = 8h goal)")
        if (r.days.any { it.sleepMin != null })
            ComicBars(r.days.map { it.sleepMin?.toFloat() }, C.Blue, labels, goal = 480f)
        else Caption("No sleep sessions found yet.")
    }
}

@Composable
fun RecoveryChapter(r: Report, seed: Int) {
    val beat = Story.recovery(r, seed)
    val rec = r.recovery
    val color = when {
        rec == null -> C.Yellow
        rec >= 75 -> C.Mint
        rec >= 55 -> C.Yellow
        rec >= 35 -> Color(0xFFFFA94D)
        else -> C.Red
    }
    ComicPanel(bg = Color(0xFFD8F5E6), dots = C.Mint.copy(alpha = 0.5f), rotate = 0.6f) {
        ChapterBanner("CH.2", "Boss Fight: Recovery", C.Mint)
        Row(verticalAlignment = Alignment.Top) {
            Starburst(rec?.toString() ?: "?", "RECOVERY", color, Modifier.size(130.dp))
            Spacer(Modifier.width(8.dp))
            Bubble(beat.bubble, Modifier.weight(1f).padding(top = 10.dp), tailLeft = true)
        }
        Spacer(Modifier.height(8.dp))
        ComicMeter(rec ?: 0, color)
        Spacer(Modifier.height(8.dp))
        Caption(beat.narration)
        Sfx(beat.sfx, C.Red, 24.sp, rotate = -4f)
        Text(
            "Built from resting HR vs your own baseline, last night's sleep, and your recent load.",
            style = ink(11, FontWeight.Medium, italic = true)
        )
    }
}

@Composable
fun HeartChapter(r: Report, seed: Int) {
    val beat = Story.heart(r, seed)
    val labels = r.days.map { it.date.dayOfWeek.name.take(1) }
    ComicPanel(bg = Color(0xFFFFD9DE), dots = C.Red.copy(alpha = 0.3f)) {
        ChapterBanner("CH.3", "Heart & Lungs: The Duo", C.Pink)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🫀", fontSize = 56.sp)
            Spacer(Modifier.width(8.dp))
            Bubble(beat.bubble, Modifier.weight(1f), tailLeft = true)
        }
        Spacer(Modifier.height(8.dp))
        Caption(beat.narration)
        Sfx(beat.sfx, C.Red, 22.sp, rotate = 3f)
        Label("Resting heart rate")
        ComicLine(r.days.map { it.restingHr?.toFloat() }, C.Red, " bpm", labels)
        Label("Daily average heart rate")
        ComicLine(r.days.map { it.avgHr?.toFloat() }, C.Purple, " bpm", labels)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🫁", fontSize = 44.sp)
            Spacer(Modifier.width(8.dp))
            Caption(Story.spo2(r), Modifier.weight(1f), bg = C.Card)
        }
        Label("Overnight oxygen (SpO2)")
        ComicLine(r.days.map { it.spo2?.toFloat() }, C.Blue, "%", labels)
    }
}

@Composable
fun StepsChapter(r: Report, seed: Int) {
    val beat = Story.steps(r, seed)
    val labels = r.days.map { it.date.dayOfWeek.name.take(1) }
    ComicPanel(bg = Color(0xFFFFE9C7), dots = Color(0xFFFF9F1C).copy(alpha = 0.4f), rotate = -0.6f) {
        ChapterBanner("CH.4", "Footsteps vs The Chair", Color(0xFFFF9F1C))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (r.sedentary != null) "🪑" else "👟", fontSize = 52.sp)
            Spacer(Modifier.width(8.dp))
            Bubble(beat.bubble, Modifier.weight(1f), tailLeft = true)
        }
        Spacer(Modifier.height(8.dp))
        Caption(beat.narration)
        Sfx(beat.sfx, C.Red, 22.sp, rotate = 4f)
        Label("Steps  (red dashes = 8,000)")
        ComicBars(r.days.map { it.steps.toFloat() }, Color(0xFFFF9F1C), labels, goal = 8000f)
        if (r.days.any { it.workoutMin > 0 }) {
            Label("Workout minutes")
            ComicBars(r.days.map { it.workoutMin.toFloat() }, C.Purple, labels, height = 80.dp)
        }
    }
}

@Composable
fun SideQuests(r: Report) {
    ComicPanel(bg = Color(0xFFE9DEFF), dots = C.Purple.copy(alpha = 0.35f), rotate = 0.5f) {
        ChapterBanner("CH.5", "Side Quests", C.Purple)
        Story.sideQuests(r).forEach { q ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp).background(C.Card).border(2.dp, C.Line).padding(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(q.emoji, fontSize = 28.sp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(q.title.uppercase(), style = ink(13, FontWeight.Black))
                    Text(q.text, style = ink(13))
                }
            }
        }
    }
}

@Composable
fun CoachChapter(r: Report) {
    val (title, text) = Story.coach(r)
    val color = when (r.verdict) {
        Verdict.PUSH -> C.Mint
        Verdict.NORMAL -> C.Yellow
        Verdict.EASY -> Color(0xFFFFA94D)
        Verdict.REST -> C.Red
        Verdict.UNKNOWN -> C.Card
    }
    ComicPanel(bg = color.copy(alpha = 0.35f).compositeOver(C.Card), dots = C.Ink.copy(alpha = 0.18f)) {
        ChapterBanner("CH.6", "Coach's Orders", color)
        Sfx(title, C.Red, 34.sp, rotate = -3f)
        Spacer(Modifier.height(6.dp))
        Caption(text, bg = C.Card)
        Label("Tips tied to your numbers")
        Story.tips(r).forEach {
            Bubble(it, Modifier.fillMaxWidth().padding(bottom = 6.dp), tailLeft = false)
        }
    }
}

@Composable
fun FinePrint() {
    ComicPanel(bg = C.Card) {
        Text("THE FINE PRINT", style = ink(13, FontWeight.Black))
        Spacer(Modifier.height(4.dp))
        Text(
            "This app shows trends from a wrist sensor, not diagnoses. Wrist readings are approximate. " +
                "If your SpO2 stays low or your resting heart rate stays high over several days, or you feel unwell, " +
                "talk to a doctor. Data is read on-device through Health Connect (and, only if you switch it on, a reader that copies sleep-stage totals from the oraimo app's Sleep screen) and never leaves your phone. The tension meter is a rough guess, not a stress score.",
            style = ink(12)
        )
    }
}
