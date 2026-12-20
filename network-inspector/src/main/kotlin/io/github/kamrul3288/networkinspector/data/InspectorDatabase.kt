package io.github.kamrul3288.networkinspector.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Plain framework SQLite (no Room): one table, and the file is deleted on every cold start, so there is
 * never a migration to write — and the library adds no database dependency to the host app.
 */
internal class InspectorDatabase(context: Context) :
    SQLiteOpenHelper(context, NAME, null, VERSION) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE ${Columns.TABLE} (
                ${Columns.ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                ${Columns.REQUEST_TIME} INTEGER NOT NULL,
                ${Columns.METHOD} TEXT NOT NULL,
                ${Columns.URL} TEXT NOT NULL,
                ${Columns.HOST} TEXT NOT NULL,
                ${Columns.PATH} TEXT NOT NULL,
                ${Columns.SCREEN} TEXT,
                ${Columns.REQUEST_HEADERS} TEXT NOT NULL,
                ${Columns.REQUEST_CONTENT_TYPE} TEXT,
                ${Columns.REQUEST_BODY} TEXT,
                ${Columns.REQUEST_BODY_NOTE} TEXT,
                ${Columns.REQUEST_BODY_SIZE} INTEGER NOT NULL,
                ${Columns.REQUEST_BODY_TRUNCATED} INTEGER NOT NULL,
                ${Columns.RESPONSE_CODE} INTEGER,
                ${Columns.RESPONSE_MESSAGE} TEXT,
                ${Columns.PROTOCOL} TEXT,
                ${Columns.RESPONSE_HEADERS} TEXT,
                ${Columns.RESPONSE_CONTENT_TYPE} TEXT,
                ${Columns.RESPONSE_BODY} TEXT,
                ${Columns.RESPONSE_BODY_NOTE} TEXT,
                ${Columns.RESPONSE_BODY_SIZE} INTEGER,
                ${Columns.RESPONSE_BODY_TRUNCATED} INTEGER NOT NULL,
                ${Columns.DURATION_MS} INTEGER,
                ${Columns.ERROR} TEXT,
                ${Columns.PRIOR_RESPONSE_CODE} INTEGER
            )
            """.trimIndent(),
        )
    }

    // The database never outlives a process, so an old version is simply rebuilt.
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = rebuild(db)

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = rebuild(db)

    private fun rebuild(db: SQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS ${Columns.TABLE}")
        onCreate(db)
    }

    internal object Columns {
        const val TABLE = "transactions"
        const val ID = "id"
        const val REQUEST_TIME = "request_time"
        const val METHOD = "method"
        const val URL = "url"
        const val HOST = "host"
        const val PATH = "path"
        const val SCREEN = "screen"
        const val REQUEST_HEADERS = "request_headers"
        const val REQUEST_CONTENT_TYPE = "request_content_type"
        const val REQUEST_BODY = "request_body"
        const val REQUEST_BODY_NOTE = "request_body_note"
        const val REQUEST_BODY_SIZE = "request_body_size"
        const val REQUEST_BODY_TRUNCATED = "request_body_truncated"
        const val RESPONSE_CODE = "response_code"
        const val RESPONSE_MESSAGE = "response_message"
        const val PROTOCOL = "protocol"
        const val RESPONSE_HEADERS = "response_headers"
        const val RESPONSE_CONTENT_TYPE = "response_content_type"
        const val RESPONSE_BODY = "response_body"
        const val RESPONSE_BODY_NOTE = "response_body_note"
        const val RESPONSE_BODY_SIZE = "response_body_size"
        const val RESPONSE_BODY_TRUNCATED = "response_body_truncated"
        const val DURATION_MS = "duration_ms"
        const val ERROR = "error"
        const val PRIOR_RESPONSE_CODE = "prior_response_code"

        val SUMMARY = arrayOf(
            ID, REQUEST_TIME, METHOD, HOST, PATH, SCREEN, RESPONSE_CODE, DURATION_MS, RESPONSE_BODY_SIZE, ERROR,
            PRIOR_RESPONSE_CODE,
        )
    }

    companion object {
        const val NAME = "network_inspector.db"
        const val VERSION = 1
    }
}
