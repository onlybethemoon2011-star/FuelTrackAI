package com.fueltrack.ai.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class AiException(message: String) : Exception(message)

data class AiItem(
    val name: String,
    val grams: Double,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val confidence: Double,
    val note: String
)

data class AiResult(
    val containsFood: Boolean,
    val summary: String,
    val confidence: Double,
    val notes: String,
    val items: List<AiItem>
)

/**
 * Vision client for the Anthropic Messages API (Claude).
 * Uses forced tool-calling so the model always returns structured JSON.
 * To switch providers later, only this file needs to change.
 */
object AiClient {
    private const val ENDPOINT = "https://api.anthropic.com/v1/messages"
    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private const val SYSTEM_PROMPT =
        "You are a careful nutrition analyst inside a calorie-tracking app. " +
            "Identify every distinct food and drink you can see and list each one as its own item " +
            "(for example grilled chicken and rice are two items, as is a side salad or a drink). " +
            "Recognise foods from all cuisines, including Middle Eastern dishes such as kabsa, mandi, shawarma, " +
            "falafel, hummus, manakish and dates. " +
            "Estimate each item's weight in grams as served (cooked weight for cooked foods), using visible cues: " +
            "plate or bowl size, cutlery, hands, packaging, food depth. " +
            "Use standard nutrition data (USDA-style) to compute calories, protein, carbohydrates and fat for that weight. " +
            "Include cooking oil, butter or sauces only when visible or very likely. " +
            "Calories must agree with the macros (4 kcal/g protein, 4 kcal/g carbs, 9 kcal/g fat) within about 10 percent. " +
            "Be honest about uncertainty: give lower confidence for mixed dishes, hidden ingredients or unclear portions. " +
            "Never invent items that are not visible. If the image contains no food or drink, set contains_food to false " +
            "and return an empty items list. Always answer by calling the report_nutrition tool."

    private val TOOL = JSONObject(
        """
        {
          "name": "report_nutrition",
          "description": "Report the nutrition estimate for the food in the image or description.",
          "input_schema": {
            "type": "object",
            "properties": {
              "contains_food": {"type": "boolean", "description": "False if there is no edible food or drink."},
              "summary": {"type": "string", "description": "One short sentence describing the meal."},
              "overall_confidence": {"type": "number", "description": "0 to 1 confidence in the whole estimate."},
              "notes": {"type": "string", "description": "Key assumptions: hidden oil or sauce, cooked vs raw, scale reference used."},
              "items": {
                "type": "array",
                "items": {
                  "type": "object",
                  "properties": {
                    "name": {"type": "string"},
                    "grams": {"type": "number", "description": "Estimated weight in grams as served."},
                    "calories": {"type": "number"},
                    "protein_g": {"type": "number"},
                    "carbs_g": {"type": "number"},
                    "fat_g": {"type": "number"},
                    "confidence": {"type": "number", "description": "0 to 1 confidence for this item."},
                    "reasoning": {"type": "string", "description": "Brief: how the portion was estimated."}
                  },
                  "required": ["name", "grams", "calories", "protein_g", "carbs_g", "fat_g", "confidence"]
                }
              }
            },
            "required": ["contains_food", "summary", "overall_confidence", "items"]
          }
        }
        """.trimIndent()
    )

    suspend fun analyzePhoto(apiKey: String, model: String, jpegBase64: String, hint: String): AiResult =
        withContext(Dispatchers.IO) {
            val prompt = buildString {
                append("Analyze this meal photo. List every food and drink separately, estimate grams and macros for each.")
                if (hint.isNotBlank()) append("\nThe user says about this meal: ").append(hint)
            }
            val content = JSONArray()
                .put(
                    JSONObject().put("type", "image").put(
                        "source",
                        JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", jpegBase64)
                    )
                )
                .put(JSONObject().put("type", "text").put("text", prompt))
            parse(call(apiKey, model, content))
        }

