package com.yousef.wristcomic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

object C {
    val Ink = Color(0xFF111111)
    val Paper = Color(0xFFFFF4D6)
    val Yellow = Color(0xFFFFD60A)
    val Red = Color(0xFFE63946)
    val Blue = Color(0xFF2EA3F2)
    val Mint = Color(0xFF52D6A2)
    val Pink = Color(0xFFFF7EB6)
    val Purple = Color(0xFF8E6BFF)
    val Sky = Color(0xFFCFE8FF)
}

fun ink(size: Int, weight: FontWeight = FontWeight.Medium, italic: Boolean = false) = TextStyle(
    color = C.Ink,
    fontSize = size.sp,
    lineHeight = (size + 5).sp,
    fontWeight = weight,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
)

/** Halftone dots that fade away from the top-right corner. */
fun Modifier.halftone(color: Color?, stepDp: Float = 11f): Modifier =
    if (color == null) this else this.drawBehind {
        val s = stepDp.dp.toPx()
        val maxD = hypot(size.width, size.height)
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else s / 2
            while (x < size.width) {
                val dist = hypot(size.width - x, y)
                val rad = s * 0.32f * (1f - dist / maxD).coerceIn(0f, 1f)
                if (rad > 0.8f) drawCircle(color, rad, Offset(x, y))
                x += s
            }
            y += s / 2
            row++
        }
    }

@Composable
fun ComicPanel(
    modifier: Modifier = Modifier,
    bg: Color = C.Paper,
    dots: Color? = null,
    rotate: Float = 0f,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.padding(end = 7.dp, bottom = 7.dp).graphicsLayer { rotationZ = rotate }) {
        Box(Modifier.matchParentSize().offset(7.dp, 7.dp).background(C.Ink))
        Column(
            Modifier.fillMaxWidth().background(bg).halftone(dots).border(3.dp, C.Ink).padding(14.dp),
            content = content,
        )
    }
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier, bg: Color = C.Yellow) {
    Text(
        text,
        modifier.background(bg).border(2.dp, C.Ink).padding(horizontal = 8.dp, vertical = 5.dp),
        style = ink(13, FontWeight.Bold, italic = true),
    )
}

@Composable
fun Label(text: String) {
    Text(text.uppercase(), Modifier.padding(top = 10.dp, bottom = 4.dp), style = ink(12, FontWeight.Black))
}

@Composable
fun ChapterBanner(num: String, title: String, accent: Color) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.background(C.Ink).padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(num, style = TextStyle(color = accent, fontSize = 14.sp, fontWeight = FontWeight.Black))
        }
        Spacer(Modifier.width(8.dp))
        Text(title.uppercase(), style = ink(19, FontWeight.Black, italic = true))
    }
}

@Composable
fun Chip(text: String, bg: Color = Color.White) {
    Text(
        text,
        Modifier.background(bg).border(2.dp, C.Ink).padding(horizontal = 8.dp, vertical = 4.dp),
        style = ink(13, FontWeight.Bold),
    )
}

@Composable
fun Sfx(text: String, color: Color, size: TextUnit = 32.sp, rotate: Float = -5f, modifier: Modifier = Modifier) {
    Box(modifier.graphicsLayer { rotationZ = rotate }) {
        Text(
            text,
            style = TextStyle(
                fontSize = size, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
                color = C.Ink, drawStyle = Stroke(width = 14f, join = StrokeJoin.Round),
            ),
        )
        Text(
            text,
            style = TextStyle(
                fontSize = size, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = color,
            ),
        )
    }
}

@Composable
fun ComicButton(text: String, color: Color = C.Red, onClick: () -> Unit) {
    Box(Modifier.padding(end = 5.dp, bottom = 5.dp).clickable(onClick = onClick)) {
        Box(Modifier.matchParentSize().offset(5.dp, 5.dp).background(C.Ink))
        Text(
            text,
            Modifier.background(color).border(3.dp, C.Ink).padding(horizontal = 16.dp, vertical = 10.dp),
            style = TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black),
        )
    }
}

class BubbleShape(
    private val tailLeft: Boolean,
    private val radiusDp: Float = 16f,
    private val tailDp: Float = 14f,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = radiusDp * density.density
        val t = tailDp * density.density
        val body = size.height - t
        val box = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, body, CornerRadius(r, r))) }
        val x = if (tailLeft) size.width * 0.16f else size.width * 0.70f
        val tri = Path().apply {
            moveTo(x, body - 2f)
            lineTo(if (tailLeft) x - t * 0.6f else x + t * 1.6f, size.height)
            lineTo(x + t * 1.1f, body - 2f)
            close()
        }
        return Outline.Generic(Path.combine(PathOperation.Union, box, tri))
    }
}

@Composable
fun Bubble(
    text: String,
    modifier: Modifier = Modifier,
    bg: Color = Color.White,
    tailLeft: Boolean = true,
    rotate: Float = 0f,
) {
    val shape = BubbleShape(tailLeft)
    Text(
        text,
        modifier.graphicsLayer { rotationZ = rotate }
            .background(bg, shape)
            .border(3.dp, C.Ink, shape)
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
        style = ink(15, FontWeight.Bold),
    )
}

