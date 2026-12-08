package com.fueltrack.ai.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime

enum class Meal(val label: String, val emoji: String) {
    BREAKFAST("Breakfast", "🍳"),
    LUNCH("Lunch", "🥗"),
    DINNER("Dinner", "🍽️"),
    SNACK("Snacks", "🍪");

    companion object {
        fun fromKey(key: String): Meal = values().firstOrNull { it.name == key } ?: SNACK

        fun forNow(): Meal = when (LocalTime.now().hour) {
            in 4..10 -> BREAKFAST
            in 11..14 -> LUNCH
            in 17..21 -> DINNER
            else -> SNACK
        }
    }
}

@Entity(tableName = "food_entries", indices = [Index("epochDay")])
data class FoodEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val meal: String,
    val name: String,
    val grams: Double = 0.0,
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val source: String = "manual",
    val confidence: Double? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class DaySummary(
    val epochDay: Long,
    val itemCount: Int,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double
)

@Dao
interface FoodDao {
    @Query("SELECT * FROM food_entries WHERE epochDay = :day ORDER BY createdAt ASC, id ASC")
    fun observeDay(day: Long): Flow<List<FoodEntry>>

    @Query(
        "SELECT epochDay, COUNT(*) AS itemCount, SUM(calories) AS calories, SUM(protein) AS protein, " +
            "SUM(carbs) AS carbs, SUM(fat) AS fat FROM food_entries GROUP BY epochDay ORDER BY epochDay DESC"
    )
    fun observeDaySummaries(): Flow<List<DaySummary>>

    @Query(
        "SELECT * FROM food_entries WHERE id IN " +
            "(SELECT MAX(id) FROM food_entries GROUP BY LOWER(name)) ORDER BY createdAt DESC LIMIT 12"
    )
    fun observeRecent(): Flow<List<FoodEntry>>

    @Insert suspend fun insert(entry: FoodEntry): Long
    @Insert suspend fun insertAll(entries: List<FoodEntry>)
    @Update suspend fun update(entry: FoodEntry)
    @Delete suspend fun delete(entry: FoodEntry)
    @Query("DELETE FROM food_entries") suspend fun clearAll()
}

@Database(entities = [FoodEntry::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "fueltrack.db"
            ).build().also { instance = it }
        }
    }
}

data class Goals(val calories: Int = 2200, val protein: Int = 150, val carbs: Int = 240, val fat: Int = 70)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("fueltrack_settings", Context.MODE_PRIVATE)

    private val _goals = MutableStateFlow(
        Goals(
            prefs.getInt("g_cal", 2200), prefs.getInt("g_pro", 150),
            prefs.getInt("g_carb", 240), prefs.getInt("g_fat", 70)
        )
    )
    val goals: StateFlow<Goals> = _goals.asStateFlow()

    private val _apiKey = MutableStateFlow(prefs.getString("api_key", "") ?: "")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _model = MutableStateFlow(prefs.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL)
    val model: StateFlow<String> = _model.asStateFlow()

    fun saveGoals(g: Goals) {
        prefs.edit()
            .putInt("g_cal", g.calories).putInt("g_pro", g.protein)
            .putInt("g_carb", g.carbs).putInt("g_fat", g.fat).apply()
        _goals.value = g
    }

    fun saveAi(key: String, model: String) {
        val m = model.trim().ifEmpty { DEFAULT_MODEL }
        prefs.edit().putString("api_key", key.trim()).putString("model", m).apply()
        _apiKey.value = key.trim()
        _model.value = m
    }

    companion object {
        const val DEFAULT_MODEL = "claude-sonnet-5-5"
    }
}
