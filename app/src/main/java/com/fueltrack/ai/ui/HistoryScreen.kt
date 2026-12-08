package com.fueltrack.ai.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltrack.ai.AppViewModel
import com.fueltrack.ai.data.DaySummary
import com.fueltrack.ai.dayTitle
import com.fueltrack.ai.fmtInt
import java.time.LocalDate
import java.util.Locale
import kotlin.math.max

@Composable
fun HistoryScreen(vm: AppViewModel, onOpenDay: (Long) -> Unit) {
    val summaries by vm.summaries.collectAsState()
    val goals by vm.settings.goals.collectAsState()
    val today by vm.today.collectAsState()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            Column {
                Text("History", style = MaterialTheme.typography.headlineLarge, color = TextHi)
                Text("Every day you log is saved on this phone.", color = TextDim, fontSize = 14.sp)
            }
        }
        item(key = "chart") { WeekChart(summaries, goals.calories, today) }
        if (summaries.isEmpty()) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().panel(24.dp, Surface2).padding(18.dp)) {
                    Text("No days logged yet", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextHi)
                    Spacer(Modifier.size(4.dp))
                    Text("Add your first meal on the Today tab and it will show up here.", color = TextDim, fontSize = 14.sp)
                }
            }
        } else {
            items(summaries, key = { it.epochDay }) { s ->
                DayRow(s, goals.calories, today) { onOpenDay(s.epochDay) }
            }
        }
    }
}

@Composable
private fun WeekChart(summaries: List<DaySummary>, goal: Int, today: Long) {
    val started = rememberStarted()
    val grow by animateFloatAsState(if (started) 1f else 0f, tween(900, easing = FastOutSlowInEasing), label = "grow")
    val days = ((today - 6)..today).toList()
    val byDay = summaries.associateBy { it.epochDay }
    val values = days.map { (byDay[it]?.calories ?: 0.0).toFloat() }
    val logged = values.filter { it > 0f }

    Column(Modifier.fillMaxWidth().panel(28.dp).padding(18.dp)) {
        Text("Last 7 days", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextHi)
        Text(
            if (logged.isEmpty()) "No data yet" else "Average ${fmtInt(logged.average())} kcal on days you logged",
            color = TextDim, fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val maxV = max(goal * 1.25f, (values.maxOrNull() ?: 0f) * 1.1f)
            val slot = size.width / days.size
            val barW = slot * 0.56f
            values.forEachIndexed { i, v ->
                val h = if (v > 0f) max(size.height * (v / maxV) * grow, 6.dp.toPx()) else 4.dp.toPx()
                val color = when {
                    v <= 0f -> Outline
                    v > goal * 1.05f -> Coral
                    days[i] == today -> Green
                    else -> Green.copy(alpha = 0.55f)
                }
                drawRoundRect(
                    color,
                    topLeft = Offset(i * slot + (slot - barW) / 2f, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
            }
            val gy = size.height * (1f - goal / maxV)
            drawLine(
                TextDim.copy(alpha = 0.7f), Offset(0f, gy), Offset(size.width, gy), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                Text(
                    LocalDate.ofEpochDay(d).dayOfWeek
                        .getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH).take(1),
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                    color = if (d == today) Green else TextDim, fontSize = 12.sp
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Dashed line is your calorie goal", color = TextDim, fontSize = 11.sp)
    }
}

@Composable
private fun DayRow(s: DaySummary, goal: Int, today: Long, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().panel(22.dp).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(dayTitle(s.epochDay, today), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextHi)
            Spacer(Modifier.size(3.dp))
            MacroLine(s.protein, s.carbs, s.fat)
            Spacer(Modifier.size(2.dp))
            Text("${s.itemCount} ${if (s.itemCount == 1) "item" else "items"}", color = TextDim, fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                fmtInt(s.calories), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp,
                color = if (s.calories > goal * 1.05) Coral else TextHi
            )
            Text("kcal", color = TextDim, fontSize = 11.sp)
        }
    }
}
