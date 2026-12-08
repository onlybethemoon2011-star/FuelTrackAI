package com.fueltrack.ai.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fueltrack.ai.AppViewModel
import com.fueltrack.ai.DraftItem
import com.fueltrack.ai.ScanPhase
import com.fueltrack.ai.ScanViewModel
import com.fueltrack.ai.data.Meal
import com.fueltrack.ai.fmtInt
import com.fueltrack.ai.fmtNum
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ScanScreen(
    app: AppViewModel,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaved: (String) -> Unit,
    vm: ScanViewModel = viewModel()
) {
    val context = LocalContext.current
    val apiKey by app.settings.apiKey.collectAsState()
    val model by app.settings.model.collectAsState()
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingUri
        if (ok && u != null) vm.onPhoto(Uri.parse(u), apiKey, model)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.onPhoto(uri, apiKey, model)
    }

    fun launchCamera() {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingUri = uri.toString()
        camera.launch(uri)
    }

    BackHandler(enabled = vm.phase != ScanPhase.Pick) { vm.reset() }

    AnimatedContent(
        targetState = vm.phase,
        transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
        label = "scanPhase",
        modifier = Modifier.fillMaxSize()
    ) { phase ->
        when (phase) {
            ScanPhase.Pick -> PickPane(
                vm = vm, hasKey = apiKey.isNotBlank(),
                onCamera = { launchCamera() },
                onGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onOpenSettings = onOpenSettings, onClose = onClose
            )
            ScanPhase.Analyzing -> AnalyzingPane(vm.bitmap) { vm.reset() }
            ScanPhase.Review -> ReviewPane(vm, app, apiKey, model, onClose, onSaved)
            is ScanPhase.Failed -> FailedPane(
                message = phase.message, canRetry = vm.bitmap != null,
                onRetry = { vm.retry(apiKey, model) }, onBack = { vm.reset() },
                onOpenSettings = onOpenSettings
            )
        }
    }
}

// ───────────────────────── Pick ─────────────────────────

@Composable
private fun PickPane(
    vm: ScanViewModel, hasKey: Boolean, onCamera: () -> Unit, onGallery: () -> Unit,
    onOpenSettings: () -> Unit, onClose: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close", tint = TextHi) }
                Spacer(Modifier.width(4.dp))
                Text("Scan your meal", style = MaterialTheme.typography.headlineMedium, color = TextHi)
            }
            Viewfinder(Modifier.fillMaxWidth().aspectRatio(1.15f))
            OutlinedTextField(
                value = vm.hint, onValueChange = { vm.hint = it },
                label = { Text("Add a note (optional)") },
                placeholder = { Text("e.g. grilled chicken, basmati rice", color = TextDim) },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Meal.values().forEach { m -> Pill("${m.emoji} ${m.label}", vm.meal == m, onClick = { vm.meal = m }) }
            }
            if (!hasKey) {
                Column(Modifier.fillMaxWidth().panel(22.dp, Amber.copy(alpha = 0.10f)).padding(16.dp)) {
                    Text("Add your API key to scan", fontWeight = FontWeight.Bold, color = TextHi)
                    Spacer(Modifier.size(4.dp))
                    Text("The scanner needs an Anthropic API key. You only set it up once.", color = TextDim, fontSize = 14.sp)
                    TextButton(onClick = onOpenSettings) { Text("Open Settings", color = Green, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCamera, enabled = hasKey, shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green, contentColor = OnGreen,
                    disabledContainerColor = Outline, disabledContentColor = TextDim
                ),
                modifier = Modifier.fillMaxWidth().height(60.dp)
            ) { Text("📷  Take photo", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
            OutlinedButton(
                onClick = onGallery, enabled = hasKey, shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) { Text("🖼  Choose from gallery", color = if (hasKey) TextHi else TextDim, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun Viewfinder(modifier: Modifier) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val a by pulse.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "alpha"
    )
    Box(modifier.panel(32.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(20.dp)) {
            val len = 36.dp.toPx()
            val sw = 4.dp.toPx()
            val c = Green.copy(alpha = a)
            val w = size.width
            val h = size.height
            fun seg(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(c, Offset(x1, y1), Offset(x2, y2), sw, StrokeCap.Round)
            seg(0f, 0f, len, 0f); seg(0f, 0f, 0f, len)
            seg(w, 0f, w - len, 0f); seg(w, 0f, w, len)
            seg(0f, h, len, h); seg(0f, h, 0f, h - len)
            seg(w, h, w - len, h); seg(w, h, w, h - len)
        }
        Column(Modifier.padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🍽️", fontSize = 52.sp)
            Spacer(Modifier.size(10.dp))
            Text("Photograph the whole plate", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextHi, textAlign = TextAlign.Center)
            Spacer(Modifier.size(6.dp))
            Text(
                "Shoot from above in good light. A fork or your hand in frame helps size the portion.",
                color = TextDim, fontSize = 14.sp, textAlign = TextAlign.Center
            )
        }
    }
}

// ───────────────────────── Analyzing ─────────────────────────

@Composable
private fun AnalyzingPane(bitmap: Bitmap?, onCancel: () -> Unit) {
    val steps = listOf("Identifying foods", "Estimating portions", "Calculating macros")
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2200)
            step = (step + 1) % steps.size
        }
    }
    val t = rememberInfiniteTransition(label = "scan")
    val y by t.animateFloat(
        initialValue = 0.05f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "line"
    )

    Box(Modifier.fillMaxSize().background(Surface1)) {
        if (bitmap != null) {
            val img = remember(bitmap) { bitmap.asImageBitmap() }
            Image(img, "Your meal photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Bg.copy(alpha = 0.92f)), startY = 900f)
            )
        )
        Canvas(Modifier.fillMaxSize()) {
            val yy = size.height * y
            val band = 180f
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Green.copy(alpha = 0.35f)), startY = yy - band, endY = yy),
                topLeft = Offset(0f, yy - band), size = Size(size.width, band)
            )
            drawLine(Green, Offset(0f, yy), Offset(size.width, yy), 4.dp.toPx())
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(Modifier.size(28.dp), color = Green, strokeWidth = 3.dp)
            AnimatedContent(targetState = step, label = "status") { s ->
                Text("${steps[s]}…", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextHi)
            }
            TextButton(onClick = onCancel) { Text("Cancel", color = TextDim, fontSize = 15.sp) }
        }
    }
}

