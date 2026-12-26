package com.catflix.data.stremio

import com.catflix.core.addons.AddonRepository
import com.catflix.core.network.PlayerPlaybackNetworking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class StremioStoreAddon(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val logoUrl: String?,
    val manifestUrl: String,
    val types: List<String>,
    val category: String,
    val isOfficial: Boolean = false
)

class StremioAddonStoreService private constructor() {

    private val httpClient = PlayerPlaybackNetworking.baseClient

    private val featuredAddons: List<StremioStoreAddon> = kotlin.collections.listOf(
        StremioStoreAddon(
            id = "com.stremio.torrentio.addon",
            name = "Torrentio",
            version = "1.0.8",
            description = "Torrents e streams em alta qualidade (4K/1080p) para filmes, séries e animes.",
            logoUrl = "https://torrentio.strem.fun/static/torrentio.png",
            manifestUrl = "https://torrentio.strem.fun/language=portuguese%7Cqualityfilter=cam/manifest.json",
            types = kotlin.collections.listOf("movie", "series", "anime"),
            category = "Streams",
            isOfficial = true
        ),
        StremioStoreAddon(
            id = "com.linnk.brazuca",
            name = "Brazuca Torrents",
            version = "1.2.0",
            description = "O maior catálogo de filmes, séries e animes dublados e legendados em PT-BR.",
            logoUrl = "https://i.imgur.com/2s3K54H.png",
            manifestUrl = "https://94c8cb9f702d-brazuca-torrents.baby-beamup.club/manifest.json",
            types = kotlin.collections.listOf("movie", "series", "anime"),
            category = "PT-BR",
            isOfficial = false
        ),
        StremioStoreAddon(
            id = "com.cyberflix.catalog",
            name = "CyberFlix Catalog",
            version = "1.4.1",
            description = "Catálogos completos da Netflix, Prime Video, Disney+, HBO Max, Apple TV+ e Paramount+.",
            logoUrl = "https://cyberflix.koyeb.app/static/logo.png",
            manifestUrl = "https://cyberflix.koyeb.app/manifest.json",
            types = kotlin.collections.listOf("movie", "series"),
            category = "Catalogs",
            isOfficial = false
        ),
        StremioStoreAddon(
            id = "com.stremio.cinemeta",
            name = "Cinemeta",
            version = "3.0.0",
            description = "Addon oficial do Stremio para metadados, capas, sinopses e catálogos globais.",
            logoUrl = "https://v3-cinemeta.strem.io/logo.png",
            manifestUrl = "https://v3-cinemeta.strem.io/manifest.json",
            types = kotlin.collections.listOf("movie", "series", "anime"),
            category = "Catalogs",
            isOfficial = true
        ),
        StremioStoreAddon(
            id = "org.opensubtitles.v3",
            name = "OpenSubtitles v3",
            version = "3.0.0",
            description = "Legendas oficiais em Português (PT-BR e PT), Inglês e mais de 50 idiomas.",
            logoUrl = "https://opensubtitles-v3.strem.io/logo.png",
            manifestUrl = "https://opensubtitles-v3.strem.io/manifest.json",
            types = kotlin.collections.listOf("movie", "series", "anime"),
            category = "Subtitles",
            isOfficial = true
        ),
        StremioStoreAddon(
            id = "com.elfhosted.knightcrawler",
            name = "KnightCrawler",
            version = "1.1.2",
            description = "Indexador P2P de alta velocidade com suporte a torrents e debrid.",
            logoUrl = "https://knightcrawler.elfhosted.com/logo.png",
            manifestUrl = "https://knightcrawler.elfhosted.com/manifest.json",
            types = kotlin.collections.listOf("movie", "series"),
            category = "Streams",
            isOfficial = false
        ),
        StremioStoreAddon(
            id = "com.elfhosted.comet",
            name = "Comet",
            version = "1.0.5",
            description = "Motor ultrafast para busca de torrents e scraping de mídia.",
            logoUrl = "https://comet.elfhosted.com/logo.png",
            manifestUrl = "https://comet.elfhosted.com/manifest.json",
            types = kotlin.collections.listOf("movie", "series"),
            category = "Streams",
            isOfficial = false
        ),
        StremioStoreAddon(
            id = "com.betor.stremio",
            name = "Stremio Betor (Brasil)",
            version = "1.1.0",
            description = "Metadados e fontes de áudio dublado e legendado focado no público brasileiro.",
            logoUrl = "https://i.imgur.com/8QzX9n3.png",
            manifestUrl = "https://stremio-betor.onrender.com/manifest.json",
            types = kotlin.collections.listOf("movie", "series"),
            category = "PT-BR",
            isOfficial = false
        ),
        StremioStoreAddon(
            id = "com.stremio.tpbplus",
            name = "ThePirateBay+",
            version = "1.0.0",
            description = "Fontes diretas do PirateBay para filmes, séries e conteúdos de TV.",
            logoUrl = "https://thepiratebay-plus.strem.fun/logo.png",
            manifestUrl = "https://thepiratebay-plus.strem.fun/manifest.json",
            types = kotlin.collections.listOf("movie", "series"),
            category = "Streams",
            isOfficial = false
        ),
        StremioStoreAddon(
            id = "com.kitsu.anime",
            name = "Anime Kitsu",
            version = "1.0.0",
            description = "Catálogos e metadados dedicados para animes, OVAs e filmes de animação japonesa.",
            logoUrl = "https://kitsu.io/kitsu-256.png",
            manifestUrl = "https://kitsu.strem.fun/manifest.json",
            types = kotlin.collections.listOf("anime", "series", "movie"),
            category = "Anime",
            isOfficial = false
        ),
        StremioStoreAddon(
            id = "com.elfhosted.mediafusion",
            name = "MediaFusion",
            version = "3.2.0",
            description = "Transmissões ao vivo, esportes, canais de TV e filmes com suporte P2P.",
            logoUrl = "https://mediafusion.elfhosted.com/logo.png",
            manifestUrl = "https://mediafusion.elfhosted.com/manifest.json",
            types = kotlin.collections.listOf("movie", "series", "tv", "channel"),
            category = "Live TV",
            isOfficial = false
        ),
        StremioStoreAddon(
            id = "com.froststream.addon",
            name = "FrostStream Engine",
            version = "2.0.0",
            description = "Motor otimizado FrostStream para streaming contínuo sem travamentos.",
            logoUrl = "https://froststream.cc/logo.png",
            manifestUrl = "https://froststream.cc/usr_cbfd7d87fa99d92e75b3/manifest.json",
            types = kotlin.collections.listOf("movie", "series"),
            category = "Streams",
            isOfficial = false
        )
    )

