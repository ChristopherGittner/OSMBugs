package org.gittner.osmbugs.data.net

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.IOException
import org.gittner.osmbugs.BuildConfig
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The server answered, but with an error */
class HttpException(val code: Int, message: String) : IOException("HTTP $code $message".trim())

/** The visible part of the map is too large for the server */
class AreaTooLargeException : IOException()

/** The operators of the OpenStreetMap services require that an app identifies itself */
private const val USER_AGENT = "OsmBugs/${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})"

private val userAgent = Interceptor {
    it.proceed(it.request().newBuilder().header("User-Agent", USER_AGENT).build())
}

fun createHttpClient(): OkHttpClient =
    OkHttpClient.Builder()
        .addInterceptor(userAgent)
        .connectTimeout(20, TimeUnit.SECONDS)
        // Osmose and Overpass can take a while to answer
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

/** Runs the request and returns the body. Everything but a successful answer is thrown as an [IOException]. */
suspend fun OkHttpClient.fetch(request: Request): String =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        val body = it.body.string()
                        if (!it.isSuccessful) throw HttpException(it.code, it.message)
                        body
                    }
                }
                result.fold(continuation::resume, continuation::resumeWithException)
            }
        })
    }
