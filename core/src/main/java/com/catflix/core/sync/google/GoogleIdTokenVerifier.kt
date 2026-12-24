package com.catflix.core.sync.google

import com.catflix.core.network.DohDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.concurrent.TimeUnit

data class GoogleIdentity(
    val subject: String,
    val email: String?,
    val emailVerified: Boolean,
    val displayName: String?,
    val avatarUrl: String?,
    val expiresAtMs: Long,
    val idToken: String
)

/**
 * Verifies Google ID tokens returned by Credential Manager / Google Sign-In:
 * RS256 signature against Google's public JWKS plus standard claim validation.
 * Used for local-first Google sign-in and as a guard before Supabase token exchange.
 */
class GoogleIdTokenVerifier(
    private val httpClient: OkHttpClient = DohDns.createOkHttpClient(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedKeys: List<GoogleJwk> = emptyList()
    @Volatile
    private var cachedAtMs: Long = 0L

    suspend fun verify(idToken: String, expectedAudience: String): Result<GoogleIdentity> =
        withContext(Dispatchers.IO) {
            try {
                val parts = idToken.split('.')
                if (parts.size != 3) {
                    return@withContext Result.failure(IllegalArgumentException("Malformed Google ID token."))
                }
                val decoder = Base64.getUrlDecoder()
                val header = json.parseToJsonElement(String(decoder.decode(parts[0]), Charsets.UTF_8)).jsonObject
                val claims = json.parseToJsonElement(String(decoder.decode(parts[1]), Charsets.UTF_8)).jsonObject
                val kid = header["kid"]?.jsonPrimitive?.content
                val alg = header["alg"]?.jsonPrimitive?.content
                if (alg != "RS256" || kid.isNullOrBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Unsupported Google ID token signing algorithm."))
                }

                val identity = validateClaims(claims, expectedAudience).copy(idToken = idToken)
                val keys = getSigningKeys()
                val jwk = keys.firstOrNull { it.kid == kid }
                    ?: return@withContext Result.failure(IllegalStateException("Google signing key not found for this token."))

                val signatureBytes = decoder.decode(parts[2])
                val publicKey = KeyFactory.getInstance("RSA").generatePublic(
                    RSAPublicKeySpec(
                        BigInteger(1, decoder.decode(jwk.n)),
                        BigInteger(1, decoder.decode(jwk.e))
                    )
                )
                val verifier = Signature.getInstance("SHA256withRSA")
                verifier.initVerify(publicKey)
                verifier.update("${parts[0]}.${parts[1]}".toByteArray(Charsets.US_ASCII))
                if (!verifier.verify(signatureBytes)) {
                    return@withContext Result.failure(IllegalStateException("Invalid Google ID token signature."))
                }

                Result.success(identity)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    internal fun validateClaims(
        claims: JsonObject,
        expectedAudience: String,
        nowMs: Long = clock()
    ): GoogleIdentity {
        val issuer = claims["iss"]?.jsonPrimitive?.content
        if (issuer != "accounts.google.com" && issuer != "https://accounts.google.com") {
            throw IllegalArgumentException("Unexpected Google token issuer.")
        }

        val audience = claims["aud"]?.jsonPrimitive?.content
        if (audience.isNullOrBlank() || audience != expectedAudience) {
            throw IllegalArgumentException("Google token was issued for a different app client.")
        }

        val expiresAtSec = claims["exp"]?.jsonPrimitive?.longOrNull
            ?: throw IllegalArgumentException("Google token is missing an expiration time.")
        val nowSec = nowMs / 1000L
        if (expiresAtSec <= nowSec) {
            throw IllegalArgumentException("Google token has expired. Please sign in again.")
        }

        val subject = claims["sub"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Google token is missing a subject.")
        val email = claims["email"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val emailVerified = claims["email_verified"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
            ?: claims["email_verified"]?.jsonPrimitive?.content?.equals("true", ignoreCase = true)
            ?: false

        return GoogleIdentity(
            subject = subject,
            email = email,
            emailVerified = emailVerified,
            displayName = claims["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
            avatarUrl = claims["picture"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
            expiresAtMs = expiresAtSec * 1000L,
            idToken = ""
        )
    }

    private suspend fun getSigningKeys(): List<GoogleJwk> {
        val now = clock()
        val cached = cachedKeys
        if (cached.isNotEmpty() && now - cachedAtMs < TimeUnit.HOURS.toMillis(1)) {
            return cached
        }
        val request = Request.Builder()
            .url("https://www.googleapis.com/oauth2/v3/certs")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Unable to load Google signing certificates [HTTP ${response.code}].")
            }
            val body = response.body?.string().orEmpty()
            val keys = json.parseToJsonElement(body).jsonObject["keys"]?.jsonArray
                ?.map { element ->
                    val obj = element.jsonObject
                    GoogleJwk(
                        kid = obj["kid"]?.jsonPrimitive?.content.orEmpty(),
                        n = obj["n"]?.jsonPrimitive?.content.orEmpty(),
                        e = obj["e"]?.jsonPrimitive?.content.orEmpty()
                    )
                }
                ?.filter { it.kid.isNotBlank() && it.n.isNotBlank() && it.e.isNotBlank() }
                .orEmpty()
            if (keys.isEmpty()) {
                throw IllegalStateException("Google signing certificate list was empty.")
            }
            cachedKeys = keys
            cachedAtMs = now
            return keys
        }
    }

    private data class GoogleJwk(val kid: String, val n: String, val e: String)
}
