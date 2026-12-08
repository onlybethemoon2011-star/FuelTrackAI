package com.fueltrack.ai.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltrack.ai.ai.AiException
import com.fueltrack.ai.ai.AiItem
import com.fueltrack.ai.data.FoodEntry
import com.fueltrack.ai.data.Meal
import com.fueltrack.ai.fmtNum
import com.fueltrack.ai.parseNum
import com.fueltrack.ai.r1
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class Base(val g: Double, val kcal: Double, val p: Double, val c: Double, val f: Double)

@Composable
fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, suffix: String? = null) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }) },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        shape = RoundedCornerShape(16.dp),
        colors = fieldColors(),
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntrySheet(
    initial: FoodEntry?,
    defaultMeal: Meal,
    day: Long,
    recent: List<FoodEntry>,
    onEstimate: suspend (String, Double) -> AiItem,
    onSave: (FoodEntry) -> Unit,
    onDelete: (FoodEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var meal by remember { mutableStateOf(initial?.let { Meal.fromKey(it.meal) } ?: defaultMeal) }
    var grams by remember { mutableStateOf(initial?.takeIf { it.grams > 0 }?.let { fmtNum(it.grams) } ?: "") }
    var kcal by remember { mutableStateOf(initial?.let { fmtNum(r1(it.calories)) } ?: "") }
    var protein by remember { mutableStateOf(initial?.let { fmtNum(r1(it.protein)) } ?: "") }
    var carbs by remember { mutableStateOf(initial?.let { fmtNum(r1(it.carbs)) } ?: "") }
    var fat by remember { mutableStateOf(initial?.let { fmtNum(r1(it.fat)) } ?: "") }
    var base by remember {
        mutableStateOf(initial?.takeIf { it.grams > 0 }?.let { Base(it.grams, it.calories, it.protein, it.carbs, it.fat) })
    }
    var scale by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    fun applyBase(b: Base, g: Double) {
        val r = if (b.g > 0) g / b.g else 1.0
        kcal = fmtNum(r1(b.kcal * r))
        protein = fmtNum(r1(b.p * r))
        carbs = fmtNum(r1(b.c * r))
        fat = fmtNum(r1(b.f * r))
    }

    fun onGrams(v: String) {
        grams = v
        val b = base
        val g = parseNum(v)
        if (b != null && scale && g != null && g > 0) applyBase(b, g)
    }

    val canSave = name.isNotBlank() &&
        (parseNum(kcal) != null || parseNum(protein) != null || parseNum(carbs) != null || parseNum(fat) != null)

    fun buildEntry(): FoodEntry {
        val p = parseNum(protein) ?: 0.0
        val c = parseNum(carbs) ?: 0.0
        val f = parseNum(fat) ?: 0.0
        val k = parseNum(kcal) ?: (4 * p + 4 * c + 9 * f)
        val baseEntry = initial ?: FoodEntry(epochDay = day, meal = meal.name, name = "")
        return baseEntry.copy(
            name = name.trim(), meal = meal.name, grams = parseNum(grams) ?: 0.0,
            calories = k, protein = p, carbs = c, fat = f
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface2,
        contentColor = TextHi
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 20.dp)
                .navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(if (initial == null) "Add food" else "Edit food", fontSize = 22.sp, fontWeight = FontWeight.Bold)

            if (initial == null && recent.isNotEmpty()) {
                Text("Recent", color = TextDim, fontSize = 13.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { r ->
                        Pill(r.name, false, onClick = {
                            name = r.name
                            grams = if (r.grams > 0) fmtNum(r.grams) else ""
                            kcal = fmtNum(r1(r.calories)); protein = fmtNum(r1(r.protein))
                            carbs = fmtNum(r1(r.carbs)); fat = fmtNum(r1(r.fat))
                            base = if (r.grams > 0) Base(r.grams, r.calories, r.protein, r.carbs, r.fat) else null
                            error = null
                        })
                    }
                }
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Meal.values().forEach { m -> Pill("${m.emoji} ${m.label}", meal == m, onClick = { meal = m }) }
            }

            OutlinedTextField(
                value = name, onValueChange = { name = it }, label = { Text("Food name") },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                NumField("Portion", grams, ::onGrams, Modifier.weight(1f), suffix = "g")
                OutlinedButton(
                    enabled = !busy && name.isNotBlank(),
                    onClick = {
                        error = null
                        busy = true
                        scope.launch {
                            try {
                                val g = parseNum(grams)?.takeIf { it > 0 } ?: 100.0
                                val r = onEstimate(name.trim(), g)
                                grams = fmtNum(g)
                                base = Base(g, r.calories, r.protein, r.carbs, r.fat)
                                applyBase(base!!, g)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: AiException) {
                                error = e.message
                            } catch (e: Exception) {
                                error = "Couldn't estimate that. Try again."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(56.dp).weight(1f)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Green, strokeWidth = 2.dp)
                    else Text("✨ Estimate with AI", color = Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            error?.let { Text(it, color = Coral, fontSize = 13.sp) }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumField("Calories", kcal, { kcal = it }, Modifier.weight(1f), suffix = "kcal")
                NumField("Protein", protein, { protein = it }, Modifier.weight(1f), suffix = "g")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumField("Carbs", carbs, { carbs = it }, Modifier.weight(1f), suffix = "g")
                NumField("Fat", fat, { fat = it }, Modifier.weight(1f), suffix = "g")
            }

            if (base != null) {
                Row(
                    Modifier.fillMaxWidth().clickable { scale = !scale },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Scale nutrition when portion changes", Modifier.weight(1f), color = TextDim, fontSize = 14.sp)
                    Switch(
                        checked = scale, onCheckedChange = { scale = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = Green, checkedThumbColor = OnGreen)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (initial != null) {
                    OutlinedButton(
                        onClick = { onDelete(initial); close() },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.height(56.dp).weight(1f)
                    ) { Text("Delete", color = Coral, fontWeight = FontWeight.SemiBold) }
                }
                Button(
                    enabled = canSave,
                    onClick = { onSave(buildEntry()); close() },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Green, contentColor = OnGreen,
                        disabledContainerColor = Outline, disabledContentColor = TextDim
                    ),
                    modifier = Modifier.height(56.dp).weight(if (initial != null) 2f else 1f)
                ) {
                    Text(if (initial == null) "Add to ${meal.label}" else "Save changes", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}
