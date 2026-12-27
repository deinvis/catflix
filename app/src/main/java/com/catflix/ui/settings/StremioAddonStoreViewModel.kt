package com.catflix.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.catflix.core.addons.AddonRepository
import com.catflix.core.addons.DubbedAddonDetector
import com.catflix.core.addons.ManagedAddon
import com.catflix.data.stremio.StremioAddonStoreService
import com.catflix.data.stremio.StremioStoreAddon
import com.catflix.data.stremio.StremioSyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Estado da loja de addons Stremio embutida no Catflix.
 *
 * Combina uma lista curada (PT-BR, streams, legenda, anime) com o diretório público de
 * addons da comunidade e instala direto no AddonRepository.
 */
class StremioAddonStoreViewModel(application: Application) : AndroidViewModel(application) {

    private val storeService = StremioAddonStoreService.getInstance()
    private val addonRepository = AddonRepository.getInstance(application)
    private val stremioSync = StremioSyncManager.getInstance(application)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _category = MutableStateFlow("All")
    val category: StateFlow<String> = _category.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** Uploads de manifesto em andamento (set de URLs normalizadas). */
    private val _installingUrls = MutableStateFlow<Set<String>>(emptySet())
    val installingUrls: StateFlow<Set<String>> = _installingUrls.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val categories: List<String> = StremioAddonStoreService.categories

    /** Addons do carrossel de destaque (lista curada). */
    val featured: List<StremioStoreAddon> = storeService.featured

    /** URLs já instaladas, normalizadas. */
    val installedUrls: StateFlow<Set<String>> = addonRepository.uiState
        .map { state -> state.addons.map { AddonRepository.normalizeAddonUrl(it.manifestUrl) }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Addons instalados indexados pela URL normalizada, para a marca de dublado na loja. */
    val installedAddons: StateFlow<Map<String, ManagedAddon>> = addonRepository.uiState
        .map { state ->
            state.addons.associateBy { AddonRepository.normalizeAddonUrl(it.manifestUrl) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Detecção automática de dublado a partir do nome/descrição do addon da loja. */
    fun isDetectedDubbed(addon: StremioStoreAddon): Boolean =
        DubbedAddonDetector.detect(addon.name, addon.description)

    /** `null` volta a marca para o modo automático. */
    fun setDubbed(addon: StremioStoreAddon, dubbed: Boolean?) {
        viewModelScope.launch {
            addonRepository.setAddonDubbedPtBr(
                AddonRepository.normalizeAddonUrl(addon.manifestUrl),
                dubbed
            )
        }
    }

    init {
        viewModelScope.launch { addonRepository.initialize() }
        refresh()
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setCategory(value: String) {
        _category.value = value
    }

    fun clearMessage() {
        _message.value = null
    }

    /**
     * Busca o diretório remoto mantendo a lista curada como fallback quando offline.
     */
    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            val result = runCatching { storeService.getStoreAddons() }.getOrDefault(emptyList())
            if (result.isNotEmpty()) {
                _directory.value = result
            }
            _isLoading.value = false
        }
    }

    private val _directory = MutableStateFlow<List<StremioStoreAddon>>(emptyList())
    val directory: StateFlow<List<StremioStoreAddon>> = _directory.asStateFlow()

    /** Aplica busca + categoria sobre o diretório. */
    fun filter(query: String, category: String): List<StremioStoreAddon> {
        val q = query.trim().lowercase()
        return _directory.value.filter { addon ->
            val matchesQuery = q.isBlank() ||
                addon.name.lowercase().contains(q) ||
                addon.description.lowercase().contains(q) ||
                addon.types.any { it.lowercase().contains(q) }

            val matchesCategory = when (category) {
                "All" -> true
                "Streams" -> addon.category == "Streams" ||
                    addon.types.any { it.equals("movie", true) || it.equals("series", true) }
                "Subtitles" -> addon.category == "Subtitles" || addon.types.any { it.equals("subtitles", true) }
                "Catalogs" -> addon.category == "Catalogs"
                "PT-BR" -> addon.category == "PT-BR" ||
                    addon.name.contains("brasil", true) ||
                    addon.description.contains("dublad", true) ||
                    addon.description.contains("portugu", true)
                "Anime" -> addon.category == "Anime" || addon.types.any { it.equals("anime", true) }
                "Live TV" -> addon.category == "Live TV" ||
                    addon.types.any { it.equals("tv", true) || it.equals("channel", true) }
                else -> addon.category == category
            }

            matchesQuery && matchesCategory
        }
    }

    fun install(addon: StremioStoreAddon) {
        val url = AddonRepository.normalizeAddonUrl(addon.manifestUrl)
        if (_installingUrls.value.contains(url)) return

        viewModelScope.launch {
            _installingUrls.value = _installingUrls.value + url
            val result = addonRepository.installAddon(url)
            _installingUrls.value = _installingUrls.value - url

            if (result.isSuccess) {
                _message.value = "${addon.name} instalado"
                // Propaga a instalação para a conta Stremio, quando conectada.
                stremioSync.notifyLocalAddonsChanged()
            } else {
                _message.value = result.exceptionOrNull()?.message ?: "Falha ao instalar ${addon.name}"
            }
        }
    }

    fun uninstall(addon: StremioStoreAddon) {
        val url = AddonRepository.normalizeAddonUrl(addon.manifestUrl)
        viewModelScope.launch {
            addonRepository.removeAddon(url)
            _message.value = "${addon.name} removido"
            stremioSync.notifyLocalAddonsChanged()
        }
    }
}
