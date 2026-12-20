package io.github.kamrul3288.networkinspector.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import io.github.kamrul3288.networkinspector.data.InspectorDatabase.Columns
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger

/**
 * Owns the inspector database. The file is deleted the first time the store opens it in a process, so every
 * cold start begins empty. Opening is lazy and happens on whichever thread touches the store first — an
 * OkHttp thread or the screens' background executor, never the main thread.
 *
 * Writes notify [addListener] listeners (on the writing thread) so the screens and the notification can
 * refresh.
 */
internal class TransactionStore(private val context: Context) {

    @Volatile var maxTransactions: Int = 500

    private val database: SQLiteDatabase by lazy {
        context.deleteDatabase(InspectorDatabase.NAME)
        InspectorDatabase(context).writableDatabase
    }
    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private val insertsSinceTrim = AtomicInteger()

    fun addListener(listener: () -> Unit) {
        listeners += listener
    }

    fun removeListener(listener: () -> Unit) {
        listeners -= listener
    }

    fun insert(transaction: HttpTransaction): Long {
        val id = database.insertOrThrow(Columns.TABLE, null, transaction.toValues())
        if (insertsSinceTrim.incrementAndGet() >= TRIM_EVERY) {
            insertsSinceTrim.set(0)
            trimTo(maxTransactions)
        }
        changed()
        return id
    }

    fun update(transaction: HttpTransaction) {
        database.update(Columns.TABLE, transaction.toValues(), "${Columns.ID} = ?", arrayOf(transaction.id.toString()))
        changed()
    }

    fun get(id: Long): HttpTransaction? =
        database.query(Columns.TABLE, null, "${Columns.ID} = ?", arrayOf(id.toString()), null, null, null).use {
            if (it.moveToFirst()) it.toTransaction() else null
        }

    /** Newest first, without bodies. */
    fun summaries(limit: Int? = null): List<TransactionSummary> =
        database.query(
            Columns.TABLE, Columns.SUMMARY, null, null, null, null, "${Columns.ID} DESC", limit?.toString(),
        ).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.toSummary()) }
        }

    fun count(): Int = longForQuery("SELECT COUNT(*) FROM ${Columns.TABLE}").toInt()

    fun failedCount(): Int = longForQuery(
        "SELECT COUNT(*) FROM ${Columns.TABLE} WHERE ${Columns.ERROR} IS NOT NULL OR ${Columns.RESPONSE_CODE} >= 400",
    ).toInt()

    fun clear() {
        database.delete(Columns.TABLE, null, null)
        changed()
    }

    fun trimTo(keep: Int) {
        database.execSQL(
            "DELETE FROM ${Columns.TABLE} WHERE ${Columns.ID} NOT IN " +
                "(SELECT ${Columns.ID} FROM ${Columns.TABLE} ORDER BY ${Columns.ID} DESC LIMIT $keep)",
        )
    }

    /** Tests only: the real store lives as long as the process. */
    fun close() = database.close()

    private fun changed() = listeners.forEach { runCatching(it) }

    private fun longForQuery(sql: String): Long =
        database.rawQuery(sql, null).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    private fun HttpTransaction.toValues() = ContentValues().apply {
        put(Columns.REQUEST_TIME, requestTime)
        put(Columns.METHOD, method)
        put(Columns.URL, url)
        put(Columns.HOST, host)
        put(Columns.PATH, path)
        put(Columns.SCREEN, screen)
        put(Columns.REQUEST_HEADERS, requestHeaders)
        put(Columns.REQUEST_CONTENT_TYPE, requestContentType)
        put(Columns.REQUEST_BODY, requestBody)
        put(Columns.REQUEST_BODY_NOTE, requestBodyNote)
        put(Columns.REQUEST_BODY_SIZE, requestBodySize)
        put(Columns.REQUEST_BODY_TRUNCATED, requestBodyTruncated)
        put(Columns.RESPONSE_CODE, responseCode)
        put(Columns.RESPONSE_MESSAGE, responseMessage)
        put(Columns.PROTOCOL, protocol)
        put(Columns.RESPONSE_HEADERS, responseHeaders)
        put(Columns.RESPONSE_CONTENT_TYPE, responseContentType)
        put(Columns.RESPONSE_BODY, responseBody)
        put(Columns.RESPONSE_BODY_NOTE, responseBodyNote)
        put(Columns.RESPONSE_BODY_SIZE, responseBodySize)
        put(Columns.RESPONSE_BODY_TRUNCATED, responseBodyTruncated)
        put(Columns.DURATION_MS, durationMs)
        put(Columns.ERROR, error)
        put(Columns.PRIOR_RESPONSE_CODE, priorResponseCode)
    }

    private fun Cursor.toTransaction() = HttpTransaction(
        id = long(Columns.ID)!!,
        requestTime = long(Columns.REQUEST_TIME)!!,
        method = string(Columns.METHOD)!!,
        url = string(Columns.URL)!!,
        host = string(Columns.HOST)!!,
        path = string(Columns.PATH)!!,
        screen = string(Columns.SCREEN),
        requestHeaders = string(Columns.REQUEST_HEADERS).orEmpty(),
        requestContentType = string(Columns.REQUEST_CONTENT_TYPE),
        requestBody = string(Columns.REQUEST_BODY),
        requestBodyNote = string(Columns.REQUEST_BODY_NOTE),
        requestBodySize = long(Columns.REQUEST_BODY_SIZE) ?: 0,
        requestBodyTruncated = long(Columns.REQUEST_BODY_TRUNCATED) == 1L,
        responseCode = long(Columns.RESPONSE_CODE)?.toInt(),
        responseMessage = string(Columns.RESPONSE_MESSAGE),
        protocol = string(Columns.PROTOCOL),
        responseHeaders = string(Columns.RESPONSE_HEADERS),
        responseContentType = string(Columns.RESPONSE_CONTENT_TYPE),
        responseBody = string(Columns.RESPONSE_BODY),
        responseBodyNote = string(Columns.RESPONSE_BODY_NOTE),
        responseBodySize = long(Columns.RESPONSE_BODY_SIZE),
        responseBodyTruncated = long(Columns.RESPONSE_BODY_TRUNCATED) == 1L,
        durationMs = long(Columns.DURATION_MS),
        error = string(Columns.ERROR),
        priorResponseCode = long(Columns.PRIOR_RESPONSE_CODE)?.toInt(),
    )

    private fun Cursor.toSummary() = TransactionSummary(
        id = long(Columns.ID)!!,
        requestTime = long(Columns.REQUEST_TIME)!!,
        method = string(Columns.METHOD)!!,
        host = string(Columns.HOST)!!,
        path = string(Columns.PATH)!!,
        screen = string(Columns.SCREEN),
        responseCode = long(Columns.RESPONSE_CODE)?.toInt(),
        durationMs = long(Columns.DURATION_MS),
        responseBodySize = long(Columns.RESPONSE_BODY_SIZE),
        error = string(Columns.ERROR),
        priorResponseCode = long(Columns.PRIOR_RESPONSE_CODE)?.toInt(),
    )

    private fun Cursor.string(column: String): String? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getString(it) }

    private fun Cursor.long(column: String): Long? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }

    private companion object {
        const val TRIM_EVERY = 25
    }
}
