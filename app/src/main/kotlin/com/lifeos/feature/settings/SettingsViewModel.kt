package com.lifeos.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.data.repository.SettingsStore
import com.lifeos.domain.PrayerConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(private val store: SettingsStore) : ViewModel() {
    val prayer = store.prayer.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val lightTheme = store.lightTheme.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun save(config: PrayerConfig) = viewModelScope.launch { store.savePrayer(config) }
    fun setLight(value: Boolean) = viewModelScope.launch { store.setLightTheme(value) }
}