private fun starPath(c: Offset, rOut: Float, rIn: Float, n: Int): Path = Path().apply {
    for (i in 0 until n * 2) {
        val r = if (i % 2 == 0) rOut else rIn
        val a = Math.PI * i / n - Math.PI / 2
        val x = c.x + (r * cos(a)).toFloat()
        val y = c.y + (r * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
fun Starburst(text: String, sub: String, color: Color, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension / 2 - 10f
            drawPath(starPath(c + Offset(6f, 6f), r, r * 0.72f, 14), C.Ink)
            val p = starPath(c, r, r * 0.72f, 14)
            drawPath(p, color)
            drawPath(p, C.Ink, style = Stroke(width = 5f, join = StrokeJoin.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = ink(34, FontWeight.Black))
            Text(sub, style = ink(10, FontWeight.Black))
        }
    }
}

@Composable
fun ComicMeter(value: Int, color: Color, modifier: Modifier = Modifier) {
    val filled = (value / 10).coerceIn(0, 10)
    Row(
        modifier.fillMaxWidth().background(Color.White).border(3.dp, C.Ink).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        repeat(10) { i ->
            Box(
                Modifier.weight(1f).height(20.dp)
                    .background(if (i < filled) color else Color(0xFFE6E0CC))
                    .border(2.dp, C.Ink)
            )
        }
    }
}

@Composable
private fun DayLabels(labels: List<String>) {
    Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
        labels.forEach {
            Text(it, Modifier.weight(1f), style = ink(11, FontWeight.Bold), textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun ComicBars(
    values: List<Float?>,
    color: Color,
    labels: List<String>,
    goal: Float? = null,
    height: Dp = 100.dp,
) {
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(height).background(Color.White).border(3.dp, C.Ink)) {
            val vals = values.filterNotNull()
            if (vals.isEmpty()) return@Canvas
            val maxV = max(vals.max(), goal ?: 0f).coerceAtLeast(1f) * 1.1f
            val slot = size.width / values.size
            val bw = slot * 0.62f
            values.forEachIndexed { i, v ->
                if (v != null) {
                    val h = size.height * (v / maxV)
                    val x = i * slot + (slot - bw) / 2
                    val y = size.height - h
                    drawRect(C.Ink, Offset(x + 4f, y + 4f), Size(bw, h))
                    drawRect(color, Offset(x, y), Size(bw, h))
                    drawRect(C.Ink, Offset(x, y), Size(bw, h), style = Stroke(4f))
                }
            }
            if (goal != null) {
                val gy = size.height - size.height * (goal / maxV)
                drawLine(
                    C.Red, Offset(0f, gy), Offset(size.width, gy),
                    strokeWidth = 5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)),
                )
            }
        }
        DayLabels(labels)
    }
}

@Composable
fun ComicLine(
    values: List<Float?>,
    color: Color,
    unit: String,
    labels: List<String>,
    height: Dp = 100.dp,
) {
    val vals = values.filterNotNull()
    Column(Modifier.fillMaxWidth()) {
        if (vals.isNotEmpty()) {
            Text(
                "low ${vals.min().roundToInt()}$unit  •  high ${vals.max().roundToInt()}$unit",
                style = ink(12, FontWeight.Bold),
            )
        }
        Canvas(Modifier.fillMaxWidth().height(height).background(Color.White).border(3.dp, C.Ink)) {
            if (vals.isEmpty()) return@Canvas
            val lo = vals.min()
            val hi = vals.max()
            val span = (hi - lo).coerceAtLeast(2f)
            val pad = 18f
            val n = values.size
            fun px(i: Int) = pad + (size.width - 2 * pad) * (if (n == 1) 0.5f else i / (n - 1f))
            fun py(v: Float) = size.height - pad - (size.height - 2 * pad) * ((v - lo) / span)
            val path = Path()
            var started = false
            values.forEachIndexed { i, v ->
                if (v != null) {
                    if (!started) { path.moveTo(px(i), py(v)); started = true } else path.lineTo(px(i), py(v))
                }
            }
            translate(4f, 4f) {
                drawPath(path, C.Ink, style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawPath(path, color, style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            values.forEachIndexed { i, v ->
                if (v != null) {
                    drawCircle(C.Ink, 9f, Offset(px(i), py(v)))
                    drawCircle(Color.White, 5f, Offset(px(i), py(v)))
                }
            }
        }
        DayLabels(labels)
    }
}

@Composable
fun StageBar(s: Stages) {
    val parts = listOf(
        Triple("Deep", s.deep, Color(0xFF3D5AFE)),
        Triple("Light", s.light, Color(0xFF9EC9FF)),
        Triple("REM", s.rem, C.Pink),
        Triple("Awake", s.awake, C.Yellow),
    ).filter { it.second > 0 }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(28.dp).border(3.dp, C.Ink)) {
            parts.forEach { (_, m, col) ->
                Box(Modifier.weight(m.toFloat()).fillMaxHeight().background(col).border(1.dp, C.Ink))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            parts.forEach { (name, m, col) -> Chip("$name ${m / 60}h${m % 60}", col) }
        }
    }
}
