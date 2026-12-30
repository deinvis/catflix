package com.catflix.core.streams

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferência de áudio usada pelo core na hora de buscar streams.
 *
 * O app grava aqui o mesmo valor que o perfil escolhe ("dubbed", "subtitled", "original").
 * O [StreamsRepository] usa isso para buscar primeiro nos addons marcados como fonte de
 * conteúdo dublado PT-BR e só depois (se nada voltou) nos demais.
 */
object AudioPreferenceRepository {
    private const val PREFS_NAME = "core_audio_preferences"
    private const val KEY_PREFERRED_AUDIO_MODE = "preferred_audio_mode"
    private const val KEY_DUBBED_FIRST = "dubbed_first"

    private var preferences: SharedPreferences? = null
    private var hasLoaded = false

    private var preferredAudioMode = "dubbed"
    private var dubbedFirst = true

    fun initialize(context: Context) {
        preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadFromDisk()
    }

    fun ensureLoaded() {
        if (hasLoaded) return
        loadFromDisk()
    }

    /** Modo atual: "dubbed", "subtitled" ou "original". */
    fun preferredAudioMode(): String {
        ensureLoaded()
        return preferredAudioMode
    }

    /** `true` quando o app deve procurar fontes dubladas primeiro. */
    fun isDubbedFirst(): Boolean {
        ensureLoaded()
        return dubbedFirst
    }

    fun setPreferredAudioMode(mode: String) {
        ensureLoaded()
        val normalized = mode.trim().lowercase().ifBlank { "dubbed" }
        if (preferredAudioMode == normalized) return
        preferredAudioMode = normalized
        preferences?.edit()?.putString(KEY_PREFERRED_AUDIO_MODE, normalized)?.apply()
    }

    fun setDubbedFirst(enabled: Boolean) {
        ensureLoaded()
        if (dubbedFirst == enabled) return
        dubbedFirst = enabled
        preferences?.edit()?.putBoolean(KEY_DUBBED_FIRST, enabled)?.apply()
    }

    private fun loadFromDisk() {
        hasLoaded = true
        val prefs = preferences
        val storedMode = prefs?.getString(KEY_PREFERRED_AUDIO_MODE, null)
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotBlank() }
        preferredAudioMode = storedMode ?: "dubbed"
        dubbedFirst = prefs?.getBoolean(KEY_DUBBED_FIRST, true) ?: true
    }
}
