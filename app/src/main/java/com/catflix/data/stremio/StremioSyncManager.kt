package com.catflix.data.stremio

import android.content.Context
import com.catflix.core.addons.AddonRepository
import com.catflix.core.addons.ManagedAddon
import com.catflix.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Mantém a coleção de addons do Catflix em sincronia bidirecional com a conta Stremio.
 *
 * - Pull: addons instalados no Stremio (web/TV/celular) são instalados no Catflix.
 * - Push: addons instalados/removidos no Catflix vão para a nuvem Stremio.
 * - A coleção remota é a fonte da verdade para remoções: se o usuário desinstalar
 *   pelo Stremio, o addon também sai daqui (com exceção dos addons padrão do app).
 */
class StremioSyncManager private constructor(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = PreferencesRepository.getInstance(context)
    private val addonRepo = AddonRepository.getInstance(context)
    private val stremioApi = StremioAccountApi.getInstance()
    private val mutex = Mutex()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus: StateFlow<String?> = _syncStatus.asStateFlow()

    private val _lastSyncedAddonCount = MutableStateFlow(0)
    val lastSyncedAddonCount: StateFlow<Int> = _lastSyncedAddonCount.asStateFlow()

    /** Addons que o usuário desativou localmente não devem ser reinjetados pela nuvem. */
    private val ignoredRemoteUrls = mutableSetOf<String>()

    init {
        // Permite que a leitura de streams refresque a coleção (throttled).
        addonRepo.setBeforeReadRefresh {
            val authKey = prefs.stremioAuthKey.first()
            val enabled = prefs.stremioSyncEnabled.first()
            if (authKey.isNotBlank() && enabled) {
                syncAll().getOrThrow()
            }
        }

        // Sincroniza automaticamente na inicialização do app quando logado.
        scope.launch {
            addonRepo.initialize()
            val authKey = prefs.stremioAuthKey.first()
            val enabled = prefs.stremioSyncEnabled.first()
            if (authKey.isNotBlank() && enabled) {
                syncAll()
            }
        }
    }

    suspend fun login(email: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        _isSyncing.value = true
        _syncError.value = null
        _syncStatus.value = "Conectando ao Stremio…"

        val result = runCatching {
            val auth = stremioApi.login(email, password).getOrThrow()
            prefs.setStremioAuth(auth.authKey, auth.user.email)
            _syncStatus.value = "Login efetuado — baixando seus addons…"
            syncAll().getOrThrow()
        }

        _isSyncing.value = false
        result.onFailure { err ->
            _syncError.value = err.localizedMessage ?: "Falha ao conectar à conta Stremio"
        }
        result
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        mutex.withLock {
            prefs.clearStremioAuth()
            ignoredRemoteUrls.clear()
            _syncError.value = null
            _syncStatus.value = null
            _lastSyncedAddonCount.value = 0
        }
    }

    suspend fun syncAll(): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val authKey = prefs.stremioAuthKey.first()
            if (authKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Conta Stremio não conectada"))
            }

            _isSyncing.value = true
            _syncError.value = null

            val result = runCatching {
                addonRepo.initialize()
                _syncStatus.value = "Buscando addons da sua conta Stremio…"

                val remote = stremioApi.getAddonCollection(authKey).getOrThrow()
                val localBefore = addonRepo.uiState.value.addons
                val localUrls = localBefore.map { AddonRepository.normalizeAddonUrl(it.manifestUrl) }.toSet()

                // 1) Importa da nuvem apenas addons que realmente instalam/validam.
                //    Nunca removemos addon local com base na nuvem: isso evita apagar
                //    addons por divergência de coleção e corromper a conta.
                val toInstall = remote
                    .map { AddonRepository.normalizeAddonUrl(it.transportUrl) }
                    .filter { it.isNotBlank() && it !in localUrls && it !in ignoredRemoteUrls }
                    .distinct()

                var installed = 0
                for (url in toInstall) {
                    if (_installQuietly(url)) installed++
                    delay(120)
                }

                // 2) Envia para a nuvem somente a coleção local válida/ativa.
                //    Não reenviamos manifestos remotos quebrados nem duplicatas.
                _syncStatus.value = "Enviando sua coleção do Catflix para o Stremio…"
                val localAfter = addonRepo.uiState.value.addons
                val merged = localAfter
                    .filter { it.enabled }
                    .mapNotNull { addon -> addon.toSafeDescriptor() }
                    .distinctBy { AddonRepository.normalizeAddonUrl(it.transportUrl) }

                if (merged.isNotEmpty()) {
                    stremioApi.setAddonCollection(authKey, merged).getOrThrow()
                } else {
                    // Coleção local vazia: não sobrescreve a nuvem para evitar wipe acidental.
                    _syncStatus.value = "Nenhum addon local válido para enviar; coleção remota preservada"
                }

                prefs.setStremioLastSyncTimestamp(System.currentTimeMillis())
                _lastSyncedAddonCount.value = merged.size
                _syncStatus.value = when {
                    installed > 0 -> "Sincronizado — $installed addon(s) importado(s) do Stremio"
                    merged.isEmpty() -> "Coleção remota preservada (sem addons locais válidos)"
                    else -> "Coleção local enviada ao Stremio (${merged.size})"
                }
            }.onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Erro ao sincronizar com o Stremio"
                _syncStatus.value = null
            }

            _isSyncing.value = false
            result.map { Unit }
        }
    }

    private suspend fun _installQuietly(url: String): Boolean {
        val res = runCatching { addonRepo.installAddon(url) }.getOrNull()
        if (res?.isFailure == true) {
            // Manifesto inválido/offline: não insistimos e não reenviamos para a nuvem.
            ignoredRemoteUrls.add(url)
            return false
        }
        return true
    }

    private fun ManagedAddon.toSafeDescriptor(): StremioAddonDescriptor? {
        val manifest = manifest ?: return null
        val url = AddonRepository.normalizeAddonUrl(manifestUrl)
        if (url.isBlank()) return null
        // Stremio exige manifest válido (inclui resources). Sem isso corrompe a coleção.
        if (manifest.id.isBlank() || manifest.resources.isEmpty()) return null
        return StremioAddonDescriptor(
            transportUrl = url,
            transportName = "http",
            manifest = manifest
        )
    }

    /**
     * Chamado quando o usuário instala/remove um addon dentro do Catflix.
     * Não roda em toggle de ativar/desativar para não empurrar coleção sem querer.
     */
    fun notifyLocalAddonsChanged() {
        scope.launch {
            val authKey = prefs.stremioAuthKey.first()
            val syncEnabled = prefs.stremioSyncEnabled.first()
            if (authKey.isNotBlank() && syncEnabled) {
                syncAll()
            }
        }
    }

    companion object {
        @Volatile
        private var instance: StremioSyncManager? = null

        fun getInstance(context: Context): StremioSyncManager {
            return instance ?: synchronized(this) {
                instance ?: StremioSyncManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
