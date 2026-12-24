package com.catflix.core.streams

/**
 * Provedores de embed indexados por TMDB ID, sem scrapers nem API keys.
 *
 * Portado da lista padrão do CatFlix. Todos os domínios abaixo foram verificados
 * vivos com embed de filme e de episódio retornando 200.
 */
data class EmbedProvider(
    val id: String,
    val name: String,
    val movieUrl: (tmdbId: Int) -> String,
    val episodeUrl: (tmdbId: Int, season: Int, episode: Int) -> String
)

object EmbedProviders {

    private fun simple(
        id: String,
        name: String,
        movie: (Int) -> String,
        episode: (Int, Int, Int) -> String
    ) = EmbedProvider(
        id = id,
        name = name,
        movieUrl = { movie(it) },
        episodeUrl = { tmdbId, season, ep -> episode(tmdbId, season, ep) }
    )

    val all: List<EmbedProvider> = listOf(
        simple(
            "cinesrc", "CineSrc",
            { "https://cinesrc.st/embed/movie/$it" },
            { id, s, e -> "https://cinesrc.st/embed/tv/$id?s=$s&e=$e" }
        ),
        simple(
            "vidsrc_sh", "VidSrc.sh",
            { "https://vidsrc.sh/embed/movie/$it" },
            { id, s, e -> "https://vidsrc.sh/embed/tv/$id/$s/$e" }
        ),
        simple(
            "vidsrc_to", "VidSrc.to",
            { "https://vidsrc.to/embed/movie/$it" },
            { id, s, e -> "https://vidsrc.to/embed/tv/$id/$s/$e" }
        ),
        simple(
            "vidfast", "VidFast",
            { "https://vidfast.vc/movie/$it" },
            { id, s, e -> "https://vidfast.vc/tv/$id/$s/$e" }
        ),
        simple(
            "vidlink", "VidLink",
            { "https://vidlink.pro/movie/$it" },
            { id, s, e -> "https://vidlink.pro/tv/$id/$s/$e" }
        ),
        simple(
            "vidsrc_pm", "VidSrc.pm",
            { "https://vidsrc.pm/embed/movie/$it" },
            { id, s, e -> "https://vidsrc.pm/embed/tv/$id/$s/$e" }
        ),
        simple(
            "e2embed_skin", "2Embed.skin",
            { "https://www.2embed.skin/embed/$it" },
            { id, s, e -> "https://www.2embed.skin/embedtv/$id&s=$s&e=$e" }
        ),
        simple(
            "e2embed_cc", "2Embed.cc",
            { "https://www.2embed.cc/embed/$it" },
            { id, s, e -> "https://www.2embed.cc/embedtv/$id&s=$s&e=$e" }
        ),
        simple(
            "autoembed", "AutoEmbed",
            { "https://autoembed.co/movie/tmdb/$it" },
            { id, s, e -> "https://autoembed.co/tv/tmdb/$id-$s-$e" }
        ),
        simple(
            "moviesapi", "MoviesAPI",
            { "https://moviesapi.to/movie/$it" },
            { id, s, e -> "https://moviesapi.to/tv/$id-$s-$e" }
        ),
        simple(
            "frembed", "Frembed",
            { "https://frembed.icu/api/film.php?id=$it" },
            { id, s, e -> "https://frembed.icu/api/serie.php?id=$id&sa=$s&epi=$e" }
        ),
        simple(
            "primesrc", "PrimeSrc",
            { "https://primesrc.me/embed/movie?tmdb=$it" },
            { id, s, e -> "https://primesrc.me/embed/tv?tmdb=$id&season=$s&episode=$e" }
        )
    )
}
