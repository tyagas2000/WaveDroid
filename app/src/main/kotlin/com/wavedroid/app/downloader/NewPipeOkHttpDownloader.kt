package com.wavedroid.app.downloader

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.net.URI

/**
 * Shared OkHttp-backed Downloader for NewPipe Extractor so metadata, search,
 * playlists, and stream resolution reuse HTTP/2 connections and local cookies.
 */
class NewPipeOkHttpDownloader(
    private val client: OkHttpClient,
    private val cookieHeaderProvider: () -> String? = { null }
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val bodyBytes = request.dataToSend()

        val builder = okhttp3.Request.Builder().url(url)

        when {
            httpMethod.equals("POST", ignoreCase = true) -> {
                builder.post((bodyBytes ?: ByteArray(0)).toRequestBody(null))
            }
            httpMethod.equals("HEAD", ignoreCase = true) -> {
                builder.head()
            }
            else -> {
                val body = bodyBytes?.toRequestBody(null)
                builder.method(httpMethod, body)
            }
        }

        var hasUserAgent = false
        var hasCookie = false
        request.headers().forEach { (key, values) ->
            if (key.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            if (key.equals("Cookie", ignoreCase = true)) hasCookie = true
            if (values.isNotEmpty()) {
                builder.removeHeader(key)
                values.forEach { value ->
                    builder.addHeader(key, value)
                }
            }
        }

        if (!hasUserAgent) {
            builder.header("User-Agent", DEFAULT_USER_AGENT)
        }

        val host = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
        val isYouTubeHost = host.contains("youtube.com", ignoreCase = true) ||
            host.contains("youtu.be", ignoreCase = true) ||
            host.contains("youtubei.googleapis.com", ignoreCase = true)
        if (isYouTubeHost && !hasCookie) {
            cookieHeaderProvider()?.takeIf { it.isNotBlank() }?.let { rawCookie ->
                builder.header("Cookie", rawCookie)
            }
        }

        client.newCall(builder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }
            val responseBody = response.body?.string()
            val latestUrl = response.request.url.toString()
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                responseBody,
                latestUrl
            )
        }
    }

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
    }
}
