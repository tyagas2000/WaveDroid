package com.wavedroid.app.recognizer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Serializable
data class RecognizedSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val coverUrl: String? = null,
    val shazamUrl: String? = null,
    val recognizedAtMs: Long = System.currentTimeMillis()
)

@Singleton
class ShazamApiClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val uuid1 = UUID.randomUUID().toString().uppercase()
    private val uuid2 = UUID.randomUUID().toString()

    suspend fun recognize(
        signature: ShazamSignature,
        languageCode: String = "en"
    ): Result<RecognizedSong?> = withContext(Dispatchers.IO) {
        runCatching {
            val localeSegment = if (languageCode.startsWith("tr", ignoreCase = true)) "tr/TR" else "en/US"
            val url = "https://amp.shazam.com/discovery/v5/$localeSegment/android/-/tag/$uuid1/$uuid2" +
                "?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3"

            val nowMs = System.currentTimeMillis()
            val sampleMs = ((signature.numberSamples.toDouble() / signature.sampleRateHz.toDouble()) * 1000.0).toLong()
            val payload = JSONObject().apply {
                put(
                    "geolocation",
                    JSONObject().apply {
                        put("altitude", 100.0 + Random.nextDouble() * 400.0)
                        put("latitude", -45.0 + Random.nextDouble() * 90.0)
                        put("longitude", -90.0 + Random.nextDouble() * 180.0)
                    }
                )
                put(
                    "signature",
                    JSONObject().apply {
                        put("samplems", sampleMs.coerceAtLeast(1000L))
                        put("timestamp", nowMs)
                        put("uri", signature.encodeToUri())
                    }
                )
                put("timestamp", nowMs)
                put("timezone", TIMEZONES.random())
            }.toString()

            val request = Request.Builder()
                .url(url)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", USER_AGENTS.random())
                .header("Content-Language", if (languageCode.startsWith("tr", ignoreCase = true)) "tr_TR" else "en_US")
                .build()

            val body = okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Shazam HTTP ${response.code}")
                }
                response.body?.string().orEmpty()
            }

            parseResponseJson(body, json)
        }
    }

    companion object {
        private val USER_AGENTS = listOf(
            "Dalvik/2.1.0 (Linux; U; Android 14; Pixel 8 Build/AP1A.240405.002)",
            "Dalvik/2.1.0 (Linux; U; Android 13; SM-S918B Build/TP1A.220624.014)",
            "Dalvik/2.1.0 (Linux; U; Android 12; M2102J20SG Build/SKQ1.211006.001)"
        )

        private val TIMEZONES = listOf(
            "Europe/Istanbul",
            "Europe/London",
            "Europe/Berlin",
            "Europe/Paris",
            "America/New_York"
        )

        fun parseResponseJson(
            body: String,
            json: Json = Json { ignoreUnknownKeys = true }
        ): RecognizedSong? {
            if (body.isBlank()) return null
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
            val trackObj = root["track"] as? JsonObject ?: return null

            val title = trackObj["title"]?.jsonPrimitive?.content.orEmpty().trim()
            val artist = trackObj["subtitle"]?.jsonPrimitive?.content.orEmpty().trim()
            if (title.isBlank()) return null

            val key = trackObj["key"]?.jsonPrimitive?.content.orEmpty().ifBlank {
                "${artist}_${title}_${System.currentTimeMillis()}"
            }

            val images = trackObj["images"] as? JsonObject
            val coverUrl = images?.get("coverarthq")?.jsonPrimitive?.content
                ?: images?.get("coverart")?.jsonPrimitive?.content
                ?: images?.get("background")?.jsonPrimitive?.content

            val shazamUrl = trackObj["url"]?.jsonPrimitive?.content

            val album = extractAlbum(trackObj["sections"] as? JsonArray)

            return RecognizedSong(
                id = key,
                title = title,
                artist = artist.ifBlank { "Unknown Artist" },
                album = album,
                coverUrl = coverUrl,
                shazamUrl = shazamUrl,
                recognizedAtMs = System.currentTimeMillis()
            )
        }

        private fun extractAlbum(sections: JsonArray?): String? {
            if (sections == null) return null
            for (elem in sections) {
                val section = runCatching { elem.jsonObject }.getOrNull() ?: continue
                if (!section["type"]?.jsonPrimitive?.content.equals("SONG", ignoreCase = true)) continue
                val meta = section["metadata"] as? JsonArray ?: continue
                for (m in meta) {
                    val item = runCatching { m.jsonObject }.getOrNull() ?: continue
                    val metaTitle = item["title"]?.jsonPrimitive?.content.orEmpty()
                    if (metaTitle.equals("Album", ignoreCase = true) || metaTitle.equals("Albüm", ignoreCase = true)) {
                        return item["text"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    }
                }
            }
            return null
        }
    }
}
