package com.catflix.ui.settings.pages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.catflix.data.preferences.PreferencesRepository
import com.catflix.data.stremio.StremioSyncManager
import com.catflix.data.sync.MediaSyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IntegrationsSettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesRepository.getInstance(application)
    private val syncManager = MediaSyncManager.getInstance(application)
    private val stremioSync = StremioSyncManager.getInstance(application)

    private val _traktAccessToken = MutableStateFlow("")
    val traktAccessToken: StateFlow<String> = _traktAccessToken.asStateFlow()

    private val _traktUsername = MutableStateFlow("")
    val traktUsername: StateFlow<String> = _traktUsername.asStateFlow()

    private val _traktScrobbleEnabled = MutableStateFlow(false)
    val traktScrobbleEnabled: StateFlow<Boolean> = _traktScrobbleEnabled.asStateFlow()

    private val _traktSyncWatchlist = MutableStateFlow(true)
    val traktSyncWatchlist: StateFlow<Boolean> = _traktSyncWatchlist.asStateFlow()

    private val _traktSyncPlayback = MutableStateFlow(true)
    val traktSyncPlayback: StateFlow<Boolean> = _traktSyncPlayback.asStateFlow()

    private val _traktSyncHistory = MutableStateFlow(true)
    val traktSyncHistory: StateFlow<Boolean> = _traktSyncHistory.asStateFlow()

    private val _traktSyncLists = MutableStateFlow(true)
    val traktSyncLists: StateFlow<Boolean> = _traktSyncLists.asStateFlow()

    private val _simklAccessToken = MutableStateFlow("")
    val simklAccessToken: StateFlow<String> = _simklAccessToken.asStateFlow()

    private val _simklScrobbleEnabled = MutableStateFlow(false)
    val simklScrobbleEnabled: StateFlow<Boolean> = _simklScrobbleEnabled.asStateFlow()

    private val _simklSyncWatchlist = MutableStateFlow(true)
    val simklSyncWatchlist: StateFlow<Boolean> = _simklSyncWatchlist.asStateFlow()

    private val _simklSyncHistory = MutableStateFlow(true)
    val simklSyncHistory: StateFlow<Boolean> = _simklSyncHistory.asStateFlow()

    private val _lastSyncTimestamp = MutableStateFlow(0L)
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private val _traktLastSyncTimestamp = MutableStateFlow(0L)
    val traktLastSyncTimestamp: StateFlow<Long> = _traktLastSyncTimestamp.asStateFlow()

    private val _simklLastSyncTimestamp = MutableStateFlow(0L)
    val simklLastSyncTimestamp: StateFlow<Long> = _simklLastSyncTimestamp.asStateFlow()

    // ── Stremio (sincronização da coleção de addons) ─────────────────────────
    private val _stremioAuthKey = MutableStateFlow("")
    val stremioAuthKey: StateFlow<String> = _stremioAuthKey.asStateFlow()

    private val _stremioUserEmail = MutableStateFlow("")
    val stremioUserEmail: StateFlow<String> = _stremioUserEmail.asStateFlow()

    private val _stremioSyncEnabled = MutableStateFlow(true)
    val stremioSyncEnabled: StateFlow<Boolean> = _stremioSyncEnabled.asStateFlow()

    private val _stremioSyncAddons = MutableStateFlow(true)
    val stremioSyncAddons: StateFlow<Boolean> = _stremioSyncAddons.asStateFlow()

    private val _stremioSyncLibrary = MutableStateFlow(true)
    val stremioSyncLibrary: StateFlow<Boolean> = _stremioSyncLibrary.asStateFlow()

    private val _stremioSyncHistory = MutableStateFlow(true)
    val stremioSyncHistory: StateFlow<Boolean> = _stremioSyncHistory.asStateFlow()

    private val _simklItemCount = MutableStateFlow(0)
    val simklItemCount: StateFlow<Int> = _simklItemCount.asStateFlow()

    private val _traktItemCount = MutableStateFlow(0)
    val traktItemCount: StateFlow<Int> = _traktItemCount.asStateFlow()

    private val _stremioLastSyncTimestamp = MutableStateFlow(0L)
    val stremioLastSyncTimestamp: StateFlow<Long> = _stremioLastSyncTimestamp.asStateFlow()

    /** Biblioteca (MediaSyncManager) e addons (StremioSyncManager) somam o mesmo status. */
    val isStremioSyncing: StateFlow<Boolean> = combine(
        stremioSync.isSyncing,
        syncManager.isStremioSyncing
    ) { addons, library -> addons || library }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val stremioStatusMessage: StateFlow<String?> = combine(
        stremioSync.syncStatus,
        syncManager.stremioStatusMessage
    ) { addons, library -> library ?: addons }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val stremioSyncError: StateFlow<String?> = combine(
        stremioSync.syncError,
        syncManager.stremioSyncError
    ) { addons, library -> library ?: addons }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val stremioSyncedAddonCount: StateFlow<Int> = stremioSync.lastSyncedAddonCount

    val isSyncing: StateFlow<Boolean> = syncManager.isSyncing
    val isTraktSyncing: StateFlow<Boolean> = syncManager.isTraktSyncing
    val isSimklSyncing: StateFlow<Boolean> = syncManager.isSimklSyncing
    val syncStatusMessage: StateFlow<String?> = syncManager.syncStatusMessage
    val traktStatusMessage: StateFlow<String?> = syncManager.traktStatusMessage
    val simklStatusMessage: StateFlow<String?> = syncManager.simklStatusMessage
    val traktSyncError: StateFlow<String?> = syncManager.traktSyncError
    val simklSyncError: StateFlow<String?> = syncManager.simklSyncError

    init {
        viewModelScope.launch { prefs.traktAccessToken.collect { _traktAccessToken.value = it } }
        viewModelScope.launch { prefs.traktUsername.collect { _traktUsername.value = it } }
        viewModelScope.launch { prefs.traktScrobbleEnabled.collect { _traktScrobbleEnabled.value = it } }
        viewModelScope.launch { prefs.traktSyncWatchlist.collect { _traktSyncWatchlist.value = it } }
        viewModelScope.launch { prefs.traktSyncPlayback.collect { _traktSyncPlayback.value = it } }
        viewModelScope.launch { prefs.traktSyncHistory.collect { _traktSyncHistory.value = it } }
        viewModelScope.launch { prefs.traktSyncLists.collect { _traktSyncLists.value = it } }

        viewModelScope.launch { prefs.simklAccessToken.collect { _simklAccessToken.value = it } }
        viewModelScope.launch { prefs.simklScrobbleEnabled.collect { _simklScrobbleEnabled.value = it } }
        viewModelScope.launch { prefs.simklSyncWatchlist.collect { _simklSyncWatchlist.value = it } }
        viewModelScope.launch { prefs.simklSyncHistory.collect { _simklSyncHistory.value = it } }

        viewModelScope.launch { prefs.lastMediaSyncTimestamp.collect { _lastSyncTimestamp.value = it } }
        viewModelScope.launch { prefs.traktLastSyncTimestamp.collect { _traktLastSyncTimestamp.value = it } }
        viewModelScope.launch { prefs.simklLastSyncTimestamp.collect { _simklLastSyncTimestamp.value = it } }

        viewModelScope.launch { prefs.stremioAuthKey.collect { _stremioAuthKey.value = it } }
        viewModelScope.launch { prefs.stremioUserEmail.collect { _stremioUserEmail.value = it } }
        viewModelScope.launch { prefs.stremioSyncEnabled.collect { _stremioSyncEnabled.value = it } }
        viewModelScope.launch { prefs.stremioSyncAddons.collect { _stremioSyncAddons.value = it } }
        viewModelScope.launch { prefs.stremioSyncLibrary.collect { _stremioSyncLibrary.value = it } }
        viewModelScope.launch { prefs.stremioSyncHistory.collect { _stremioSyncHistory.value = it } }
        viewModelScope.launch { prefs.stremioLastSyncTimestamp.collect { _stremioLastSyncTimestamp.value = it } }

        viewModelScope.launch {
            try {
                val db = com.catflix.data.local.AppDatabase.getInstance(application)
                val watchlistDao = db.watchlistDao()
                val historyDao = db.playbackHistoryDao()
                val wlCount = watchlistDao.getAllWatchlist().size
                val histCount = historyDao.getAllHistory().size
                _simklItemCount.value = wlCount + histCount
                _traktItemCount.value = wlCount + histCount
            } catch (_: Exception) {}
        }
    }

    fun triggerSyncNow() {
        viewModelScope.launch {
            syncManager.syncAll(force = true)
        }
    }

    fun triggerTraktSyncNow() {
        viewModelScope.launch {
            syncManager.syncTraktNow()
        }
    }

    fun triggerSimklSyncNow() {
        viewModelScope.launch {
            syncManager.syncSimklNow()
        }
    }

    fun setTraktScrobble(enabled: Boolean) {
        _traktScrobbleEnabled.value = enabled
        viewModelScope.launch { prefs.setTraktScrobbleEnabled(enabled) }
    }

    fun setTraktSyncWatchlist(enabled: Boolean) {
        _traktSyncWatchlist.value = enabled
        viewModelScope.launch { prefs.setTraktSyncWatchlist(enabled) }
    }

    fun setTraktSyncPlayback(enabled: Boolean) {
        _traktSyncPlayback.value = enabled
        viewModelScope.launch { prefs.setTraktSyncPlayback(enabled) }
    }

    fun setTraktSyncHistory(enabled: Boolean) {
        _traktSyncHistory.value = enabled
        viewModelScope.launch { prefs.setTraktSyncHistory(enabled) }
    }

    fun setTraktSyncLists(enabled: Boolean) {
        _traktSyncLists.value = enabled
        viewModelScope.launch { prefs.setTraktSyncLists(enabled) }
    }

    fun setSimklScrobble(enabled: Boolean) {
        _simklScrobbleEnabled.value = enabled
        viewModelScope.launch { prefs.setSimklScrobbleEnabled(enabled) }
    }

    fun setSimklSyncWatchlist(enabled: Boolean) {
        _simklSyncWatchlist.value = enabled
        viewModelScope.launch { prefs.setSimklSyncWatchlist(enabled) }
    }

    fun setSimklSyncHistory(enabled: Boolean) {
        _simklSyncHistory.value = enabled
        viewModelScope.launch { prefs.setSimklSyncHistory(enabled) }
    }

    fun setTraktAuth(accessToken: String, refreshToken: String, username: String) {
        _traktAccessToken.value = accessToken
        _traktUsername.value = username
        _traktScrobbleEnabled.value = true
        viewModelScope.launch {
            prefs.setTraktAuth(accessToken, refreshToken, username)
            prefs.setTraktScrobbleEnabled(true)
            syncManager.syncTraktNow()
        }
    }

    fun setSimklAuth(token: String) {
        _simklAccessToken.value = token
        _simklScrobbleEnabled.value = true
        viewModelScope.launch {
            prefs.setSimklAuth(token)
            prefs.setSimklScrobbleEnabled(true)
            syncManager.syncSimklNow()
        }
    }

    fun disconnectTrakt() {
        syncManager.notifyTraktDisconnected()
        _traktAccessToken.value = ""
        _traktUsername.value = ""
        _traktScrobbleEnabled.value = false
        viewModelScope.launch {
            prefs.clearTraktAuth()
            prefs.setTraktScrobbleEnabled(false)
        }
    }

    // ── Stremio ──────────────────────────────────────────────────────────────
    fun connectStremio(email: String, password: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val result = stremioSync.login(email.trim(), password)
            if (result.isSuccess) {
                syncManager.syncStremioNow()
            }
            onResult(result.exceptionOrNull()?.message)
        }
    }

    fun triggerStremioSyncNow() {
        viewModelScope.launch {
            stremioSync.syncAll()
            syncManager.syncStremioNow()
        }
    }

    fun setStremioSyncEnabled(enabled: Boolean) {
        _stremioSyncEnabled.value = enabled
        viewModelScope.launch {
            prefs.setStremioSyncEnabled(enabled)
            if (enabled) {
                stremioSync.syncAll()
                syncManager.syncStremioNow()
            }
        }
    }

    fun setStremioSyncAddons(enabled: Boolean) {
        _stremioSyncAddons.value = enabled
        viewModelScope.launch { prefs.setStremioSyncAddons(enabled) }
    }

    fun setStremioSyncLibrary(enabled: Boolean) {
        _stremioSyncLibrary.value = enabled
        viewModelScope.launch { prefs.setStremioSyncLibrary(enabled) }
    }

    fun setStremioSyncHistory(enabled: Boolean) {
        _stremioSyncHistory.value = enabled
        viewModelScope.launch { prefs.setStremioSyncHistory(enabled) }
    }

    fun disconnectStremio() {
        _stremioAuthKey.value = ""
        _stremioUserEmail.value = ""
        viewModelScope.launch { stremioSync.logout() }
    }

    fun disconnectSimkl() {
        syncManager.notifySimklDisconnected()
        _simklAccessToken.value = ""
        _simklScrobbleEnabled.value = false
        viewModelScope.launch {
            prefs.clearSimklAuth()
            prefs.setSimklScrobbleEnabled(false)
        }
    }
}
