package com.catflix.ui.player

enum class StreamCategoryFilter {
    ALL, P2P, DIRECT, Q_4K, Q_1080P, Q_720P, Q_480P
}

fun matchesCategory(
    server: ServerSourceOption,
    filter: StreamCategoryFilter
): Boolean {
    return when (filter) {
        StreamCategoryFilter.ALL -> true
        StreamCategoryFilter.P2P -> matchesType(server, StreamTypeFilter.P2P)
        StreamCategoryFilter.DIRECT -> matchesType(server, StreamTypeFilter.DIRECT)
        StreamCategoryFilter.Q_4K -> matchesResolution(server, StreamResolutionFilter.Q_4K)
        StreamCategoryFilter.Q_1080P -> matchesResolution(server, StreamResolutionFilter.Q_1080P)
        StreamCategoryFilter.Q_720P -> matchesResolution(server, StreamResolutionFilter.Q_720P)
        StreamCategoryFilter.Q_480P -> matchesResolution(server, StreamResolutionFilter.Q_480P)
    }
}
