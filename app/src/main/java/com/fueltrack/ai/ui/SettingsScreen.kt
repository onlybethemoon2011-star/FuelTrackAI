package com.fueltrack.ai.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltrack.ai.AppViewModel
import com.fueltrack.ai.data.Goals
import com.fueltrack.ai.data.SettingsStore
import com.fueltrack.ai.fmtInt
import com.fueltrack.ai.parseNum
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val goals by vm.settings.goals.collectAsState()
    val apiKey by vm.settings.apiKey.collectAsState()
    val model by vm.settings.model.collectAsState()

    var cal by remember(goals) { mutableStateOf(goals.calories.toString()) }
    var pro by remember(goals) { mutableStateOf(goals.protein.toString()) }
    var carb by remember(goals) { mutableStateOf(goals.carbs.toString()) }
    var fat by remember(goals) { mutableStateOf(goals.fat.toString()) }
    var key by remember(apiKey) { mutableStateOf(apiKey) }
    var mdl by remember(model) { mutableStateOf(model) }
    var showKey by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var savedGoals by remember { mutableStateOf(false) }
    var savedAi by remember { mutableStateOf(false) }

    LaunchedEffect(savedGoals) { if (savedGoals) { delay(1800); savedGoals = false } }
    LaunchedEffect(savedAi) { if (savedAi) { delay(1800); savedAi = false } }

    val macroKcal = 4 * (parseNum(pro) ?: 0.0) + 4 * (parseNum(carb) ?: 0.0) + 9 * (parseNum(fat) ?: 0.0)
    val calGoal = parseNum(cal) ?: 0.0
    val mismatch = calGoal > 0 && macroKcal > 0 && abs(macroKcal - calGoal) / calGoal > 0.1

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineLarge, color = TextHi)

        Column(Modifier.fillMaxWidth().panel(28.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Daily goals", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextHi)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumField("Calories", cal, { cal = it }, Modifier.weight(1f), suffix = "kcal")
                NumField("Protein", pro, { pro = it }, Modifier.weight(1f), suffix = "g")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumField("Carbs", carb, { carb = it }, Modifier.weight(1f), suffix = "g")
                NumField("Fat", fat, { fat = it }, Modifier.weight(1f), suffix = "g")
            }
            Text(
                "Your macro goals add up to ${fmtInt(macroKcal)} kcal.",
                color = if (mismatch) Amber else TextDim, fontSize = 13.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        vm.settings.saveGoals(
                            Goals(
                                (parseNum(cal)?.roundToInt() ?: goals.calories).coerceAtLeast(1),
                                (parseNum(pro)?.roundToInt() ?: goals.protein).coerceAtLeast(1),
                                (parseNum(carb)?.roundToInt() ?: goals.carbs).coerceAtLeast(1),
                                (parseNum(fat)?.roundToInt() ?: goals.fat).coerceAtLeast(1)
                            )
                        )
                        savedGoals = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = OnGreen),
                    modifier = Modifier.height(50.dp)
                ) { Text("Save goals", fontWeight = FontWeight.Bold) }
                AnimatedVisibility(savedGoals) { Text("  Saved ✓", color = Green, fontWeight = FontWeight.SemiBold) }
            }
        }

        Column(Modifier.fillMaxWidth().panel(28.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("AI food scanner", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextHi)
            Text(
                "Photos are analyzed with Anthropic's Claude vision API. Paste your API key from console.anthropic.com. " +
                    "It is stored only on this phone.",
                color = TextDim, fontSize = 13.sp
            )
            OutlinedTextField(
                value = key, onValueChange = { key = it }, label = { Text("Anthropic API key") },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = { TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show", color = Green) } },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mdl, onValueChange = { mdl = it }, label = { Text("Model") },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Sonnet · balanced", mdl == "claude-sonnet-5-5", { mdl = "claude-sonnet-5-5" })
                Pill("Haiku · fastest", mdl == "claude-haiku-5-5", { mdl = "claude-haiku-5-5" })
                Pill("Opus · most accurate", mdl == "claude-opus-5-5", { mdl = "claude-opus-5-5" })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { vm.settings.saveAi(key, mdl); savedAi = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = OnGreen),
                    modifier = Modifier.height(50.dp)
                ) { Text("Save AI settings", fontWeight = FontWeight.Bold) }
                AnimatedVisibility(savedAi) { Text("  Saved ✓", color = Green, fontWeight = FontWeight.SemiBold) }
            }
        }

        Column(Modifier.fillMaxWidth().panel(28.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Your data", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextHi)
            Text(
                "Food entries and history live only in this app's storage on your phone. " +
                    "Tracking starts fresh each day at midnight while past days stay in History.",
                color = TextDim, fontSize = 13.sp
            )
            OutlinedButton(
                onClick = { confirmDelete = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Delete all food history", color = Coral, fontWeight = FontWeight.SemiBold) }
        }

        Text("FuelTrack AI 1.0 · default model ${SettingsStore.DEFAULT_MODEL}", color = TextDim, fontSize = 12.sp)
        Spacer(Modifier.size(24.dp))
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Surface2, titleContentColor = TextHi, textContentColor = TextDim,
            title = { Text("Delete all history?") },
            text = { Text("This removes every logged food from every day. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = { vm.clearAll(); confirmDelete = false }) { Text("Delete all", color = Coral) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = TextHi) }
            }
        )
    }
}