// ───────────────────────── Failed ─────────────────────────

@Composable
private fun FailedPane(message: String, canRetry: Boolean, onRetry: () -> Unit, onBack: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("😕", fontSize = 52.sp)
        Spacer(Modifier.size(12.dp))
        Text("Couldn't analyze that photo", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TextHi, textAlign = TextAlign.Center)
        Spacer(Modifier.size(8.dp))
        Text(message, color = TextDim, fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.size(28.dp))
        if (canRetry) {
            Button(
                onClick = onRetry, shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = OnGreen),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) { Text("Try again", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            Spacer(Modifier.size(10.dp))
        }
        OutlinedButton(onClick = onBack, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Choose another photo", color = TextHi)
        }
        if (message.contains("Settings")) {
            TextButton(onClick = onOpenSettings) { Text("Open Settings", color = Green, fontWeight = FontWeight.Bold) }
        }
    }
}

// ───────────────────────── Review ─────────────────────────

@Composable
private fun ReviewPane(
    vm: ScanViewModel, app: AppViewModel, apiKey: String, model: String,
    onClose: () -> Unit, onSaved: (String) -> Unit
) {
    val valid = vm.items.filter { it.name.isNotBlank() && it.grams > 0 }
    val totalKcal = vm.items.sumOf { it.calories }
    val totalP = vm.items.sumOf { it.protein }
    val totalC = vm.items.sumOf { it.carbs }
    val totalF = vm.items.sumOf { it.fat }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "head") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Review and correct", style = MaterialTheme.typography.headlineMedium, color = TextHi, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.reset() }) { Text("Retake", color = Green, fontWeight = FontWeight.Bold) }
                }
            }
            vm.bitmap?.let { bmp ->
                item(key = "photo") {
                    val img = remember(bmp) { bmp.asImageBitmap() }
                    Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(28.dp))) {
                        Image(img, "Your meal photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        ConfidencePill(
                            vm.overallConfidence, "Overall",
                            Modifier.align(Alignment.BottomStart).padding(12.dp)
                                .background(Bg.copy(alpha = 0.8f), RoundedCornerShape(50))
                        )
                    }
                }
            }
            item(key = "disclaimer") {
                val shape = RoundedCornerShape(22.dp)
                Column(
                    Modifier.fillMaxWidth().background(Amber.copy(alpha = 0.08f), shape)
                        .border(1.dp, Amber.copy(alpha = 0.35f), shape).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("These are AI estimates, not measurements", fontWeight = FontWeight.Bold, color = Amber, fontSize = 15.sp)
                    Text(
                        "A photo can't show weight, oil or hidden ingredients, so portions are often off by 20–30%. " +
                            "Check each food and weight below and fix anything that looks wrong before you save.",
                        color = TextHi, fontSize = 14.sp
                    )
                    if (vm.summary.isNotBlank()) Text("Seen: ${vm.summary}", color = TextDim, fontSize = 13.sp)
                    if (vm.notes.isNotBlank()) Text("Assumptions: ${vm.notes}", color = TextDim, fontSize = 13.sp)
                }
            }
            item(key = "totals") {
                Row(
                    Modifier.fillMaxWidth().panel(24.dp).padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MacroStat("Calories", fmtInt(totalKcal), TextHi)
                    MacroStat("Protein", "${fmtInt(totalP)} g", ProteinColor)
                    MacroStat("Carbs", "${fmtInt(totalC)} g", CarbColor)
                    MacroStat("Fat", "${fmtInt(totalF)} g", FatColor)
                }
            }
            items(vm.items, key = { it.id }) { item ->
                ItemCard(
                    item = item,
                    onDelete = { vm.items.remove(item) },
                    onReestimate = { vm.reestimate(item, apiKey, model) }
                )
            }
            item(key = "add") {
                OutlinedButton(
                    onClick = { vm.addBlank() }, shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("+ Add a food the AI missed", color = Green, fontWeight = FontWeight.SemiBold) }
            }
        }

        Column(
            Modifier.fillMaxWidth().background(Surface1).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Meal.values().forEach { m -> Pill("${m.emoji} ${m.label}", vm.meal == m, onClick = { vm.meal = m }) }
            }
            Button(
                enabled = valid.isNotEmpty(),
                onClick = {
                    val entries = valid.map { it.toEntry(app.today.value, vm.meal) }
                    app.saveAll(entries)
                    onSaved("Saved ${entries.size} ${if (entries.size == 1) "item" else "items"} to ${vm.meal.label}")
                    onClose()
                },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green, contentColor = OnGreen,
                    disabledContainerColor = Outline, disabledContentColor = TextDim
                ),
                modifier = Modifier.fillMaxWidth().height(58.dp)
            ) {
                Text(
                    "Save ${valid.size} ${if (valid.size == 1) "item" else "items"} · ${fmtInt(valid.sumOf { it.calories })} kcal",
                    fontWeight = FontWeight.Bold, fontSize = 17.sp
                )
            }
        }
    }
}

