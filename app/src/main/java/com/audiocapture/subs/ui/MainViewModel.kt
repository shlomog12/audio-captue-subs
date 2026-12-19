package com.audiocapture.subs.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.audiocapture.subs.history.HistoryEntry
import com.audiocapture.subs.history.HistoryRepository
import com.audiocapture.subs.language.Language
import com.audiocapture.subs.overlay.OverlayTheme
import com.audiocapture.subs.provider.TranscriptionProvider
import com.audiocapture.subs.settings.AppSettings
import com.audiocapture.subs.transcription.ErrorMessages
import com.audiocapture.subs.transcription.TranscriberFactory
import com.audiocapture.subs.transcription.TranscriptionException
import com.audiocapture.subs.update.UpdateCheckWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface ConnectionState {
    data object Unchecked : ConnectionState
    data object Testing : ConnectionState
    data object Connected : ConnectionState
    data class Failed(val message: String) : ConnectionState
}

/** Screen state for the whole app UI, persisted through [AppSettings]. */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settings = AppSettings(application)
    private val historyRepository = HistoryRepository(application)
    private var testJob: Job? = null

    var sourceLanguage by mutableStateOf(settings.sourceLanguage)
        private set
    var targetLanguage by mutableStateOf(settings.targetLanguage)
        private set

    var provider by mutableStateOf(settings.provider)
        private set
    var apiKey by mutableStateOf(settings.apiKey(provider))
        private set
    var model by mutableStateOf(settings.model(provider))
        private set
    var customBaseUrl by mutableStateOf(settings.customBaseUrl)
        private set
    var connection by mutableStateOf(storedConnectionState())
        private set

    var showOriginalText by mutableStateOf(settings.showOriginalText)
        private set
    var subtitleTextSizeSp by mutableStateOf(settings.subtitleTextSizeSp)
        private set
    var overlayTheme by mutableStateOf(settings.overlayTheme)
        private set
    var compactWhenQuiet by mutableStateOf(settings.compactWhenQuiet)
        private set
    var saveHistory by mutableStateOf(settings.saveHistory)
        private set

    var autoCheckUpdates by mutableStateOf(settings.autoCheckUpdates)
        private set

    var onboardingCompleted by mutableStateOf(settings.onboardingCompleted)
        private set
    var screenShareHintSeen by mutableStateOf(settings.screenShareHintSeen)
        private set

    var history by mutableStateOf<List<HistoryEntry>>(emptyList())
        private set

    val isProviderReady: Boolean
        get() = apiKey.isNotBlank() && model.isNotBlank() && (!provider.isCustom || customBaseUrl.isNotBlank())

    // region Languages

    fun updateSourceLanguage(language: Language) {
        sourceLanguage = language
        settings.sourceLanguage = language
    }

    fun updateTargetLanguage(language: Language) {
        targetLanguage = language
        settings.targetLanguage = language
    }

    fun swapLanguages() {
        if (sourceLanguage.isAuto) return
        val source = sourceLanguage
        updateSourceLanguage(targetLanguage)
        updateTargetLanguage(source)
    }

    // endregion

    // region Provider

    fun selectProvider(newProvider: TranscriptionProvider) {
        if (newProvider == provider) return
        testJob?.cancel()
        provider = newProvider
        settings.provider = newProvider
        apiKey = settings.apiKey(newProvider)
        model = settings.model(newProvider)
        connection = storedConnectionState()
    }

    fun updateApiKey(key: String) {
        apiKey = key.trim()
        settings.setApiKey(provider, apiKey)
        resetConnection()
    }

    fun updateModel(newModel: String) {
        model = newModel.trim()
        settings.setModel(provider, model)
        resetConnection()
    }

    fun updateCustomBaseUrl(url: String) {
        customBaseUrl = url.trim()
        settings.customBaseUrl = customBaseUrl
        resetConnection()
    }

    fun testConnection() {
        if (!isProviderReady) return
        testJob?.cancel()
        connection = ConnectionState.Testing
        testJob = viewModelScope.launch {
            connection = try {
                TranscriberFactory.testConnection(settings.config(), sourceLanguage)
                settings.verifiedProviderKey = settings.verificationToken()
                ConnectionState.Connected
            } catch (e: TranscriptionException) {
                ConnectionState.Failed(ErrorMessages.describe(getApplication(), e))
            }
        }
    }

    private fun resetConnection() {
        testJob?.cancel()
        settings.verifiedProviderKey = null
        connection = ConnectionState.Unchecked
    }

    private fun storedConnectionState(): ConnectionState =
        if (settings.verifiedProviderKey == settings.verificationToken()) ConnectionState.Connected
        else ConnectionState.Unchecked

    // endregion

    // region Appearance

    fun updateShowOriginalText(value: Boolean) {
        showOriginalText = value
        settings.showOriginalText = value
    }

    fun updateSubtitleTextSize(value: Float) {
        settings.subtitleTextSizeSp = value
        subtitleTextSizeSp = settings.subtitleTextSizeSp
    }

    fun updateOverlayTheme(value: OverlayTheme) {
        overlayTheme = value
        settings.overlayTheme = value
    }

    fun updateCompactWhenQuiet(value: Boolean) {
        compactWhenQuiet = value
        settings.compactWhenQuiet = value
    }

    fun updateSaveHistory(value: Boolean) {
        saveHistory = value
        settings.saveHistory = value
    }

    fun updateAutoCheckUpdates(value: Boolean) {
        autoCheckUpdates = value
        settings.autoCheckUpdates = value
        UpdateCheckWorker.schedule(getApplication(), value)
    }

    /** Settings the overlay may have changed (text size buttons) while the app was in the background. */
    fun refreshFromStorage() {
        subtitleTextSizeSp = settings.subtitleTextSizeSp
    }

    // endregion

    fun completeOnboarding() {
        onboardingCompleted = true
        settings.onboardingCompleted = true
    }

    fun markScreenShareHintSeen() {
        screenShareHintSeen = true
        settings.screenShareHintSeen = true
    }

    // region History

    fun loadHistory() {
        viewModelScope.launch { history = historyRepository.load() }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clear()
            history = emptyList()
        }
    }

    // endregion
}
