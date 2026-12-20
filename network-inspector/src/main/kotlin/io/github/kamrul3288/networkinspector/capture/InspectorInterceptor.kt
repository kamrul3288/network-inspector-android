package io.github.kamrul3288.networkinspector.capture

import io.github.kamrul3288.networkinspector.InspectorConfig
import io.github.kamrul3288.networkinspector.data.HttpTransaction
import io.github.kamrul3288.networkinspector.data.TransactionStore
import io.github.kamrul3288.networkinspector.format.HeaderCodec
import io.github.kamrul3288.networkinspector.tracking.ScreenTracker
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Application interceptor (add it last). OkHttp's follow-ups — e.g. an Authenticator refreshing the token
 * after a 401 — happen below it, so one row shows the final request and response, and
 * [HttpTransaction.priorResponseCode] records the attempt that was followed up. The refresh call itself
 * goes through the same client and appears as its own row.
 *
 * Recording never breaks a call: every store or capture failure is swallowed.
 */
internal class InspectorInterceptor(
    private val store: TransactionStore,
    private val config: InspectorConfig,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val requestBody = runCatching { BodyCapture.request(request.body, config.maxBodyBytes) }
            .getOrElse { CapturedBody(note = "[request body could not be read: ${it.message}]") }

        var transaction = HttpTransaction(
            requestTime = System.currentTimeMillis(),
            method = request.method,
            url = request.url.toString(),
            host = request.url.host,
            path = request.url.encodedPath + (request.url.encodedQuery?.let { "?$it" } ?: ""),
            screen = ScreenTracker.current,
            requestHeaders = HeaderCodec.encode(request.headers),
            requestContentType = request.body?.contentType()?.toString(),
            requestBody = requestBody?.text,
            requestBodyNote = requestBody?.note,
            requestBodySize = requestBody?.size ?: 0,
            requestBodyTruncated = requestBody?.truncated ?: false,
        )
        runCatching { transaction = transaction.copy(id = store.insert(transaction)) }
        val recorded = transaction.id != 0L

        val startNs = System.nanoTime()
        val response = try {
            chain.proceed(request)
        } catch (e: IOException) {
            if (recorded) save(transaction.copy(durationMs = elapsedMs(startNs), error = e.toString()))
            throw e
        }

        if (recorded) {
            val tookMs = elapsedMs(startNs)
            val responseBody = runCatching { BodyCapture.response(response, config.maxBodyBytes) }
                .getOrElse { CapturedBody(note = "[response body could not be read: ${it.message}]") }
            save(
                transaction.copy(
                    // The request OkHttp finally sent (after a follow-up it carries the refreshed token).
                    requestHeaders = HeaderCodec.encode(response.request.headers),
                    responseCode = response.code,
                    responseMessage = response.message,
                    protocol = response.protocol.toString(),
                    responseHeaders = HeaderCodec.encode(response.headers),
                    responseContentType = response.body?.contentType()?.toString(),
                    responseBody = responseBody.text,
                    responseBodyNote = responseBody.note,
                    responseBodySize = responseBody.size,
                    responseBodyTruncated = responseBody.truncated,
                    durationMs = tookMs,
                    priorResponseCode = response.priorResponse?.code,
                ),
            )
        }
        return response
    }

    private fun save(transaction: HttpTransaction) {
        runCatching { store.update(transaction) }
    }

    private fun elapsedMs(startNs: Long) = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
}
