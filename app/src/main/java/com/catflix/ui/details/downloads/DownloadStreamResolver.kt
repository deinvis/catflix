package com.catflix.ui.details.downloads

import com.catflix.core.model.EpisodeItem
import com.catflix.core.model.MediaDetail
import com.catflix.core.streams.StreamItem
import com.catflix.download.DownloadRepository
import com.catflix.download.StoragePreflightResult

internal data class StreamResolutionOutcome(
    val preflight: StoragePreflightResult,
    val statusMessage: String,
    val resolvedStream: StreamItem
)

private fun diagHost(url: String?): String {
    if (url.isNullOrBlank()) return "none"
    if (url.startsWith("magnet:", ignoreCase = true)) return "magnet"
    if (url.startsWith("torrent:", ignoreCase = true)) return "torrent"
    return runCatching { java.net.URI(url).host?.lowercase().orEmpty().ifBlank { "unknown" } }.getOrDefault("invalid")
}

private fun logDownloadDiag(message: String) {
    runCatching { android.util.Log.i("DownloadDiag", message) }
}

/**
 * Enqueues direct or torrent streams into [DownloadRepository] through a single shared code path.
 */
internal suspend fun resolveAndEnqueueStream(
    downloadRepository: DownloadRepository,
    detail: MediaDetail,
    episode: EpisodeItem?,
    stream: StreamItem,
    allowP2pFallback: Boolean = com.catflix.core.p2p.P2pSettingsRepository.isP2pEnabled(),
    sourceSlot: String = "unknown",
    onProgressNotice: ((String) -> Unit)? = null
): StreamResolutionOutcome {
    val cleanQuality = stream.quality ?: if (stream.isTorrentStream) "Torrent" else "Direct Stream"
    val hashPrefix = stream.effectiveInfoHash?.take(8).orEmpty()
    if (!stream.isTorrentStream) {
        logDownloadDiag(
            "resolve slot=$sourceSlot via=direct addonId=${stream.addonId} addon=${stream.addonName} " +
                "host=${diagHost(stream.playableDirectUrl ?: stream.url)} quality=$cleanQuality headers=${stream.headers.keys.sorted()}"
        )
        val preflight = downloadRepository.enqueueFromStream(detail, episode, stream)
        return StreamResolutionOutcome(preflight, "Downloading $cleanQuality...", stream)
    }

    val magnet = stream.effectiveMagnetOrHash
        ?: return StreamResolutionOutcome(
            StoragePreflightResult.UnsupportedStream("Invalid torrent magnet"),
            "Invalid torrent magnet",
            stream
        )

    if (!allowP2pFallback) {
        return StreamResolutionOutcome(
            StoragePreflightResult.UnsupportedStream("P2P streams & torrent downloads are disabled in settings"),
            "P2P downloads disabled in settings",
            stream
        )
    }

    logDownloadDiag(
        "resolve slot=$sourceSlot via=p2p addonId=${stream.addonId} addon=${stream.addonName} " +
            "cached=${stream.isCached} hash=$hashPrefix fileIdx=${stream.fileIdx} trackers=${stream.trackers.size} " +
            "seeders=${stream.seeders ?: 0}"
    )
    val torrentStream = stream.copy(url = magnet)
    val preflight = downloadRepository.enqueueFromStream(detail, episode, torrentStream)
    return StreamResolutionOutcome(preflight, "Starting Native P2P Download...", torrentStream)
}
