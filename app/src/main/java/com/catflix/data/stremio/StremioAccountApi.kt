package com.catflix.data.stremio

import com.catflix.core.addons.AddonManifest
import com.catflix.core.addons.AddonManifestParser
import com.catflix.core.network.PlayerPlaybackNetworking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class StremioUser(
    val email: String,
    val id: String
)

data class StremioAuthResult(
    val authKey: String,
    val user: StremioUser
)

data class StremioAddonDescriptor(
    val transportUrl: String,
    val transportName: String = "http",
    val manifest: AddonManifest? = null
)

class StremioAccountApi private constructor() {

    private val httpClient = PlayerPlaybackNetworking.baseClient
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    /**
     * Authenticates with Stremio official API (https://api.strem.io/api/login)
     */
    suspend fun login(email: String, password: String): Result<StremioAuthResult> = withContext(Dispatchers.IO) {
        kotlin.runCatching {
            val payload = JSONObject().apply {
                put("type", "login")
                put("email", email.trim())
                put("password", password)
                put("facebook", false)
            }

            val request = Request.Builder()
                .url("$BASE_URL/api/login")
                .post(payload.toString().toRequestBody(jsonMedia))
                .header("Content-Type", "application/json")
                .header("User-Agent", "CatFlix/1.0 (Android; Stremio Sync)")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code} ao conectar com Stremio")
                }
                val root = JSONObject(bodyStr)
                if (root.has("error") && !root.isNull("error")) {
                    val err = root.get("error")
                    val msg = if (err is JSONObject) err.optString("message", "Erro de autenticação") else err.toString()
                    error(msg)
                }
                val resultObj = root.optJSONObject("result") ?: error("Resposta inválida do Stremio")
                val authKey = resultObj.optString("authKey", "")
                val userObj = resultObj.optJSONObject("user")
                val userEmail = userObj?.optString("email", email.trim()) ?: email.trim()
                val userId = userObj?.optString("_id", "") ?: ""

                if (authKey.isBlank()) {
                    error("E-mail ou senha incorretos")
                }