    /** Lista curada que aparece no carrossel de destaque da loja. */
    val featured: List<StremioStoreAddon>
        get() = featuredAddons

    suspend fun getStoreAddons(
        query: String = "",
        categoryFilter: String = "All"
    ): List<StremioStoreAddon> = withContext(Dispatchers.IO) {
        val remoteList = fetchDirectoryAddons()
        val combined = featuredAddons + remoteList
        val allAddons = combined.distinctBy { AddonRepository.normalizeAddonUrl(it.manifestUrl) }

        allAddons.filter { addon ->
            val matchesQuery = query.isBlank() ||
                addon.name.contains(query, ignoreCase = true) ||
                addon.description.contains(query, ignoreCase = true)

            val matchesCategory = when (categoryFilter) {
                "All" -> true
                "Streams" -> addon.category == "Streams" || addon.types.contains("movie") || addon.types.contains("series")
                "Subtitles" -> addon.category == "Subtitles" || addon.types.contains("subtitles")
                "Catalogs" -> addon.category == "Catalogs"
                "PT-BR" -> addon.category == "PT-BR" || addon.name.contains("brasil", true) || addon.description.contains("dublad", true)
                "Anime" -> addon.category == "Anime" || addon.types.contains("anime")
                "Live TV" -> addon.category == "Live TV" || addon.types.contains("tv") || addon.types.contains("channel")
                else -> true
            }

            matchesQuery && matchesCategory
        }
    }

    private fun fetchDirectoryAddons(query: String = ""): List<StremioStoreAddon> {
        return kotlin.runCatching {
            val url = if (query.isBlank()) {
                "$DIRECTORY_BASE/api/v0/addons?limit=200&sort_by=stars"
            } else {
                "$DIRECTORY_BASE/api/v0/addons?limit=200&sort_by=stars&search=" +
                    java.net.URLEncoder.encode(query, "UTF-8")
            }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "CatFlix/1.0 (Android; Stremio Addon Store)")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use kotlin.collections.emptyList<StremioStoreAddon>()
                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) return@use kotlin.collections.emptyList<StremioStoreAddon>()

                val root = if (bodyStr.trimStart().startsWith("[")) {
                    JSONObject().put("addons", JSONArray(bodyStr))
                } else {
                    JSONObject(bodyStr)
                }
                val array = root.optJSONArray("addons") ?: JSONArray()
                val list = mutableListOf<StremioStoreAddon>()

                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val manifestUrl = obj.optString("manifestUrl", obj.optString("url", ""))
                    if (manifestUrl.isBlank()) continue

                    val name = obj.optString("name", "Stremio Addon")
                    val description = obj.optString("description", "")
                    val icon = obj.optString("icon", obj.optString("logo", ""))
                    val typesArr = obj.optJSONArray("types") ?: JSONArray()
                    val types = mutableListOf<String>()
                    for (j in 0 until typesArr.length()) {
                        types.add(typesArr.optString(j))
                    }

                    val cat = when {
                        types.contains("subtitles") -> "Subtitles"
                        types.contains("channel") || types.contains("tv") -> "Live TV"
                        else -> "Streams"
                    }

                    list.add(
                        StremioStoreAddon(
                            id = obj.optString("id", manifestUrl),
                            name = name,
                            version = obj.optString("version", "1.0.0"),
                            description = description,
                            logoUrl = icon.ifBlank { null },
                            manifestUrl = AddonRepository.normalizeAddonUrl(manifestUrl),
                            types = types,
                            category = cat,
                            isOfficial = false
                        )
                    )
                }
                list
            }
        }.getOrDefault(kotlin.collections.emptyList())
    }

    companion object {
        /** Diretório público da comunidade Stremio (stremio-addons.net). */
        private const val DIRECTORY_BASE = "https://stremio-addons.net"

        val categories: List<String> = kotlin.collections.listOf(
            "All", "Streams", "Subtitles", "Catalogs", "PT-BR", "Anime", "Live TV"
        )

        @Volatile
        private var instance: StremioAddonStoreService? = null

        fun getInstance(): StremioAddonStoreService {
            return instance ?: synchronized(this) {
                instance ?: StremioAddonStoreService().also { instance = it }
            }
        }
    }
}
