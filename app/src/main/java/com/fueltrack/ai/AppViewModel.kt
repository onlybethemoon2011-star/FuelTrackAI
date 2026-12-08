package com.fueltrack.ai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fueltrack.ai.data.AppDatabase
import com.fueltrack.ai.data.DaySummary
import com.fueltrack.ai.data.FoodEntry
import com.fueltrack.ai.data.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).foodDao()
    val settings = SettingsStore(app)

    private val _today = MutableStateFlow(LocalDate.now().toEpochDay())
    /** Epoch day of "today". Entries are keyed by day, so a new day starts empty at midnight. */
    val today: StateFlow<Long> = _today.asStateFlow()

    val summaries: StateFlow<List<DaySummary>> =
        dao.observeDaySummaries().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recent: StateFlow<List<FoodEntry>> =
        dao.observeRecent().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            while (true) {
                val now = LocalDateTime.now()
                val midnight = now.toLocalDate().plusDays(1).atStartOfDay()
                delay(Duration.between(now, midnight).toMillis() + 1000)
                refreshToday()
            }
        }
    }

    fun refreshToday() {
        _today.value = LocalDate.now().toEpochDay()
    }

    fun entriesFor(day: Long): Flow<List<FoodEntry>> = dao.observeDay(day)

    fun save(entry: FoodEntry) {
        viewModelScope.launch { if (entry.id == 0L) dao.insert(entry) else dao.update(entry) }
    }

    fun saveAll(entries: List<FoodEntry>) {
        viewModelScope.launch { dao.insertAll(entries) }
    }

    fun delete(entry: FoodEntry) {
        viewModelScope.launch { dao.delete(entry) }
    }

    fun restore(entry: FoodEntry) {
        viewModelScope.launch { dao.insert(entry) }
    }

    fun clearAll() {
        viewModelScope.launch { dao.clearAll() }
    }
}