                StremioAuthResult(
                    authKey = authKey,
                    user = StremioUser(email = userEmail, id = userId)
                )
            }
        }
    }

    /**
     * Gets user's installed addons collection from Stremio cloud (https://api.strem.io/api/addonCollectionGet)
     */
    suspend fun getAddonCollection(authKey: String): Result<List<StremioAddonDescriptor>> = withContext(Dispatchers.IO) {
        kotlin.runCatching {
            val payload = JSONObject().apply {
                put("type", "addonCollectionGet")
                put("authKey", authKey.trim())
                put("update", true)
            }

            val request = Request.Builder()
                .url("$BASE_URL/api/addonCollectionGet")
                .post(payload.toString().toRequestBody(jsonMedia))
                .header("Content-Type", "application/json")
                .header("User-Agent", "CatFlix/1.0 (Android; Stremio Sync)")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code} ao buscar addons do Stremio")
                }
                val root = JSONObject(bodyStr)
                if (root.has("error") && !root.isNull("error")) {
                    val err = root.get("error")
                    val msg = if (err is JSONObject) err.optString("message", "Erro Stremio") else err.toString()
                    error(msg)
                }
                val resultObj = root.optJSONObject("result")
                val addonsArray = resultObj?.optJSONArray("addons") ?: JSONArray()
                val list = mutableListOf<StremioAddonDescriptor>()

                for (i in 0 until addonsArray.length()) {
                    val item = addonsArray.optJSONObject(i) ?: continue
                    val transportUrl = item.optString("transportUrl", "")
                    if (transportUrl.isBlank()) continue

                    val manifestObj = item.optJSONObject("manifest")
                    val manifest: AddonManifest? = if (manifestObj != null) {
                        kotlin.runCatching { AddonManifestParser.parse(transportUrl, manifestObj.toString()) }.getOrNull()
                    } else null

                    list.add(
                        StremioAddonDescriptor(
                            transportUrl = transportUrl,
                            transportName = item.optString("transportName", "http"),
                            manifest = manifest
                        )
                    )
                }
                list
            }
        }
    }

    /**
     * Saves user's installed addons collection back to Stremio cloud (https://api.strem.io/api/addonCollectionSet)
     */
    suspend fun setAddonCollection(
        authKey: String,
        descriptors: List<StremioAddonDescriptor>
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        kotlin.runCatching {
            val addonsArray = JSONArray()
            descriptors.forEach { desc ->
                val item = JSONObject().apply {
                    put("transportUrl", desc.transportUrl)
                    put("transportName", desc.transportName)
                    val m = desc.manifest
                    if (m != null) {
                        val mObj = JSONObject().apply {
                            put("id", m.id)
                            put("name", m.name)
                            put("version", m.version)
                            put("description", m.description)
                            if (!m.logoUrl.isNullOrBlank()) put("logo", m.logoUrl)
                            val typesArr = JSONArray()
                            m.types.forEach { typesArr.put(it) }
                            put("types", typesArr)
                        }
                        put("manifest", mObj)
                    }
                }
                addonsArray.put(item)
            }

            val payload = JSONObject().apply {
                put("type", "addonCollectionSet")
                put("authKey", authKey.trim())
                put("addons", addonsArray)
            }

            val request = Request.Builder()
                .url("$BASE_URL/api/addonCollectionSet")
                .post(payload.toString().toRequestBody(jsonMedia))
                .header("Content-Type", "application/json")
                .header("User-Agent", "CatFlix/1.0 (Android; Stremio Sync)")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code} ao salvar addons no Stremio")
                }
                val root = JSONObject(bodyStr)
                if (root.has("error") && !root.isNull("error")) {
                    val err = root.get("error")
                    val msg = if (err is JSONObject) err.optString("message", "Erro Stremio") else err.toString()
                    error(msg)
                }
                val resultObj = root.optJSONObject("result")
                resultObj?.optBoolean("success", true) ?: true
            }
        }
    }

    /* -------------------------------------------------------------------------- */
    /*                        DATASTORE (libraryItem e afins)                      */
    /* -------------------------------------------------------------------------- */

    private suspend fun postJson(path: String, payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$BASE_URL/api/$path")
            .post(payload.toString().toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")
            .header("User-Agent", "CatFlix/1.0 (Android; Stremio Sync)")
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("HTTP ${response.code} ao falar com o Stremio ($path)")
            }
            val root = if (bodyStr.isBlank()) JSONObject() else JSONObject(bodyStr)
            if (root.has("error") && !root.isNull("error")) {
                val err = root.opt("error")
                val msg = if (err is JSONObject) err.optString("message", "Erro Stremio") else err.toString()
                error(msg)
            }
            root
        }
    }

    /**
     * Lista os pares [id, mtime] de uma coleção do datastore.
     * Serve como assinatura barata para só baixar a coleção quando algo mudou.
     */
    suspend fun datastoreMeta(
        authKey: String,
        collection: String = "libraryItem"
    ): Result<List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        kotlin.runCatching {
            val payload = JSONObject().apply {
                put("authKey", authKey.trim())
                put("collection", collection)
            }
            val root = postJson("datastoreMeta", payload)
            val result = root.optJSONArray("result") ?: JSONArray()
            val out = ArrayList<Pair<String, String>>(result.length())
            for (i in 0 until result.length()) {
                val pair = result.optJSONArray(i) ?: continue
                val id = pair.optString(0, "")
                if (id.isBlank()) continue
                out.add(id to pair.optString(1, ""))
            }
            out
        }
    }

    /** Baixa itens de uma coleção do datastore. Com [all] = true ignora [ids] e traz tudo. */
    suspend fun datastoreGet(
        authKey: String,
        collection: String = "libraryItem",
        ids: List<String> = emptyList(),
        all: Boolean = false
    ): Result<List<StremioLibraryItem>> = withContext(Dispatchers.IO) {
        kotlin.runCatching {
            val payload = JSONObject().apply {
                put("authKey", authKey.trim())
                put("collection", collection)
                if (ids.isNotEmpty()) {
                    put("ids", JSONArray().apply { ids.forEach { put(it) } })
                }
                if (all) put("all", true)
            }
            val root = postJson("datastoreGet", payload)
            val result = root.optJSONArray("result") ?: JSONArray()
            val out = ArrayList<StremioLibraryItem>(result.length())
            for (i in 0 until result.length()) {
                val obj = result.optJSONObject(i) ?: continue
                val parsed = StremioLibraryItem.fromJson(obj)
                if (parsed.id.isNotBlank()) out.add(parsed)
            }
            out
        }
    }

    /** Grava (upsert) itens numa coleção do datastore. */
    suspend fun datastorePut(
        authKey: String,
        collection: String = "libraryItem",
        items: List<StremioLibraryItem>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        kotlin.runCatching {
            if (items.isEmpty()) return@runCatching
            val changes = JSONArray()
            items.forEach { changes.put(it.toJson()) }
            val payload = JSONObject().apply {
                put("authKey", authKey.trim())
                put("collection", collection)
                put("changes", changes)
            }
            postJson("datastorePut", payload)
            Unit
        }
    }

    companion object {
        private const val BASE_URL = "https://api.strem.io"

        @Volatile
        private var instance: StremioAccountApi? = null

        fun getInstance(): StremioAccountApi {
            return instance ?: synchronized(this) {
                instance ?: StremioAccountApi().also { instance = it }
            }
        }
    }
}
