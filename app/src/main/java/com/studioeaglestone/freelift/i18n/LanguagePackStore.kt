package com.studioeaglestone.freelift.i18n

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

interface LanguagePackStore {
    fun loadCatalogue(): StoredCatalogue
    fun replaceCatalogue(entries: List<RemotePackEntry>, checkedAt: Long)
    fun loadDownloads(): List<StoredDownload>
    fun saveDownload(download: StoredDownload)
    fun deleteDownload(locale: String)
}

/** SQLite cache for the remote language catalogue and downloaded packs. */
class SqliteLanguagePackStore(context: Context) : LanguagePackStore {
    private val helper = Helper(context.applicationContext)

    override fun loadCatalogue(): StoredCatalogue {
        val db = helper.readableDatabase
        val entries = mutableListOf<RemotePackEntry>()
        db.query(
            TABLE_CATALOGUE,
            arrayOf(COLUMN_LOCALE, COLUMN_FILE_NAME, COLUMN_SHA, COLUMN_SIZE_BYTES),
            null,
            null,
            null,
            null,
            COLUMN_LOCALE,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                entries += RemotePackEntry(
                    locale = cursor.getString(0),
                    fileName = cursor.getString(1),
                    sha = cursor.getString(2),
                    sizeBytes = cursor.getLong(3),
                )
            }
        }
        val lastCheckedAt = db.rawQuery(
            "SELECT $COLUMN_VALUE FROM $TABLE_META WHERE $COLUMN_KEY = ?",
            arrayOf(META_LAST_CHECKED_AT),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0).toLongOrNull() else null }
        return StoredCatalogue(entries = entries, lastCheckedAt = lastCheckedAt)
    }

    override fun replaceCatalogue(entries: List<RemotePackEntry>, checkedAt: Long) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_CATALOGUE, null, null)
            for (entry in entries) {
                val values = ContentValues().apply {
                    put(COLUMN_LOCALE, entry.locale)
                    put(COLUMN_FILE_NAME, entry.fileName)
                    put(COLUMN_SHA, entry.sha)
                    put(COLUMN_SIZE_BYTES, entry.sizeBytes)
                    put(COLUMN_LISTED_AT, checkedAt)
                }
                db.insertOrThrow(TABLE_CATALOGUE, null, values)
            }
            val meta = ContentValues().apply {
                put(COLUMN_KEY, META_LAST_CHECKED_AT)
                put(COLUMN_VALUE, checkedAt.toString())
            }
            db.insertWithOnConflict(TABLE_META, null, meta, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun loadDownloads(): List<StoredDownload> {
        val result = mutableListOf<StoredDownload>()
        helper.readableDatabase.query(
            TABLE_DOWNLOADS,
            arrayOf(COLUMN_LOCALE, COLUMN_FILE_NAME, COLUMN_SHA, COLUMN_SIZE_BYTES, COLUMN_JSON, COLUMN_DOWNLOADED_AT),
            null,
            null,
            null,
            null,
            COLUMN_LOCALE,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += StoredDownload(
                    locale = cursor.getString(0),
                    fileName = cursor.getString(1),
                    sha = cursor.getString(2),
                    sizeBytes = cursor.getLong(3),
                    json = cursor.getString(4),
                    downloadedAt = cursor.getLong(5),
                )
            }
        }
        return result
    }

    override fun saveDownload(download: StoredDownload) {
        val values = ContentValues().apply {
            put(COLUMN_LOCALE, download.locale)
            put(COLUMN_FILE_NAME, download.fileName)
            put(COLUMN_SHA, download.sha)
            put(COLUMN_SIZE_BYTES, download.sizeBytes)
            put(COLUMN_JSON, download.json)
            put(COLUMN_DOWNLOADED_AT, download.downloadedAt)
        }
        helper.writableDatabase.insertWithOnConflict(
            TABLE_DOWNLOADS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    override fun deleteDownload(locale: String) {
        helper.writableDatabase.delete(TABLE_DOWNLOADS, "$COLUMN_LOCALE = ?", arrayOf(locale))
    }

    private class Helper(context: Context) :
        SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

        init {
            setWriteAheadLoggingEnabled(true)
        }

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE_CATALOGUE (
                    $COLUMN_LOCALE TEXT PRIMARY KEY,
                    $COLUMN_FILE_NAME TEXT NOT NULL,
                    $COLUMN_SHA TEXT NOT NULL,
                    $COLUMN_SIZE_BYTES INTEGER NOT NULL,
                    $COLUMN_LISTED_AT INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE TABLE $TABLE_META ($COLUMN_KEY TEXT PRIMARY KEY, $COLUMN_VALUE TEXT NOT NULL)",
            )
            db.execSQL(
                """
                CREATE TABLE $TABLE_DOWNLOADS (
                    $COLUMN_LOCALE TEXT PRIMARY KEY,
                    $COLUMN_FILE_NAME TEXT NOT NULL,
                    $COLUMN_SHA TEXT NOT NULL,
                    $COLUMN_SIZE_BYTES INTEGER NOT NULL,
                    $COLUMN_JSON TEXT NOT NULL,
                    $COLUMN_DOWNLOADED_AT INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Version 1 is the first language cache schema.
        }
    }

    private companion object {
        const val DATABASE_NAME = "language_packs.db"
        const val DATABASE_VERSION = 1
        const val TABLE_CATALOGUE = "catalogue"
        const val TABLE_META = "meta"
        const val TABLE_DOWNLOADS = "downloads"
        const val COLUMN_LOCALE = "locale"
        const val COLUMN_FILE_NAME = "file_name"
        const val COLUMN_SHA = "sha"
        const val COLUMN_SIZE_BYTES = "size_bytes"
        const val COLUMN_LISTED_AT = "listed_at"
        const val COLUMN_DOWNLOADED_AT = "downloaded_at"
        const val COLUMN_JSON = "json"
        const val COLUMN_KEY = "key"
        const val COLUMN_VALUE = "value"
        const val META_LAST_CHECKED_AT = "last_checked_at"
    }
}
