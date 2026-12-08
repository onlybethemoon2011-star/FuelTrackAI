package com.fueltrack.ai.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltrack.ai.fmtInt

/** Rounded dark panel with a hairline border. */
fun Modifier.panel(radius: Dp = 24.dp, color: Color = Surface1): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.background(color, shape).border(1.dp, Outline, shape).clip(shape)
}

/** Returns false first, then true — used so rings and bars animate in when a screen opens. */
@Composable
fun rememberStarted(): Boolean {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    return started
}

@Composable
fun CalorieRing(consumed: Double, goal: Int, modifier: Modifier = Modifier) {
    val started = rememberStarted()
    val frac = if (goal > 0) (consumed / goal).toFloat() else 0f
    val progress by animateFloatAsState(
        if (started) frac.coerceIn(0f, 1f) else 0f, tween(1100, easing = FastOutSlowInEasing), label = "ring"
    )
    val shown by animateFloatAsState(
        if (started) consumed.toFloat() else 0f, tween(1100, easing = FastOutSlowInEasing), label = "kcal"
    )
    val color = if (consumed > goal) Coral else Green

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 16.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(
                Outline, 0f, 360f, false, topLeft = Offset(inset, inset), size = arc,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            if (progress > 0.001f) {
                drawArc(
                    color, -90f, 360f * progress, false, topLeft = Offset(inset, inset), size = arc,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(fmtInt(shown.toDouble()), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = TextHi)
            Text("of ${fmtInt(goal.toDouble())} kcal", fontSize = 12.sp, color = TextDim)
        }
    }
}

@Composable
fun MacroBar(label: String, value: Double, goal: Int, color: Color, modifier: Modifier = Modifier) {
    val started = rememberStarted()
    val target = if (goal > 0) (value / goal).toFloat().coerceIn(0f, 1f) else 0f
    val frac by animateFloatAsState(if (started) target else 0f, tween(900, easing = FastOutSlowInEasing), label = "macro")
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextHi)
            Text("${fmtInt(value)} / $goal g", fontSize = 12.sp, color = TextDim)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Outline)) {
            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
        }
    }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg by animateColorAsState(if (selected) Green else Surface2, label = "pillBg")
    val fg by animateColorAsState(if (selected) OnGreen else TextHi, label = "pillFg")
    Box(
        modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun MacroLine(p: Double, c: Double, f: Double, size: TextUnit = 12.sp) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = ProteinColor)) { append("P ${fmtInt(p)}") }
            append("   ")
            withStyle(SpanStyle(color = CarbColor)) { append("C ${fmtInt(c)}") }
            append("   ")
            withStyle(SpanStyle(color = FatColor)) { append("F ${fmtInt(f)}") }
        },
        fontSize = size
    )
}

@Composable
fun AiTag() {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(Green.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text("AI", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}
