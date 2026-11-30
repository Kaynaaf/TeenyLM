package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.SaguaroApplication
import com.example.data.local.ThemeRepository
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.ThemeSettings
import com.example.ui.theme.ThemeSource
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThemeViewModel(private val repo: ThemeRepository) : ViewModel() {

    val themeSettings: StateFlow<ThemeSettings> = repo.themeSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeSettings()
    )

    fun setThemeSource(source: ThemeSource) {
        viewModelScope.launch { repo.setThemeSource(source) }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch { repo.setAppearanceMode(mode) }
    }

    fun selectPreset(presetId: String) {
        viewModelScope.launch { repo.selectPreset(presetId) }
    }

    fun setCustomSeed(argb: Int) {
        viewModelScope.launch { repo.setCustomSeed(argb) }
    }

    fun refreshWallpaperColors() {
        repo.refreshWallpaperColors()
    }

    companion object {
        fun factory(app: SaguaroApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ThemeViewModel(app.themeRepository) as T
                }
            }
    }
}
