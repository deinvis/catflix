package com.catflix.data.addons

import android.content.Context
import com.catflix.core.addons.AddonRepository
import com.catflix.core.addons.ManagedAddon
import com.catflix.data.preferences.PreferencesRepository
import com.catflix.data.stremio.StremioSyncManager
import com.catflix.data.sync.supabase.SupabaseSyncManager

/**
 * Fachada única para mudanças locais na coleção de addons (instalar/remover), usada tanto
 * pela loja Stremio quanto pelo gerenciador de plugins.
 *
 * Mantém `AddonRepository`, tombstones do Supabase e a conta Stremio em sincronia.
 * Ativar/desativar (toggle) é uma preferência apenas local e não passa por aqui.
 */
class AddonChangeCoordinator private constructor(private val context: Context) {

    private val addonRepo = AddonRepository.getInstance(context)
    private val prefs = PreferencesRepository.getInstance(context)
    private val stremioSync get() = StremioSyncManager.getInstance(context)
    private val supabaseSync get() = SupabaseSyncManager.getInstance(context)

    suspend fun installAddon(rawUrl: String): Result<ManagedAddon> {
        val url = AddonRepository.normalizeAddonUrl(rawUrl)
        val result = addonRepo.installAddon(url)
        if (result.isSuccess) {
            prefs.removePendingDeletedAddonUrl(url)
            supabaseSync.scheduleSync()
            runCatching { stremioSync.notifyLocalAddonsChanged() }
        }
        return result
    }

    suspend fun removeAddon(rawUrl: String) {
        val url = AddonRepository.normalizeAddonUrl(rawUrl)
        // Tombstone antes da remoção local para proteger contra um pull concorrente do Supabase.
        prefs.addPendingDeletedAddonUrl(url, "stremio")
        addonRepo.removeAddon(url)
        supabaseSync.scheduleSync()
        runCatching { stremioSync.notifyLocalAddonsChanged() }
    }

    companion object {
        @Volatile
        private var instance: AddonChangeCoordinator? = null

        fun getInstance(context: Context): AddonChangeCoordinator {
            return instance ?: synchronized(this) {
                instance ?: AddonChangeCoordinator(context.applicationContext).also { instance = it }
            }
        }
    }
}
