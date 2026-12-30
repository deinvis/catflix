package com.catflix.core.addons

import android.content.Context
import com.catflix.core.js.network.httpRequestRaw
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class AddonRepository private constructor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val mutex = Mutex()

    private val addonsDir: File
        get() = File(context.filesDir, "addons").apply { if (!exists()) mkdirs() }

    private val addonsFile: File
        get() = File(addonsDir, "addons.json")

    private val _uiState = MutableStateFlow(AddonsUiState())
    val uiState: StateFlow<AddonsUiState> = _uiState.asStateFlow()

    @Volatile
    private var beforeReadRefresh: (suspend () -> Unit)? = null
    @Volatile
    private var lastBeforeReadAtMs: Long = 0L

    /** Hook opcional (app) para atualizar coleção remota antes de usar addons. */
    fun setBeforeReadRefresh(handler: (suspend () -> Unit)?) {
        beforeReadRefresh = handler
    }

    /**
     * Atualiza a coleção antes da leitura de streams (throttled).
     * Falha silenciosa para não bloquear reprodução.
     */
    suspend fun ensureFreshForStreamRead(minIntervalMs: Long = 60_000L) {
        val handler = beforeReadRefresh ?: return
        val now = System.currentTimeMillis()
        val shouldRun = synchronized(this) {
            if (now - lastBeforeReadAtMs < minIntervalMs) {
                false
            } else {
                lastBeforeReadAtMs = now
                true
            }
        }
        if (!shouldRun) return
        runCatching { handler() }
    }

    private var initialized = false

    suspend fun initialize() = withContext(Dispatchers.IO) {
        if (initialized) return@withContext
        mutex.withLock {
            loadFromDisk()
            initialized = true
        }
    }

    private fun loadFromDisk() {
        val fileExists = addonsFile.exists()
        val saved = if (fileExists) {
            runCatching {
                json.decodeFromString<List<ManagedAddon>>(addonsFile.readText())
            }.getOrNull()?.map { DubbedAddonDetector.withDetection(it) }
        } else null

        // Mantém apenas os addons padrão do Euthopiar em instalação nova.
        // Não reimporta nada automaticamente em upgrades para evitar corromper
        // a coleção do Stremio com addons quebrados/legados.
        val initial = if (saved == null) defaultAddons() else saved

        _uiState.value = AddonsUiState(addons = initial)
        if (!fileExists) {
            persist()
        }

        // Refresh manifests for any enabled addons in background
        initial.filter { it.enabled }.forEach { addon ->
            scope.launch {
                refreshAddonInternal(addon.manifestUrl)
            }
        }
    }

    private fun persist() {
        runCatching {
            addonsFile.writeText(json.encodeToString(_uiState.value.addons))
        }
    }

    suspend fun installAddon(rawUrl: String): Result<ManagedAddon> = withContext(Dispatchers.IO) {
        val manifestUrl = normalizeAddonUrl(rawUrl)

        runCatching {
            val response = httpRequestRaw("GET", manifestUrl, emptyMap(), "", followRedirects = true)
            if (response.status !in 200..299 || response.body.isBlank()) {
                error("Failed to fetch addon manifest: HTTP ${response.status}")
            }

            val manifest = AddonManifestParser.parse(manifestUrl, response.body)
            val managed = DubbedAddonDetector.withDetection(
                ManagedAddon(
                    manifestUrl = manifestUrl,
                    manifest = manifest,
                    userSetName = manifest.name,
                    enabled = true
                )
            )

            mutex.withLock {
                _uiState.update { state ->
                    val existingIndex = state.addons.indexOfFirst {
                        (manifest.id.isNotBlank() && it.manifest?.id == manifest.id) ||
                        it.manifestUrl == manifestUrl
                    }
                    if (existingIndex >= 0) {
                        val updatedList = state.addons.toMutableList()
                        val old = updatedList[existingIndex]
                        val preservedUserSetName = if (!old.userSetName.isNullOrBlank() && old.userSetName != old.manifest?.name) {
                            old.userSetName
                        } else {
                            manifest.name
                        }
                        updatedList[existingIndex] = managed.copy(
                            userSetName = preservedUserSetName,
                            enabled = old.enabled,
                            dubbedPtBrOverride = old.dubbedPtBrOverride
                        )
                        state.copy(addons = updatedList)
                    } else {
                        state.copy(addons = state.addons + managed)
                    }
                }
                persist()
            }
            managed
        }
    }

    suspend fun removeAddon(manifestUrl: String) = withContext(Dispatchers.IO) {
        val norm = normalizeAddonUrl(manifestUrl)
        mutex.withLock {
            _uiState.update { state ->
                state.copy(addons = state.addons.filterNot { it.manifestUrl == manifestUrl || it.manifestUrl == norm })
            }
            persist()
        }
    }

    suspend fun toggleAddon(manifestUrl: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val norm = normalizeAddonUrl(manifestUrl)
        mutex.withLock {
            _uiState.update { state ->
                state.copy(
                    addons = state.addons.map {
                        if (it.manifestUrl == manifestUrl || it.manifestUrl == norm) it.copy(enabled = enabled) else it
                    }
                )
            }
            persist()
        }
    }

    /**
     * Marca manualmente o addon como fornecedor de conteúdo dublado PT-BR.
     * `null` restaura o modo automático (detecção pelo manifesto).
     */
    suspend fun setAddonDubbedPtBr(manifestUrl: String, dubbed: Boolean?) = withContext(Dispatchers.IO) {
        val norm = normalizeAddonUrl(manifestUrl)
        mutex.withLock {
            _uiState.update { state ->
                state.copy(
                    addons = state.addons.map {
                        if (it.manifestUrl == manifestUrl || it.manifestUrl == norm) {
                            it.copy(dubbedPtBrOverride = dubbed)
                        } else it
                    }
                )
            }
            persist()
        }
    }

    /**
     * Nomes/ids dos addons marcados como dublados PT-BR, para o player priorizar essas fontes.
     */
    fun dubbedAddonKeys(): Set<String> =
        _uiState.value.addons
            .filter { it.enabled && it.suppliesDubbedPtBr }
            .flatMap { addon ->
                listOfNotNull(
                    addon.displayTitle.takeIf { it.isNotBlank() },
                    addon.manifest?.name?.takeIf { it.isNotBlank() },
                    addon.manifest?.id?.takeIf { it.isNotBlank() }
                )
            }
            .map { it.trim().lowercase() }
            .toSet()

    suspend fun restoreAddons(newAddons: List<ManagedAddon>) = withContext(Dispatchers.IO) {
        if (newAddons.isEmpty()) return@withContext
        mutex.withLock {
            _uiState.update { state ->
                state.copy(addons = newAddons)
            }
            persist()
        }
        newAddons.filter { it.enabled }.forEach { addon ->
            scope.launch {
                refreshAddonInternal(addon.manifestUrl)
            }
        }
    }

    suspend fun refreshAddon(manifestUrl: String) = withContext(Dispatchers.IO) {
        refreshAddonInternal(manifestUrl)
    }

    private suspend fun refreshAddonInternal(manifestUrl: String) {
        runCatching {
            val response = httpRequestRaw("GET", manifestUrl, emptyMap(), "", followRedirects = true)
            if (response.status in 200..299 && response.body.isNotBlank()) {
                val manifest = AddonManifestParser.parse(manifestUrl, response.body)
                mutex.withLock {
                    _uiState.update { state ->
                        state.copy(
                            addons = state.addons.map {
                                if (it.manifestUrl == manifestUrl) {
                                    DubbedAddonDetector.withDetection(
                                        it.copy(manifest = manifest, isRefreshing = false, errorMessage = null)
                                    )
                                } else it
                            }
                        )
                    }
                    persist()
                }
            }
        }.onFailure { err ->
            mutex.withLock {
                _uiState.update { state ->
                    state.copy(
                        addons = state.addons.map {
                            if (it.manifestUrl == manifestUrl) {
                                it.copy(isRefreshing = false, errorMessage = err.message)
                            } else it
                        }
                    )
                }
            }
        }
    }

    fun getEnabledAddonsForType(type: String, id: String = ""): List<ManagedAddon> {
        return _uiState.value.addons.filter { addon ->
            addon.enabled && addon.manifest?.supportsStream(type, id) == true
        }
    }

    fun getEnabledAddonsForResource(resource: String, type: String, id: String = ""): List<ManagedAddon> {
        val canonicalType = type.lowercase()
        return _uiState.value.addons.filter { addon ->
            addon.enabled && addon.manifest?.supportsResource(resource, canonicalType, id) == true
        }
    }

    companion object {
        const val DEFAULT_CATALOG_MANIFEST_URL = "https://catalog.nuvio.tv/manifest.json"
        const val DEFAULT_OPENSUBTITLES_MANIFEST_URL = "https://opensubtitles-v3.strem.io/manifest.json"

        /** Default Stremio stream addon list ported from CatFlix. */
        val CATFLIX_DEFAULT_STREAM_ADDONS: List<String> = emptyList()

        /** URLs normalizadas dos addons que o app instala sozinho (nunca removidos por sync externo). */
        fun defaultManifestUrls(): Set<String> =
            defaultAddons().map { normalizeAddonUrl(it.manifestUrl) }.toSet()

        private fun defaultAddons(): List<ManagedAddon> {
            val defaults = buildList {
                add(
                    ManagedAddon(
                        manifestUrl = DEFAULT_CATALOG_MANIFEST_URL,
                        userSetName = "Nuvio Catalog",
                        enabled = true
                    )
                )
                add(
                    ManagedAddon(
                        manifestUrl = DEFAULT_OPENSUBTITLES_MANIFEST_URL,
                        userSetName = "OpenSubtitles v3",
                        enabled = true
                    )
                )
                CATFLIX_DEFAULT_STREAM_ADDONS.forEach { url ->
                    add(
                        ManagedAddon(
                            manifestUrl = normalizeAddonUrl(url),
                            userSetName = null,
                            enabled = true
                        )
                    )
                }
            }
            return defaults.distinctBy { normalizeAddonUrl(it.manifestUrl) }
        }

        fun normalizeAddonUrl(url: String): String {
            var clean = url.trim()
            if (clean.startsWith("stremio://", ignoreCase = true)) {
                clean = "https://" + clean.substring("stremio://".length)
            } else if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
                clean = "https://$clean"
            }
            val query = clean.substringAfter("?", "")
            var path = clean.substringBefore("?").trimEnd('/')
            if (!path.endsWith("/manifest.json") && path != "manifest.json") {
                path = "$path/manifest.json"
            }
            return if (query.isNotBlank()) "$path?$query" else path
        }

        @Volatile
        private var instance: AddonRepository? = null

        fun getInstance(context: Context): AddonRepository {
            return instance ?: synchronized(this) {
                instance ?: AddonRepository(context.applicationContext).also { instance = it }
            }
        }

        fun getInstanceOrNull(): AddonRepository? = instance
    }
}
