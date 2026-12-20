package io.github.kamrul3288.networkinspector.data

/**
 * One HTTP call. Inserted when the request leaves (response fields null = in flight) and updated when the
 * response or the failure arrives. Headers are stored as "Name: value" lines (see HeaderCodec).
 * A body is either captured text ([requestBody]/[responseBody]) or, when it is binary, multipart or
 * one-shot, a short description in the matching *Note field.
 */
internal data class HttpTransaction(
    val id: Long = 0,
    val requestTime: Long,
    val method: String,
    val url: String,
    val host: String,
    val path: String,
    val screen: String? = null,
    val requestHeaders: String = "",
    val requestContentType: String? = null,
    val requestBody: String? = null,
    val requestBodyNote: String? = null,
    val requestBodySize: Long = 0,
    val requestBodyTruncated: Boolean = false,
    val responseCode: Int? = null,
    val responseMessage: String? = null,
    val protocol: String? = null,
    val responseHeaders: String? = null,
    val responseContentType: String? = null,
    val responseBody: String? = null,
    val responseBodyNote: String? = null,
    val responseBodySize: Long? = null,
    val responseBodyTruncated: Boolean = false,
    val durationMs: Long? = null,
    val error: String? = null,
    /** HTTP code of an earlier attempt OkHttp followed up on (e.g. 401 → token refreshed → retried). */
    val priorResponseCode: Int? = null,
) {
    val isFailed: Boolean get() = error != null || (responseCode ?: 0) >= 400
    val isPending: Boolean get() = error == null && responseCode == null
}

/** Light row for the list screen — never loads bodies. */
internal data class TransactionSummary(
    val id: Long,
    val requestTime: Long,
    val method: String,
    val host: String,
    val path: String,
    val screen: String?,
    val responseCode: Int?,
    val durationMs: Long?,
    val responseBodySize: Long?,
    val error: String?,
    val priorResponseCode: Int?,
) {
    val isFailed: Boolean get() = error != null || (responseCode ?: 0) >= 400
    val isPending: Boolean get() = error == null && responseCode == null
}
