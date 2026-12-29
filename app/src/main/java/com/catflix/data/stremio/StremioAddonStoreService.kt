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
            id = "tv.nuvio.catalog",
            name = "Nuvio Catalog",
            version = "1.0.0",
            description = "Catálogos unificados e metadados avançados para filmes, séries e animes.",
            logoUrl = "https://catalog.nuvio.tv/logo.png",
            manifestUrl = "https://catalog.nuvio.tv/manifest.json",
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
        )
    )

    /** Lista curada que aparece no carrossel de destaque da loja. */
    val featured: List<StremioStoreAddon>
        get() = featuredAddons

    suspend fun getStoreAddons(
        query: String = "",
        categoryFilter: String = "All"
    ): List<StremioStoreAddon> = withContext(Dispatchers.IO) {
        // Fontes remotas: catálogo comunitário do Harbor + diretório externo.
        // Falhas são independentes; nunca derrubam a loja (a lista curada continua).
        val harborList = fetchHarborAddons()
        val remoteList = fetchDirectoryAddons()
        val combined = featuredAddons + harborList + remoteList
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

    /**
     * Catálogo comunitário usado pelo Harbor (Stremio). Cada URL é independente: se uma falhar,
     * as demais continuam valendo. O manifesto do addon vira o nome/descrição/ícone da loja.
     */
    private fun fetchHarborAddons(): List<StremioStoreAddon> {
        val collected = mutableListOf<StremioStoreAddon>()
        for (url in HARBOR_DIRECTORIES) {
            collected += kotlin.runCatching { fetchAddonCatalog(url) }.getOrDefault(emptyList())
        }
        return collected
            .distinctBy { AddonRepository.normalizeAddonUrl(it.manifestUrl) }
            .sortedBy { if (it.isOfficial) 0 else 1 }
    }

    private fun fetchAddonCatalog(url: String): List<StremioStoreAddon> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "CatFlix/1.0 (Android; Stremio Addon Store)")
            .header("Accept", "application/json")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return emptyList()
            val bodyStr = response.body?.string().orEmpty()
            if (bodyStr.isBlank()) return emptyList()

            val root = if (bodyStr.trimStart().startsWith("[")) {
                JSONArray(bodyStr)
            } else {
                JSONObject(bodyStr).optJSONArray("addons") ?: JSONArray()
            }

            val list = mutableListOf<StremioStoreAddon>()
            for (i in 0 until root.length()) {
                val entry = root.optJSONObject(i) ?: continue
                val manifest = entry.optJSONObject("manifest") ?: entry
                val manifestUrl = entry.optString("transportUrl")
                    .ifBlank { entry.optString("manifestUrl", entry.optString("url", "")) }
                    .ifBlank { manifest.optString("manifestUrl", "") }
                if (manifestUrl.isBlank()) continue

                val name = manifest.optString("name").ifBlank { "Stremio Addon" }
                val description = manifest.optString("description", "")
                val logo = manifest.optString("logo").ifBlank { manifest.optString("icon", "") }

                val resources = manifest.optJSONArray("resources")
                val hasStreamResource = resources != null && (0 until resources.length()).any { idx ->
                    val res = resources.opt(idx)
                    when (res) {
                        is String -> res.equals("stream", true)
                        is JSONObject -> res.optString("name").equals("stream", true)
                        else -> false
                    }
                }

                val typesArr = manifest.optJSONArray("types") ?: JSONArray()
                val types = mutableListOf<String>()
                for (j in 0 until typesArr.length()) {
                    typesArr.optString(j).takeIf { it.isNotBlank() }?.let { types.add(it.lowercase()) }
                }

                val catalogs = manifest.optJSONArray("catalogs")
                val addonCatalog = manifest.optJSONArray("addonCatalogs")
                val hasCatalogResource = (resources != null && (0 until resources.length()).any { idx ->
                    val res = resources.opt(idx)
                    when (res) {
                        is String -> res.equals("catalog", true)
                        is JSONObject -> res.optString("name").equals("catalog", true)
                        else -> false
                    }
                }) || (catalogs != null && catalogs.length() > 0) || (addonCatalog != null && addonCatalog.length() > 0)

                val category = when {
                    types.contains("subtitles") -> "Subtitles"
                    types.contains("channel") || types.contains("tv") -> "Live TV"
                    types.contains("anime") && hasStreamResource -> "Anime"
                    hasCatalogResource && !hasStreamResource -> "Catalogs"
                    else -> "Streams"
                }

                val id = manifest.optString("id").ifBlank { manifestUrl }

                list.add(
                    StremioStoreAddon(
                        id = id,
                        name = name,
                        version = manifest.optString("version", "1.0.0"),
                        description = description,
                        logoUrl = logo.ifBlank { null },
                        manifestUrl = AddonRepository.normalizeAddonUrl(manifestUrl),
                        types = types,
                        category = category,
                        isOfficial = entry.optJSONObject("flags")?.optBoolean("official", false) == true
                    )
                )
            }
            return list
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
        /**
         * Catálogo comunitário do Harbor (Stremio). Mantido em cascata: a primeira URL lista a
         * comunidade inteira, as outras trazem os addons oficiais e servem de redundância.
         */
        private val HARBOR_DIRECTORIES: List<String> = kotlin.collections.listOf(
            "https://nuvio-plugin-library.vercel.app/",
            "https://nuvio-plugin-library.vercel.app/manifest.json",
            "https://v3-cinemeta.strem.io/addon_catalog/all/community.json",
            "https://v3-cinemeta.strem.io/addon_catalog/all/official.json",
            "https://api.strem.io/addonsofficialcollection.json"
        )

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
