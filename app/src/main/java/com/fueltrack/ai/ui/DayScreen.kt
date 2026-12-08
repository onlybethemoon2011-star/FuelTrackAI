package com.fueltrack.ai.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltrack.ai.AppViewModel
import com.fueltrack.ai.ai.AiClient
import com.fueltrack.ai.data.FoodEntry
import com.fueltrack.ai.data.Meal
import com.fueltrack.ai.dayFull
import com.fueltrack.ai.dayTitle
import com.fueltrack.ai.fmtInt
import com.fueltrack.ai.fmtNum
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class EditorTarget(val entry: FoodEntry?, val meal: Meal)

@Composable
fun DayScreen(
    vm: AppViewModel,
    day: Long,
    isToday: Boolean,
    snackbar: SnackbarHostState,
    onBack: (() -> Unit)?
) {
    val entries by remember(day) { vm.entriesFor(day) }.collectAsState(initial = emptyList<FoodEntry>())
    val goals by vm.settings.goals.collectAsState()
    val recent by vm.recent.collectAsState()
    val today by vm.today.collectAsState()
    val scope = rememberCoroutineScope()
    var editor by remember { mutableStateOf<EditorTarget?>(null) }

    val kcal = entries.sumOf { it.calories }
    val protein = entries.sumOf { it.protein }
    val carbs = entries.sumOf { it.carbs }
    val fat = entries.sumOf { it.fat }
    val left = goals.calories - kcal.roundToInt()

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextHi)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Column {
                    Text(
                        if (isToday) "Today" else dayTitle(day, today),
                        style = MaterialTheme.typography.headlineLarge, color = TextHi
                    )
                    Text(dayFull(day), color = TextDim, fontSize = 14.sp)
                }
            }
        }

        item(key = "hero") {
            Column(Modifier.fillMaxWidth().panel(32.dp).padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CalorieRing(kcal, goals.calories, Modifier.size(150.dp))
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        MacroBar("Protein", protein, goals.protein, ProteinColor)
                        MacroBar("Carbs", carbs, goals.carbs, CarbColor)
                        MacroBar("Fat", fat, goals.fat, FatColor)
                    }
                }
                Spacer(Modifier.size(14.dp))
                Text(
                    if (left >= 0) "${fmtInt(left.toDouble())} kcal left" else "${fmtInt(-left.toDouble())} kcal over goal",
                    color = if (left >= 0) Green else Coral, fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                )
            }
        }

        if (isToday && entries.isEmpty()) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().panel(24.dp, Surface2).padding(18.dp)) {
                    Text("Your day starts here", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextHi)
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "Tap Scan food to photograph a meal, or use + on a meal below to add food yourself.",
                        color = TextDim, fontSize = 14.sp
                    )
                }
            }
        }

        items(Meal.values().toList(), key = { it.name }) { meal ->
            MealCard(
                meal = meal,
                foods = entries.filter { it.meal == meal.name },
                onAdd = { editor = EditorTarget(null, meal) },
                onEdit = { editor = EditorTarget(it, Meal.fromKey(it.meal)) }
            )
        }
    }

    editor?.let { target ->
        EntrySheet(
            initial = target.entry,
            defaultMeal = target.meal,
            day = day,
            recent = recent,
            onEstimate = { name, grams ->
                AiClient.estimateFood(vm.settings.apiKey.value, vm.settings.model.value, name, grams)
            },
            onSave = { vm.save(it) },
            onDelete = { entry ->
                vm.delete(entry)
                scope.launch {
                    val result = snackbar.showSnackbar(
                        "Deleted ${entry.name}", actionLabel = "Undo", duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) vm.restore(entry)
                }
            },
            onDismiss = { editor = null }
        )
    }
}

@Composable
private fun MealCard(meal: Meal, foods: List<FoodEntry>, onAdd: () -> Unit, onEdit: (FoodEntry) -> Unit) {
    Column(Modifier.fillMaxWidth().panel(24.dp).animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(meal.emoji, fontSize = 22.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(meal.label, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextHi)
                Text(
                    if (foods.isEmpty()) "Nothing logged" else "${fmtInt(foods.sumOf { it.calories })} kcal",
                    color = TextDim, fontSize = 13.sp
                )
            }
            IconButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = "Add food to ${meal.label}", tint = Green)
            }
        }
        foods.forEach { e ->
            HorizontalDivider(color = Outline)
            EntryRow(e) { onEdit(e) }
        }
    }
}

@Composable
private fun EntryRow(e: FoodEntry, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp,
                    fontWeight = FontWeight.Medium, color = TextHi, modifier = Modifier.weight(1f, fill = false)
                )
                if (e.source == "ai") {
                    Spacer(Modifier.width(6.dp))
                    AiTag()
                }
            }
            Spacer(Modifier.size(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (e.grams > 0) {
                    Text("${fmtNum(e.grams)} g", color = TextDim, fontSize = 12.sp)
                    Spacer(Modifier.width(10.dp))
                }
                MacroLine(e.protein, e.carbs, e.fat)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(fmtInt(e.calories), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextHi)
            Text("kcal", color = TextDim, fontSize = 11.sp)
        }
    }
}
