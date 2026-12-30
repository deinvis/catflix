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
                // Burst de leitura de streams: apenas puxa mudanças da nuvem, sem empurrar a coleção local.
                syncAll(pushLocal = false).getOrThrow()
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
            ignoredRemoteUrls.clear()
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

    /**
     * @param pushLocal quando `true`, envia a coleção local (incluindo addons desativados
     *   localmente, já que ativar/desativar é uma preferência só do app) e atualiza a linha
     *   de base com o que foi enviado. Quando `false`, apenas puxa mudanças remotas e usa os
     *   addons remotos como linha de base, sem mexer na nuvem nem no estado de UI de sync.
     */
    suspend fun syncAll(pushLocal: Boolean = true): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val authKey = prefs.stremioAuthKey.first()
            if (authKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Conta Stremio não conectada"))
            }

            if (pushLocal) {
                _isSyncing.value = true
                _syncError.value = null
            }

            val result = runCatching {
                addonRepo.initialize()
                if (pushLocal) _syncStatus.value = "Buscando addons da sua conta Stremio…"

                val remoteDescriptors = stremioApi.getAddonCollection(authKey).getOrThrow()
                val remoteMap = remoteDescriptors.associateBy { AddonRepository.normalizeAddonUrl(it.transportUrl) }
                val remoteUrls = remoteMap.keys.filter { it.isNotBlank() }.toSet()

                val localAddons = addonRepo.uiState.value.addons
                val localMap = localAddons.associateBy { AddonRepository.normalizeAddonUrl(it.manifestUrl) }

                val defaultUrls = AddonRepository.defaultManifestUrls()
                val lastSyncedEntries = prefs.stremioLastSyncedAddonUrls.first()
                val hasBaseline = lastSyncedEntries.isNotEmpty()

                // 1) Detect remote deletions (user uninstalled an addon on Stremio cloud)
                var removedLocally = 0
                if (hasBaseline) {
                    for (url in localMap.keys) {
                        val isDefault = url in defaultUrls
                        val wasSyncedBefore = url in lastSyncedEntries
                        val existsRemotely = remoteMap.containsKey(url)

                        if (!existsRemotely && wasSyncedBefore && !isDefault) {
                            addonRepo.removeAddon(url)
                            removedLocally++
                        }
                    }
                }

                // Refresh local map after local removals
                val refreshedLocalAddons = addonRepo.uiState.value.addons
                val refreshedLocalMap = refreshedLocalAddons.associateBy { AddonRepository.normalizeAddonUrl(it.manifestUrl) }

                // 2) Detect remote additions / installs (user installed an addon on Stremio web/TV/celular)
                val toInstall = remoteMap.keys.filter { url ->
                    if (url.isBlank()) return@filter false
                    if (ignoredRemoteUrls.contains(url)) return@filter false
                    if (refreshedLocalMap.containsKey(url)) return@filter false

                    // If user explicitly deleted this addon locally, do not re-install it from remote.
                    val explicitlyDeletedLocally = hasBaseline && url in lastSyncedEntries && !refreshedLocalMap.containsKey(url)
                    if (explicitlyDeletedLocally) false else true
                }

                var installed = 0
                for (url in toInstall) {
                    if (_installQuietly(url)) installed++
                    delay(120)
                }

                // 3) Push somente em sync explícito; desativar localmente NÃO desinstala da nuvem.
                //    Addons removidos localmente simplesmente deixam de aparecer em `merged`.
                val finalLocalAddons = addonRepo.uiState.value.addons
                val merged = finalLocalAddons
                    .mapNotNull { addon -> addon.toSafeDescriptor() }
                    .distinctBy { AddonRepository.normalizeAddonUrl(it.transportUrl) }

                val didPush = pushLocal && merged.isNotEmpty()
                if (didPush) {
                    if (pushLocal) _syncStatus.value = "Enviando sua coleção do Catflix para o Stremio…"
                    stremioApi.setAddonCollection(authKey, merged).getOrThrow()
                }

                // Linha de base sempre reflete o estado real da nuvem após esta sincronização.
                val finalSyncedUrls = if (didPush) {
                    merged.map { AddonRepository.normalizeAddonUrl(it.transportUrl) }.toSet()
                } else {
                    remoteUrls
                }
                prefs.setStremioLastSyncedAddonUrls(finalSyncedUrls)
                prefs.setStremioLastSyncTimestamp(System.currentTimeMillis())
                _lastSyncedAddonCount.value = finalSyncedUrls.size

                if (pushLocal) {
                    _syncStatus.value = when {
                        installed > 0 || removedLocally > 0 -> "Sincronizado — $installed importado(s), $removedLocally removido(s) do Stremio"
                        !didPush -> "Coleção remota preservada (sem addons locais válidos)"
                        else -> "Coleção local enviada ao Stremio (${merged.size})"
                    }
                }
            }.onFailure { err ->
                if (pushLocal) {
                    _syncError.value = err.localizedMessage ?: "Erro ao sincronizar com o Stremio"
                    _syncStatus.value = null
                }
            }

            if (pushLocal) _isSyncing.value = false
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
