package com.rspmusic.app.data.remote

import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.util.concurrent.TimeUnit

class OkHttpDownloader private constructor(
    private val client: OkHttpClient
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val requestBody: RequestBody? = when {
            dataToSend != null -> dataToSend.toRequestBody(null)
            httpMethod.equals("POST", ignoreCase = true) ||
                httpMethod.equals("PUT", ignoreCase = true) -> ByteArray(0).toRequestBody(null)
            else -> null
        }

        val headersBuilder = Headers.Builder()
            .add("User-Agent", USER_AGENT)
            .add("Accept-Language", "en-US,en;q=0.9")

        headers.forEach { (key, values) ->
            if (!key.equals("User-Agent", ignoreCase = true)) {
                values.forEach { value ->
                    headersBuilder.add(key, value)
                }
            }
        }

        val okHttpRequest = okhttp3.Request.Builder()
            .url(url)
            .headers(headersBuilder.build())
            .method(httpMethod, requestBody)
            .build()

        client.newCall(okHttpRequest).execute().use { okResponse ->
            val responseCode = okResponse.code
            if (responseCode == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }

            val responseBodyString = okResponse.body?.string() ?: ""
            val latestUrl = okResponse.request.url.toString()
            val responseHeaders = mutableMapOf<String, List<String>>()
            for (name in okResponse.headers.names()) {
                responseHeaders[name] = okResponse.headers.values(name)
            }

            return Response(
                responseCode,
                okResponse.message,
                responseHeaders,
                responseBodyString,
                latestUrl
            )
        }
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

        @Volatile
        private var instance: OkHttpDownloader? = null

        fun getInstance(): OkHttpDownloader {
            return instance ?: synchronized(this) {
                instance ?: OkHttpDownloader(
                    OkHttpClient.Builder()
                        .readTimeout(30, TimeUnit.SECONDS)
                        .connectTimeout(20, TimeUnit.SECONDS)
                        .followRedirects(true)
                        .build()
                ).also { instance = it }
            }
        }
    }
}
