package com.yousef.wristcomic

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
private fun StepRow(done: Boolean, text: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (done) "✅" else "⬜", fontSize = 20.sp)
        Spacer(Modifier.width(8.dp))
        Text(text, style = ink(14, FontWeight.Bold))
    }
}

@Composable
fun TensionChapter(r: Report, seed: Int) {
    val beat = Story.tension(r, seed)
    val labels = r.days.map { it.date.dayOfWeek.name.take(1) }
    val x = r.tensionToday
    val color = when {
        x == null -> C.Yellow
        x < 25 -> C.Mint
        x < 55 -> C.Yellow
        x < 80 -> Color(0xFFFFA94D)
        else -> C.Red
    }
    ComicPanel(bg = Color(0xFFFFF0B3), dots = Color(0xFFFF9F1C).copy(alpha = 0.35f), rotate = 0.7f) {
        ChapterBanner("CH.7", "Bonus: Tension Meter (rough!)", Color(0xFFFF9F1C))
        Row(verticalAlignment = Alignment.Top) {
            Starburst(x?.toString() ?: "?", "TENSION*", color, Modifier.size(130.dp))
            Spacer(Modifier.width(8.dp))
            Bubble(beat.bubble, Modifier.weight(1f).padding(top = 10.dp), tailLeft = true)
        }
        Spacer(Modifier.height(8.dp))
        ComicMeter(x ?: 0, color)
        Spacer(Modifier.height(8.dp))
        Caption(beat.narration)
        Sfx(beat.sfx, C.Red, 22.sp, rotate = 3f)
        if (r.days.any { it.tension != null }) {
            Label("Tension, last 14 days")
            ComicLine(r.days.map { it.tension?.toFloat() }, Color(0xFFFF9F1C), "", labels)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "*Rough guess: your heart rate while awake and sitting still, vs your own sleeping baseline. " +
                "This watch has no HRV, so this is NOT a real stress score. Heat, food, caffeine, illness and posture all move it.",
            style = ink(11, FontWeight.Medium, italic = true)
        )
    }
}

@Composable
fun SequelChapter() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val enabled = remember(tick) { StageStore.serviceEnabled(ctx) }
    val pkg = remember(tick) { StageStore.savedPkg(ctx) }
    val last = remember(tick) { StageStore.lastCapture(ctx) }
    val debug = remember(tick) { StageStore.debug(ctx) }
    var showDebug by remember { mutableStateOf(false) }

    ComicPanel(bg = Color(0xFFDDE7FF), dots = C.Blue.copy(alpha = 0.35f), rotate = -0.5f) {
        ChapterBanner("CH.8", "The Sequel: Sleep Stages", C.Blue)
        Caption(
            "Optional. A reader that looks at the oraimo app's Sleep screen (only that app) and copies the stage totals. " +
                "Nothing leaves your phone.",
            bg = Color.White
        )
        Spacer(Modifier.height(10.dp))

        StepRow(enabled, "1. Allow the stage reader")
        ComicButton("OPEN ACCESSIBILITY", C.Blue) {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Find 'Wrist Comic stage reader' and switch it on. If the switch is greyed out: Settings > Apps > Wrist Comic > ⋮ > Allow restricted settings, then try again.",
            style = ink(11, FontWeight.Medium, italic = true)
        )

        Spacer(Modifier.height(10.dp))
        StepRow(pkg != null, "2. Find the oraimo app" + (pkg?.let { " ($it)" } ?: ""))
        ComicButton("FIND ORAIMO APP", C.Purple) {
            val d = StageStore.detect(ctx)
            if (d != null) {
                StageStore.setPkg(ctx, d.first)
                SleepStageService.instance?.applyFilter()
                tick++
            } else {
                Toast.makeText(ctx, "Couldn't find an app named oraimo", Toast.LENGTH_LONG).show()
            }
        }

        Spacer(Modifier.height(10.dp))
        StepRow(last != null, "3. Open its Sleep page")
        ComicButton("OPEN ORAIMO", C.Red) {
            val intent = pkg?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
            if (intent != null) ctx.startActivity(intent)
            else Toast.makeText(ctx, "Do step 2 first", Toast.LENGTH_SHORT).show()
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Open the Sleep page, wait 2 seconds, come back here. The next issue picks it up.",
            style = ink(11, FontWeight.Medium, italic = true)
        )

        Spacer(Modifier.height(10.dp))
        if (last != null) {
            val s = last.second
            Caption(
                "Last capture (${last.first}): deep ${s.deep}m, light ${s.light}m, REM ${s.rem}m, awake ${s.awake}m",
                bg = C.Mint
            )
        } else {
            Caption("Nothing captured yet.", bg = Color.White)
        }

        Spacer(Modifier.height(10.dp))
        ComicButton(if (showDebug) "HIDE WHAT IT SAW" else "WHAT DID IT SEE?", C.Ink) { showDebug = !showDebug }
        if (showDebug) {
            Spacer(Modifier.height(6.dp))
            val shown = debug.lines().take(40).joinToString("\n").ifBlank { "(nothing yet: the reader hasn't seen a Sleep screen)" }
            Text(
                shown,
                Modifier.fillMaxWidth().background(Color.White).border(2.dp, C.Ink).padding(8.dp),
                style = ink(10).copy(fontFamily = FontFamily.Monospace)
            )
        }
    }
}
