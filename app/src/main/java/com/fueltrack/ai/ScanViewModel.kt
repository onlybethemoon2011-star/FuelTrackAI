package com.fueltrack.ai

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fueltrack.ai.ai.AiClient
import com.fueltrack.ai.ai.AiException
import com.fueltrack.ai.ai.AiItem
import com.fueltrack.ai.ai.ImageUtils
import com.fueltrack.ai.data.FoodEntry
import com.fueltrack.ai.data.Meal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface ScanPhase {
    data object Pick : ScanPhase
    data object Analyzing : ScanPhase
    data object Review : ScanPhase
    data class Failed(val message: String) : ScanPhase
}

/** One editable food row in the review screen. Macros are stored per gram so editing grams rescales them. */
class DraftItem(
    initName: String,
    initGrams: Double,
    initCalories: Double,
    initProtein: Double,
    initCarbs: Double,
    initFat: Double,
    initConfidence: Double?,
    initNote: String
) {
    val id: String = UUID.randomUUID().toString()
    var name by mutableStateOf(initName)
    var gramsText by mutableStateOf(fmtNum(initGrams))
    var estimatedName by mutableStateOf(initName)
    var kcalPerG by mutableDoubleStateOf(perGram(initCalories, initGrams))
    var proteinPerG by mutableDoubleStateOf(perGram(initProtein, initGrams))
    var carbsPerG by mutableDoubleStateOf(perGram(initCarbs, initGrams))
    var fatPerG by mutableDoubleStateOf(perGram(initFat, initGrams))
    var confidence by mutableStateOf(initConfidence)
    var note by mutableStateOf(initNote)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    val grams: Double get() = parseNum(gramsText) ?: 0.0
    val calories: Double get() = grams * kcalPerG
    val protein: Double get() = grams * proteinPerG
    val carbs: Double get() = grams * carbsPerG
    val fat: Double get() = grams * fatPerG

    val nameChanged: Boolean
        get() = name.trim().isNotEmpty() && !name.trim().equals(estimatedName.trim(), ignoreCase = true)

    fun applyEstimate(r: AiItem) {
        estimatedName = name.trim()
        kcalPerG = perGram(r.calories, r.grams)
        proteinPerG = perGram(r.protein, r.grams)
        carbsPerG = perGram(r.carbs, r.grams)
        fatPerG = perGram(r.fat, r.grams)
        confidence = r.confidence
        note = r.note
    }

    fun toEntry(day: Long, meal: Meal) = FoodEntry(
        epochDay = day,
        meal = meal.name,
        name = name.trim(),
        grams = r1(grams),
        calories = r1(calories),
        protein = r1(protein),
        carbs = r1(carbs),
        fat = r1(fat),
        source = if (confidence != null) "ai" else "manual",
        confidence = confidence
    )

    companion object {
        fun perGram(value: Double, grams: Double): Double = if (grams > 0) value / grams else 0.0
    }
}

class ScanViewModel(app: Application) : AndroidViewModel(app) {
    var phase: ScanPhase by mutableStateOf(ScanPhase.Pick)
    var bitmap: Bitmap? by mutableStateOf(null)
    var hint by mutableStateOf("")
    var meal by mutableStateOf(Meal.forNow())
    var summary by mutableStateOf("")
    var overallConfidence by mutableDoubleStateOf(0.0)
    var notes by mutableStateOf("")
    val items = mutableStateListOf<DraftItem>()

    private var jpegBase64: String? = null
    private var job: Job? = null

    private fun launchScan(block: suspend () -> Unit) {
        job?.cancel()
        phase = ScanPhase.Analyzing
        job = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                phase = ScanPhase.Failed(e.message ?: "Something went wrong.")
            } catch (e: Exception) {
                phase = ScanPhase.Failed("Something went wrong. Try again.")
            }
        }
    }

    fun onPhoto(uri: Uri, apiKey: String, model: String) = launchScan {
        val (bmp, b64) = withContext(Dispatchers.IO) {
            val b = ImageUtils.load(getApplication(), uri) ?: throw AiException("Couldn't read that image.")
            b to ImageUtils.toBase64Jpeg(b)
        }
        bitmap = bmp
        jpegBase64 = b64
        analyze(apiKey, model)
    }

    fun retry(apiKey: String, model: String) = launchScan {
        if (jpegBase64 == null) throw AiException("No photo to analyze. Choose a photo again.")
        analyze(apiKey, model)
    }

    private suspend fun analyze(apiKey: String, model: String) {
        val res = AiClient.analyzePhoto(apiKey, model, jpegBase64!!, hint.trim())
        if (!res.containsFood || res.items.isEmpty()) {
            throw AiException("No food found in that photo. Put the whole plate in frame with good light and try again.")
        }
        items.clear()
        res.items.forEach {
            items.add(DraftItem(it.name, it.grams, it.calories, it.protein, it.carbs, it.fat, it.confidence, it.note))
        }
        summary = res.summary
        overallConfidence = res.confidence
        notes = res.notes
        phase = ScanPhase.Review
    }

    fun reestimate(item: DraftItem, apiKey: String, model: String) {
        viewModelScope.launch {
            item.busy = true
            item.error = null
            try {
                val g = if (item.grams > 0) item.grams else 100.0
                item.applyEstimate(AiClient.estimateFood(apiKey, model, item.name.trim(), g))
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                item.error = e.message
            } catch (e: Exception) {
                item.error = "Couldn't estimate that. Try again."
            } finally {
                item.busy = false
            }
        }
    }

    fun addBlank() {
        items.add(DraftItem("", 100.0, 0.0, 0.0, 0.0, 0.0, null, ""))
    }

    fun reset() {
        job?.cancel()
        phase = ScanPhase.Pick
        bitmap = null
        jpegBase64 = null
        items.clear()
        summary = ""
        notes = ""
        overallConfidence = 0.0
    }
}