    /** Re-estimates one food by name and weight (used after the user corrects the name). */
    suspend fun estimateFood(apiKey: String, model: String, name: String, grams: Double): AiItem =
        withContext(Dispatchers.IO) {
            val g = String.format(Locale.US, "%.0f", grams)
            val prompt = "Estimate the nutrition of exactly $g g of \"$name\" as typically served " +
                "(cooked weight if it is cooked). Return a single item."
            val content = JSONArray().put(JSONObject().put("type", "text").put("text", prompt))
            val item = parse(call(apiKey, model, content)).items.firstOrNull()
                ?: throw AiException("Couldn't estimate that food. Try a more specific name.")
            val r = if (item.grams > 0) grams / item.grams else 1.0
            item.copy(
                name = name, grams = grams, calories = item.calories * r,
                protein = item.protein * r, carbs = item.carbs * r, fat = item.fat * r
            )
        }

    private fun call(apiKey: String, model: String, content: JSONArray): JSONObject {
        if (apiKey.isBlank()) throw AiException("Add your Anthropic API key in Settings first.")
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 2048)
            .put("system", SYSTEM_PROMPT)
            .put("tools", JSONArray().put(TOOL))
            .put("tool_choice", JSONObject().put("type", "tool").put("name", "report_nutrition"))
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))

        val request = Request.Builder()
            .url(ENDPOINT)
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody(JSON_TYPE))
            .build()

        val input: JSONObject = try {
            http.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw AiException(describeError(resp.code, text))
                val blocks = JSONObject(text).getJSONArray("content")
                var found: JSONObject? = null
                for (i in 0 until blocks.length()) {
                    val b = blocks.getJSONObject(i)
                    if (b.optString("type") == "tool_use") {
                        found = b.getJSONObject("input")
                        break
                    }
                }
                found ?: throw AiException("The AI didn't return a result. Try again.")
            }
        } catch (e: IOException) {
            throw AiException("Couldn't reach the AI service. Check your internet connection.")
        }
        return input
    }

    private fun parse(input: JSONObject): AiResult {
        val arr = input.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { parseItem(arr.getJSONObject(it)) }
        return AiResult(
            containsFood = input.optBoolean("contains_food", items.isNotEmpty()),
            summary = input.optString("summary", "").trim(),
            confidence = input.optDouble("overall_confidence", 0.5).coerceIn(0.0, 1.0),
            notes = input.optString("notes", "").trim(),
            items = items
        )
    }

    private fun parseItem(o: JSONObject): AiItem {
        val p = o.optDouble("protein_g", 0.0).coerceAtLeast(0.0)
        val c = o.optDouble("carbs_g", 0.0).coerceAtLeast(0.0)
        val f = o.optDouble("fat_g", 0.0).coerceAtLeast(0.0)
        var kcal = o.optDouble("calories", 0.0).coerceAtLeast(0.0)
        // Guard: if calories disagree strongly with the macros, trust the macros.
        val fromMacros = 4 * p + 4 * c + 9 * f
        if (fromMacros > 0 && (kcal == 0.0 || abs(kcal - fromMacros) / fromMacros > 0.2)) kcal = fromMacros
        return AiItem(
            name = o.optString("name", "Food").trim().ifEmpty { "Food" },
            grams = o.optDouble("grams", 0.0).coerceAtLeast(0.0),
            calories = kcal, protein = p, carbs = c, fat = f,
            confidence = o.optDouble("confidence", 0.5).coerceIn(0.0, 1.0),
            note = o.optString("reasoning", "").trim()
        )
    }

    private fun describeError(code: Int, body: String): String {
        val detail = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrNull()
        return when (code) {
            401 -> "The API key was rejected. Check it in Settings."
            403 -> "This API key can't use that model. Check the model name in Settings."
            404 -> "Model not found. Check the model name in Settings."
            413 -> "The photo is too large. Try a different photo."
            429 -> "Rate limit reached. Wait a moment and try again."
            503, 529 -> "The AI service is busy. Try again in a moment."
            else -> "AI request failed ($code)" + (detail?.let { ": $it" } ?: "")
        }
    }
}
