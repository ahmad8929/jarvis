package com.jarvis.app.briefing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.jarvis.app.di.BriefingDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class BriefingPreferences(
    val morningEnabled: Boolean = true,
    val morningHour: Int = 8,
    val morningMinute: Int = 0,
    val eveningEnabled: Boolean = true,
    val eveningHour: Int = 20,
    val eveningMinute: Int = 0,
    // Comma-separated ints: 1=Mon…7=Sun
    val enabledDaysRaw: String = "1,2,3,4,5,6,7"
) {
    val enabledDays: Set<Int> get() =
        enabledDaysRaw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
}

@Singleton
class BriefingPreferencesRepository @Inject constructor(
    @BriefingDataStore private val dataStore: DataStore<Preferences>
) {
    val preferences: Flow<BriefingPreferences> = dataStore.data.map { p ->
        BriefingPreferences(
            morningEnabled = p[K.MORNING_ENABLED] ?: true,
            morningHour    = p[K.MORNING_HOUR]    ?: 8,
            morningMinute  = p[K.MORNING_MINUTE]  ?: 0,
            eveningEnabled = p[K.EVENING_ENABLED] ?: true,
            eveningHour    = p[K.EVENING_HOUR]    ?: 20,
            eveningMinute  = p[K.EVENING_MINUTE]  ?: 0,
            enabledDaysRaw = p[K.ENABLED_DAYS]    ?: "1,2,3,4,5,6,7"
        )
    }

    suspend fun setMorningEnabled(v: Boolean)  { dataStore.edit { it[K.MORNING_ENABLED] = v } }
    suspend fun setMorningHour(v: Int)         { dataStore.edit { it[K.MORNING_HOUR]    = v } }
    suspend fun setMorningMinute(v: Int)       { dataStore.edit { it[K.MORNING_MINUTE]  = v } }
    suspend fun setEveningEnabled(v: Boolean)  { dataStore.edit { it[K.EVENING_ENABLED] = v } }
    suspend fun setEveningHour(v: Int)         { dataStore.edit { it[K.EVENING_HOUR]    = v } }
    suspend fun setEveningMinute(v: Int)       { dataStore.edit { it[K.EVENING_MINUTE]  = v } }
    suspend fun setEnabledDays(days: Set<Int>) { dataStore.edit { it[K.ENABLED_DAYS] = days.joinToString(",") } }

    private object K {
        val MORNING_ENABLED = booleanPreferencesKey("morning_enabled")
        val MORNING_HOUR    = intPreferencesKey("morning_hour")
        val MORNING_MINUTE  = intPreferencesKey("morning_minute")
        val EVENING_ENABLED = booleanPreferencesKey("evening_enabled")
        val EVENING_HOUR    = intPreferencesKey("evening_hour")
        val EVENING_MINUTE  = intPreferencesKey("evening_minute")
        val ENABLED_DAYS    = stringPreferencesKey("enabled_days")
    }
}
