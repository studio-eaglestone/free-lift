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
    fun clear()
}

/** SQLite cache for the remote language catalogue, downloaded packs, and their templates. */
class SqliteLanguagePackStore(context: Context) : LanguagePackStore {
    private val helper = Helper(context.applicationContext)

    override fun loadCatalogue(): StoredCatalogue {
        val db = helper.readableDatabase
        val templatesByLocale = linkedMapOf<String, MutableList<RemoteTemplateEntry>>()
        db.query(
            TABLE_CATALOGUE_TEMPLATES,
            arrayOf(COLUMN_LOCALE, COLUMN_TEMPLATE_ID, COLUMN_FILE_NAME, COLUMN_SHA, COLUMN_SIZE_BYTES),
            null,
            null,
            null,
            null,
            "$COLUMN_LOCALE, $COLUMN_TEMPLATE_ID",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                templatesByLocale.getOrPut(cursor.getString(0)) { mutableListOf() } += RemoteTemplateEntry(
                    templateId = cursor.getString(1),
                    fileName = cursor.getString(2),
                    sha = cursor.getString(3),
                    sizeBytes = cursor.getLong(4),
                )
            }
        }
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
                val locale = cursor.getString(0)
                entries += RemotePackEntry(
                    locale = locale,
                    fileName = cursor.getString(1),
                    sha = cursor.getString(2),
                    sizeBytes = cursor.getLong(3),
                    templates = templatesByLocale[locale].orEmpty(),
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
            db.delete(TABLE_CATALOGUE_TEMPLATES, null, null)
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
                for (template in entry.templates) {
                    val templateValues = ContentValues().apply {
                        put(COLUMN_LOCALE, entry.locale)
                        put(COLUMN_TEMPLATE_ID, template.templateId)
                        put(COLUMN_FILE_NAME, template.fileName)
                        put(COLUMN_SHA, template.sha)
                        put(COLUMN_SIZE_BYTES, template.sizeBytes)
                    }
                    db.insertOrThrow(TABLE_CATALOGUE_TEMPLATES, null, templateValues)
                }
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
        val db = helper.readableDatabase
        val templatesByLocale = linkedMapOf<String, MutableMap<String, StoredTemplate>>()
        db.query(
            TABLE_DOWNLOADED_TEMPLATES,
            arrayOf(
                COLUMN_LOCALE,
                COLUMN_TEMPLATE_ID,
                COLUMN_FILE_NAME,
                COLUMN_SHA,
                COLUMN_SIZE_BYTES,
                COLUMN_TEXT,
            ),
            null,
            null,
            null,
            null,
            "$COLUMN_LOCALE, $COLUMN_TEMPLATE_ID",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val locale = cursor.getString(0)
                val templateId = cursor.getString(1)
                templatesByLocale.getOrPut(locale) { linkedMapOf() }[templateId] = StoredTemplate(
                    templateId = templateId,
                    fileName = cursor.getString(2),
                    sha = cursor.getString(3),
                    sizeBytes = cursor.getLong(4),
                    text = cursor.getString(5),
                )
            }
        }
        val result = mutableListOf<StoredDownload>()
        db.query(
            TABLE_DOWNLOADS,
            arrayOf(COLUMN_LOCALE, COLUMN_FILE_NAME, COLUMN_SHA, COLUMN_SIZE_BYTES, COLUMN_JSON, COLUMN_DOWNLOADED_AT),
            null,
            null,
            null,
            null,
            COLUMN_LOCALE,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val locale = cursor.getString(0)
                result += StoredDownload(
                    locale = locale,
                    fileName = cursor.getString(1),
                    sha = cursor.getString(2),
                    sizeBytes = cursor.getLong(3),
                    json = cursor.getString(4),
                    downloadedAt = cursor.getLong(5),
                    templates = templatesByLocale[locale].orEmpty(),
                )
            }
        }
        return result
    }

    override fun saveDownload(download: StoredDownload) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put(COLUMN_LOCALE, download.locale)
                put(COLUMN_FILE_NAME, download.fileName)
                put(COLUMN_SHA, download.sha)
                put(COLUMN_SIZE_BYTES, download.sizeBytes)
                put(COLUMN_JSON, download.json)
                put(COLUMN_DOWNLOADED_AT, download.downloadedAt)
            }
            db.insertWithOnConflict(
                TABLE_DOWNLOADS,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            db.delete(TABLE_DOWNLOADED_TEMPLATES, "$COLUMN_LOCALE = ?", arrayOf(download.locale))
            for (template in download.templates.values) {
                val templateValues = ContentValues().apply {
                    put(COLUMN_LOCALE, download.locale)
                    put(COLUMN_TEMPLATE_ID, template.templateId)
                    put(COLUMN_FILE_NAME, template.fileName)
                    put(COLUMN_SHA, template.sha)
                    put(COLUMN_SIZE_BYTES, template.sizeBytes)
                    put(COLUMN_TEXT, template.text)
                }
                db.insertOrThrow(TABLE_DOWNLOADED_TEMPLATES, null, templateValues)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun deleteDownload(locale: String) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_DOWNLOADED_TEMPLATES, "$COLUMN_LOCALE = ?", arrayOf(locale))
            db.delete(TABLE_DOWNLOADS, "$COLUMN_LOCALE = ?", arrayOf(locale))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun clear() {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_DOWNLOADED_TEMPLATES, null, null)
            db.delete(TABLE_DOWNLOADS, null, null)
            db.delete(TABLE_CATALOGUE_TEMPLATES, null, null)
            db.delete(TABLE_CATALOGUE, null, null)
            db.delete(TABLE_META, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private class Helper(context: Context) :
        SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

        init {
            setWriteAheadLoggingEnabled(true)
        }

        override fun onCreate(db: SQLiteDatabase) {
            createSchema(db)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Language pack cache is disposable. Recreate it when the schema or pack layout changes.
            db.execSQL("DROP TABLE IF EXISTS $TABLE_CATALOGUE_TEMPLATES")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_CATALOGUE")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_META")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_DOWNLOADED_TEMPLATES")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_DOWNLOADS")
            createSchema(db)
        }

        private fun createSchema(db: SQLiteDatabase) {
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
                """
                CREATE TABLE $TABLE_CATALOGUE_TEMPLATES (
                    $COLUMN_LOCALE TEXT NOT NULL,
                    $COLUMN_TEMPLATE_ID TEXT NOT NULL,
                    $COLUMN_FILE_NAME TEXT NOT NULL,
                    $COLUMN_SHA TEXT NOT NULL,
                    $COLUMN_SIZE_BYTES INTEGER NOT NULL,
                    PRIMARY KEY ($COLUMN_LOCALE, $COLUMN_TEMPLATE_ID)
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
            db.execSQL(
                """
                CREATE TABLE $TABLE_DOWNLOADED_TEMPLATES (
                    $COLUMN_LOCALE TEXT NOT NULL,
                    $COLUMN_TEMPLATE_ID TEXT NOT NULL,
                    $COLUMN_FILE_NAME TEXT NOT NULL,
                    $COLUMN_SHA TEXT NOT NULL,
                    $COLUMN_SIZE_BYTES INTEGER NOT NULL,
                    $COLUMN_TEXT TEXT NOT NULL,
                    PRIMARY KEY ($COLUMN_LOCALE, $COLUMN_TEMPLATE_ID)
                )
                """.trimIndent(),
            )
        }
    }

    private companion object {
        const val DATABASE_NAME = "language_packs.db"
        const val DATABASE_VERSION = 2
        const val TABLE_CATALOGUE = "catalogue"
        const val TABLE_CATALOGUE_TEMPLATES = "catalogue_templates"
        const val TABLE_META = "meta"
        const val TABLE_DOWNLOADS = "downloads"
        const val TABLE_DOWNLOADED_TEMPLATES = "downloaded_templates"
        const val COLUMN_LOCALE = "locale"
        const val COLUMN_TEMPLATE_ID = "template_id"
        const val COLUMN_FILE_NAME = "file_name"
        const val COLUMN_SHA = "sha"
        const val COLUMN_SIZE_BYTES = "size_bytes"
        const val COLUMN_LISTED_AT = "listed_at"
        const val COLUMN_DOWNLOADED_AT = "downloaded_at"
        const val COLUMN_JSON = "json"
        const val COLUMN_TEXT = "text"
        const val COLUMN_KEY = "key"
        const val COLUMN_VALUE = "value"
        const val META_LAST_CHECKED_AT = "last_checked_at"
    }
}
