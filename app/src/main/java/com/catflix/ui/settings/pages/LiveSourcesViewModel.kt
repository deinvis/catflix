package com.catflix.ui.settings.pages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.catflix.data.live.GuideFormat
import com.catflix.data.live.LiveRepository
import com.catflix.data.live.LiveSourceKind
import com.catflix.data.live.LiveSourceProbe
import com.catflix.data.live.LiveSourceRepository
import com.catflix.data.live.LiveStatus
import com.catflix.data.local.LiveSourceEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Rascunho de uma fonte no editor.
 *
 * Enquanto o usuÃ¡rio digita, nada toca no banco: sÃ³ [LiveSourcesViewModel.save]
 * grava. Ã‰ o que permite testar a conexÃ£o antes de aceitar a fonte.
 */
data class LiveSourceDraft(
    val id: String? = null,
    val name: String = "",
    val kind: LiveSourceKind = LiveSourceKind.M3U,
    val catalogUrl: String = "",
    val tablesUrl: String = "",
    val playlistUrl: String = "",
    val guideUrl: String = "",
    val guideFormat: GuideFormat = GuideFormat.XMLTV
) {
    /** A fonte tem o mÃ­nimo para ser salva. */
    val canSave: Boolean
        get() = when (kind) {
            LiveSourceKind.SAIMO -> catalogUrl.isNotBlank()
            LiveSourceKind.M3U -> playlistUrl.isNotBlank() && guideUrl.isBlank()
            LiveSourceKind.GUIDE -> guideUrl.isNotBlank()
        }

    val isNew: Boolean get() = id == null

    companion object {
        fun from(entity: LiveSourceEntity) = LiveSourceDraft(
            id = entity.id,
            name = entity.name,
            kind = LiveSourceKind.fromStorage(entity.kind) ?: LiveSourceKind.M3U,
            catalogUrl = entity.catalogUrl.orEmpty(),
            tablesUrl = entity.tablesUrl.orEmpty(),
            playlistUrl = entity.playlistUrl.orEmpty(),
            guideUrl = entity.guideUrl.orEmpty(),
            guideFormat = GuideFormat.fromStorage(entity.guideFormat)
                ?: GuideFormat.infer(entity.guideUrl)
        )
    }
}

/** Resultado do botÃ£o "Testar". */
sealed interface SourceProbeState {
    data object Idle : SourceProbeState
    data object Running : SourceProbeState
    data class Done(val probe: LiveSourceProbe) : SourceProbeState
    data class Failed(val message: String) : SourceProbeState
}

class LiveSourcesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LiveSourceRepository.getInstance(application)
    private val importer = LiveRepository.getInstance(application)

    val sources: StateFlow<List<LiveSourceEntity>> = repository.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val status: StateFlow<LiveStatus> = importer.status

    init {
        viewModelScope.launch {
            repository.ensureDefaultSourcesExist()
        }
    }

    private val _probe = MutableStateFlow<SourceProbeState>(SourceProbeState.Idle)
    val probe: StateFlow<SourceProbeState> = _probe.asStateFlow()

    fun resetProbe() {
        _probe.value = SourceProbeState.Idle
    }

    fun test(draft: LiveSourceDraft) {
        if (!draft.canSave) {
            _probe.value = SourceProbeState.Failed("Preencha os campos desta fonte antes de testar")
            return
        }
        _probe.value = SourceProbeState.Running
        viewModelScope.launch {
            _probe.value = try {
                SourceProbeState.Done(
                    repository.probe(
                        kind = draft.kind,
                        catalogUrl = draft.catalogUrl,
                        tablesUrl = draft.tablesUrl,
                        playlistUrl = draft.playlistUrl,
                        guideUrl = draft.guideUrl,
                        guideFormat = draft.guideFormat
                    )
                )
            } catch (e: Exception) {
                SourceProbeState.Failed(e.message ?: "falha ao conectar")
            }
        }
    }

    fun save(draft: LiveSourceDraft, onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.save(
                id = draft.id,
                name = draft.name,
                kind = draft.kind,
                catalogUrl = draft.catalogUrl,
                tablesUrl = draft.tablesUrl,
                playlistUrl = draft.playlistUrl,
                guideUrl = draft.guideUrl,
                guideFormat = draft.guideFormat
            )
            onSaved()
            importer.refreshInBackground(force = true)
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnabled(id, enabled)
            importer.refreshInBackground(force = true)
        }
    }

    fun move(id: String, up: Boolean) {
        viewModelScope.launch { repository.move(id, up) }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            repository.delete(id)
            importer.refreshInBackground(force = true)
        }
    }

    fun refreshNow() = importer.refreshInBackground(force = true)
}