@Composable
private fun MacroStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = color)
        Text(label, color = TextDim, fontSize = 12.sp)
    }
}

@Composable
private fun ConfidencePill(c: Double, prefix: String? = null, modifier: Modifier = Modifier) {
    val (label, color) = when {
        c >= 0.75 -> "High" to Green
        c >= 0.5 -> "Medium" to Amber
        else -> "Low" to Coral
    }
    Row(
        modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(
            (if (prefix != null) "$prefix: " else "") + "$label confidence · ${(c * 100).roundToInt()}%",
            color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(Surface2).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 24.sp, color = Green, fontWeight = FontWeight.Bold) }
}

@Composable
private fun ItemCard(item: DraftItem, onDelete: () -> Unit, onReestimate: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().panel(26.dp).padding(16.dp).animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = item.name, onValueChange = { item.name = it; item.error = null },
                label = { Text("Food") }, singleLine = true,
                shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDelete) { Icon(Icons.Default.Close, "Remove ${item.name}", tint = TextDim) }
        }

        item.confidence?.let { c ->
            ConfidencePill(c)
            if (item.note.isNotBlank()) Text(item.note, color = TextDim, fontSize = 12.sp)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepButton("−") { item.gramsText = fmtNum(max(0.0, item.grams - 10.0)) }
            OutlinedTextField(
                value = item.gramsText,
                onValueChange = { item.gramsText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                label = { Text("Portion") }, suffix = { Text("g") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp), colors = fieldColors(),
                modifier = Modifier.weight(1f)
            )
            StepButton("+") { item.gramsText = fmtNum(item.grams + 10.0) }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            MacroStat("Calories", fmtInt(item.calories), TextHi)
            MacroStat("Protein", "${fmtInt(item.protein)} g", ProteinColor)
            MacroStat("Carbs", "${fmtInt(item.carbs)} g", CarbColor)
            MacroStat("Fat", "${fmtInt(item.fat)} g", FatColor)
        }

        if (item.nameChanged) {
            Text("Changed the food? Re-estimate to update its nutrition.", color = TextDim, fontSize = 12.sp)
            Button(
                onClick = onReestimate, enabled = !item.busy, shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green.copy(alpha = 0.18f), contentColor = Green),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (item.busy) CircularProgressIndicator(Modifier.size(18.dp), color = Green, strokeWidth = 2.dp)
                else Text("✨ Re-estimate “${item.name.trim()}”", fontWeight = FontWeight.Bold)
            }
        }
        item.error?.let { Text(it, color = Coral, fontSize = 13.sp) }
    }
}
