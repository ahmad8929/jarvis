package com.jarvis.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.app.briefing.BriefingPreferences
import com.jarvis.app.briefing.BriefingPreferencesRepository
import com.jarvis.app.briefing.BriefingScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BriefingSettingsViewModel @Inject constructor(
    private val repo: BriefingPreferencesRepository,
    private val scheduler: BriefingScheduler
) : ViewModel() {

    val preferences: StateFlow<BriefingPreferences> = repo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BriefingPreferences())

    fun setMorningEnabled(v: Boolean) = save { repo.setMorningEnabled(v) }
    fun setMorningHour(v: Int)        = save { repo.setMorningHour(v) }
    fun setMorningMinute(v: Int)      = save { repo.setMorningMinute(v) }
    fun setEveningEnabled(v: Boolean) = save { repo.setEveningEnabled(v) }
    fun setEveningHour(v: Int)        = save { repo.setEveningHour(v) }
    fun setEveningMinute(v: Int)      = save { repo.setEveningMinute(v) }
    fun setEnabledDays(days: Set<Int>) = save { repo.setEnabledDays(days) }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            val prefs = preferences.value
            scheduler.scheduleMorning(prefs)
            scheduler.scheduleEvening(prefs)
        }
    }
}
