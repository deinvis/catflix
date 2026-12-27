package com.catflix.core.live

/** Um stream de canal, com o que o player precisa para abrir. */
data class LiveStream(
    val url: String,
    val referer: String? = null,
    val userAgent: String? = null,
    val keyId: String? = null,
    val key: String? = null,
    val quality: String? = null,
    val label: String? = null
) {
    /** Headers HTTP exigidos pela fonte (muitos streams bloqueiam sem referer). */
    val headers: Map<String, String>
        get() = buildMap {
            referer?.let { put("Referer", it) }
            userAgent?.let { put("User-Agent", it) }
        }.filterValues { it.isNotBlank() }

    val isDash: Boolean get() = url.substringBefore('?').endsWith(".mpd", ignoreCase = true)

    /** ClearKey no formato `kid:key`, quando a fonte traz as duas partes. */
    val clearKey: String?
        get() = listOfNotNull(keyId?.ifBlank { null }, key?.ifBlank { null })
            .takeIf { it.size == 2 }
            ?.joinToString(":")
}

/** Canal de TV ao vivo. */
data class LiveChannel(
    val name: String,
    val logoUrl: String? = null,
    val group: String? = null,
    val streams: List<LiveStream> = emptyList(),
    /**
     * Outras grafias do mesmo canal que podem achar a programação no guia
     * (`tvg-id`, `tvg-name`). O nome principal é sempre tentado antes.
     */
    val guideNames: List<String> = emptyList()
) {
    /** Nome de exibição já limpo. */
    val displayName: String get() = ChannelName.display(name)

    /** Chave usada para casar com o guia EPG. */
    val identity: String get() = ChannelName.identity(name)

    val best: LiveStream? get() = streams.firstOrNull()
}

/** Linha do guia de programação. */
data class EpgProgram(
    val channelId: String,
    val title: String,
    val startMillis: Long,
    val stopMillis: Long,
    val description: String? = null,
    val category: String? = null
) {
    val durationMillis: Long get() = (stopMillis - startMillis).coerceAtLeast(0L)

    fun isOnAir(nowMillis: Long): Boolean = nowMillis in startMillis until stopMillis

    /** Fração já exibida do programa, 0..1. */
    fun progress(nowMillis: Long): Float =
        if (durationMillis <= 0L) 0f
        else ((nowMillis - startMillis).toFloat() / durationMillis).coerceIn(0f, 1f)
}

/** Canal declarado pelo guia, com os programas que pertencem a ele. */
data class EpgChannel(
    val id: String,
    val name: String,
    val iconUrl: String? = null,
    val programs: List<EpgProgram> = emptyList()
) {
    val identity: String get() = ChannelName.identity(name)

    fun nowPlaying(nowMillis: Long): EpgProgram? =
        programs.firstOrNull { it.isOnAir(nowMillis) }

    fun next(nowMillis: Long): EpgProgram? =
        programs.firstOrNull { it.startMillis > nowMillis }
}
