package com.studioeaglestone.freelift.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.studioeaglestone.freelift.core.AppData
import com.studioeaglestone.freelift.core.AppDataCodec
import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.OneRepMaxRecord
import com.studioeaglestone.freelift.core.OneRepMaxSource
import com.studioeaglestone.freelift.core.SessionEntry
import com.studioeaglestone.freelift.core.WorkoutSession

/**
 * Stores workout data in a local SQLite database.
 *
 * History sessions and entries use normalized tables. Small app state is stored as one JSON row in
 * the meta table. Only changed sessions and programs are written on each save. Data saved by older
 * versions in SharedPreferences is moved into the database once on load.
 */
class AppDataStore(context: Context) {
    private val appContext = context.applicationContext
    private val legacyPrefs = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
    private val helper = DatabaseHelper(appContext)
    private var knownSessions: Map<Long, WorkoutSession> = emptyMap()
    private var knownPrograms: Map<String, String> = emptyMap()
    private var knownOneRepMaxes: Map<String, OneRepMaxRecord> = emptyMap()

    @Synchronized
    fun load(): AppData {
        val legacyJson = legacyPrefs.getString(LEGACY_KEY_DATA, null)
        if (legacyJson != null) {
            try {
                migrateLegacyPrefs(legacyJson)
            } catch (error: Exception) {
                Log.e(TAG, "Could not migrate old workout data", error)
                val decoded = runCatching { AppDataCodec.decode(legacyJson) }.getOrNull()
                if (decoded != null) {
                    // The database was not written. Keep the old data in memory and rebuild on next save.
                    knownSessions = emptyMap()
                    knownPrograms = emptyMap()
                    return decoded
                }
            }
        }
        val loaded = try {
            readAll()
        } catch (error: Exception) {
            Log.e(TAG, "Could not read workout database", error)
            throw error
        }
        knownSessions = loaded.history.associateBy { it.id }
        knownPrograms = loaded.customPrograms
        knownOneRepMaxes = loaded.oneRepMaxes
        return loaded
    }

    @Synchronized
    fun save(data: AppData) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            writeMeta(db, data)
            syncPrograms(db, data.customPrograms)
            syncHistory(db, data.history)
            syncOneRepMaxes(db, data.oneRepMaxes)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        knownPrograms = data.customPrograms
        knownSessions = data.history.associateBy { it.id }
        knownOneRepMaxes = data.oneRepMaxes
    }

    private fun migrateLegacyPrefs(legacyJson: String) {
        val decoded = runCatching { AppDataCodec.decode(legacyJson) }.getOrNull()
        if (decoded == null) {
            Log.e(TAG, "Could not decode old workout data")
            return
        }
        val db = helper.writableDatabase
        val hasData = db.rawQuery(
            "SELECT (SELECT COUNT(*) FROM $TABLE_META) + " +
                "(SELECT COUNT(*) FROM $TABLE_SESSIONS) + " +
                "(SELECT COUNT(*) FROM $TABLE_PROGRAMS) + " +
                "(SELECT COUNT(*) FROM $TABLE_ONE_REP_MAX)",
            null,
        ).use { cursor -> cursor.moveToFirst() && cursor.getLong(0) > 0L }
        if (!hasData) {
            writeFull(db, decoded)
        }
        legacyPrefs.edit().remove(LEGACY_KEY_DATA).apply()
    }

    private fun writeFull(db: SQLiteDatabase, data: AppData) {
        db.beginTransaction()
        try {
            db.delete(TABLE_SESSION_ENTRIES, null, null)
            db.delete(TABLE_SESSIONS, null, null)
            db.delete(TABLE_PROGRAMS, null, null)
            db.delete(TABLE_ONE_REP_MAX, null, null)
            writeMeta(db, data)
            for (record in data.oneRepMaxes.values) {
                insertOneRepMax(db, record)
            }
            for ((id, text) in data.customPrograms) {
                val values = ContentValues().apply {
                    put(COLUMN_PROGRAM_ID, id)
                    put(COLUMN_PROGRAM_TEXT, text)
                }
                db.insertOrThrow(TABLE_PROGRAMS, null, values)
            }
            for (session in data.history) {
                insertSession(db, session)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        knownPrograms = data.customPrograms
        knownSessions = data.history.associateBy { it.id }
        knownOneRepMaxes = data.oneRepMaxes
    }

    private fun syncOneRepMaxes(db: SQLiteDatabase, records: Map<String, OneRepMaxRecord>) {
        for (id in knownOneRepMaxes.keys - records.keys) {
            db.delete(TABLE_ONE_REP_MAX, "$COLUMN_ORM_EXERCISE_ID = ?", arrayOf(id))
        }
        for ((id, record) in records) {
            if (knownOneRepMaxes[id] == record) continue
            db.delete(TABLE_ONE_REP_MAX, "$COLUMN_ORM_EXERCISE_ID = ?", arrayOf(id))
            insertOneRepMax(db, record)
        }
    }

    private fun insertOneRepMax(db: SQLiteDatabase, record: OneRepMaxRecord) {
        val values = ContentValues().apply {
            put(COLUMN_ORM_EXERCISE_ID, record.exerciseId)
            put(COLUMN_ORM_WEIGHT_KG, record.weightKg)
            put(COLUMN_ORM_SOURCE, record.source.code)
            put(COLUMN_ORM_UPDATED_AT, record.updatedAt)
        }
        db.insertOrThrow(TABLE_ONE_REP_MAX, null, values)
    }

    private fun writeMeta(db: SQLiteDatabase, data: AppData) {
        // History, custom programs and 1RM records live in their own tables only.
        val state = data.copy(history = emptyList(), customPrograms = emptyMap(), oneRepMaxes = emptyMap())
        val values = ContentValues().apply {
            put(COLUMN_KEY, META_STATE)
            put(COLUMN_VALUE, AppDataCodec.encode(state))
        }
        db.insertWithOnConflict(TABLE_META, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun syncPrograms(db: SQLiteDatabase, programs: Map<String, String>) {
        val removed = knownPrograms.keys - programs.keys
        for (id in removed) {
            db.delete(TABLE_PROGRAMS, "$COLUMN_PROGRAM_ID = ?", arrayOf(id))
        }
        for ((id, text) in programs) {
            if (knownPrograms[id] == text) continue
            val values = ContentValues().apply {
                put(COLUMN_PROGRAM_ID, id)
                put(COLUMN_PROGRAM_TEXT, text)
            }
            db.insertWithOnConflict(TABLE_PROGRAMS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private fun syncHistory(db: SQLiteDatabase, history: List<WorkoutSession>) {
        val newIds = history.map { it.id }.toSet()
        for (id in knownSessions.keys - newIds) {
            db.delete(TABLE_SESSIONS, "$COLUMN_SESSION_ID = ?", arrayOf(id.toString()))
        }
        for (session in history) {
            if (knownSessions[session.id] == session) continue
            db.delete(TABLE_SESSIONS, "$COLUMN_SESSION_ID = ?", arrayOf(session.id.toString()))
            insertSession(db, session)
        }
    }

    private fun insertSession(db: SQLiteDatabase, session: WorkoutSession) {
        val values = ContentValues().apply {
            put(COLUMN_SESSION_ID, session.id)
            put(COLUMN_DAY_INDEX, session.dayIndex)
            put(COLUMN_DAY_TITLE, session.dayTitle)
            put(COLUMN_STARTED_AT, session.startedAt)
            put(COLUMN_FINISHED_AT, session.finishedAt)
            put(COLUMN_RECOVERY_WEEK, if (session.recoveryWeek) 1 else 0)
        }
        db.insertOrThrow(TABLE_SESSIONS, null, values)
        session.entries.forEachIndexed { position, entry -> insertEntry(db, session.id, position, entry) }
    }

    private fun insertEntry(db: SQLiteDatabase, sessionId: Long, position: Int, entry: SessionEntry) {
        val values = ContentValues().apply {
            put(COLUMN_SESSION_ID, sessionId)
            put(COLUMN_POSITION, position)
            put(COLUMN_EXERCISE_ID, entry.exerciseId)
            put(COLUMN_WEIGHT_KG, entry.weightKg)
            put(COLUMN_COMPLETED_SETS, entry.completedSets)
            put(COLUMN_TARGET_SETS, entry.targetSets)
            put(COLUMN_TARGET_REPS, entry.targetReps)
            put(COLUMN_FAILED, if (entry.failed) 1 else 0)
            put(COLUMN_NEXT_WEIGHT_KG, entry.nextWeightKg)
            put(COLUMN_DELOADED, if (entry.deloaded) 1 else 0)
            if (entry.exerciseNameKey != null) {
                put(COLUMN_EXERCISE_NAME_KEY, entry.exerciseNameKey)
            } else {
                putNull(COLUMN_EXERCISE_NAME_KEY)
            }
            put(COLUMN_EXERCISE_NAME, entry.exerciseName)
            put(COLUMN_EXERCISE_TYPE, entry.exerciseType.code)
            if (entry.nextTargetValue != null) {
                put(COLUMN_NEXT_TARGET_VALUE, entry.nextTargetValue)
            } else {
                putNull(COLUMN_NEXT_TARGET_VALUE)
            }
            if (entry.repsPerSet.isNotEmpty()) {
                put(COLUMN_REPS_PER_SET, entry.repsPerSet.joinToString(","))
            } else {
                putNull(COLUMN_REPS_PER_SET)
            }
            put(COLUMN_EXTRA_SETS, entry.extraSets.coerceAtLeast(0))
        }
        db.insertOrThrow(TABLE_SESSION_ENTRIES, null, values)
    }

    private fun readAll(): AppData {
        val db = helper.readableDatabase
        val stateJson = db.rawQuery(
            "SELECT $COLUMN_VALUE FROM $TABLE_META WHERE $COLUMN_KEY = ?",
            arrayOf(META_STATE),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        val base = if (stateJson != null) {
            runCatching { AppDataCodec.decode(stateJson) }.getOrNull()
                ?: AppData().also { Log.w(TAG, "Could not decode stored app state") }
        } else {
            AppData()
        }
        return base.copy(
            customPrograms = readPrograms(db),
            history = readHistory(db),
            oneRepMaxes = readOneRepMaxes(db),
        )
    }

    private fun readOneRepMaxes(db: SQLiteDatabase): Map<String, OneRepMaxRecord> {
        val records = LinkedHashMap<String, OneRepMaxRecord>()
        db.query(
            TABLE_ONE_REP_MAX,
            arrayOf(COLUMN_ORM_EXERCISE_ID, COLUMN_ORM_WEIGHT_KG, COLUMN_ORM_SOURCE, COLUMN_ORM_UPDATED_AT),
            null,
            null,
            null,
            null,
            COLUMN_ORM_EXERCISE_ID,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val record = OneRepMaxRecord(
                    exerciseId = cursor.getString(0),
                    weightKg = cursor.getDouble(1),
                    source = OneRepMaxSource.fromCode(cursor.getString(2)),
                    updatedAt = cursor.getLong(3),
                )
                if (record.weightKg > 0.0) records[record.exerciseId] = record
            }
        }
        return records
    }

    private fun readPrograms(db: SQLiteDatabase): Map<String, String> {
        val programs = LinkedHashMap<String, String>()
        db.query(
            TABLE_PROGRAMS,
            arrayOf(COLUMN_PROGRAM_ID, COLUMN_PROGRAM_TEXT),
            null,
            null,
            null,
            null,
            COLUMN_PROGRAM_ID,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                programs[cursor.getString(0)] = cursor.getString(1)
            }
        }
        return programs
    }

    private fun readHistory(db: SQLiteDatabase): List<WorkoutSession> {
        val entriesBySession = mutableMapOf<Long, MutableList<SessionEntry>>()
        db.query(
            TABLE_SESSION_ENTRIES,
            ENTRY_COLUMNS,
            null,
            null,
            null,
            null,
            "$COLUMN_SESSION_ID ASC, $COLUMN_POSITION ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val sessionId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_SESSION_ID))
                val entry = SessionEntry(
                    exerciseId = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EXERCISE_ID)),
                    weightKg = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_WEIGHT_KG)),
                    completedSets = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_COMPLETED_SETS)),
                    targetSets = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_TARGET_SETS)),
                    targetReps = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_TARGET_REPS)),
                    failed = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_FAILED)) != 0,
                    nextWeightKg = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_NEXT_WEIGHT_KG)),
                    deloaded = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_DELOADED)) != 0,
                    exerciseNameKey = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EXERCISE_NAME_KEY)),
                    exerciseName = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EXERCISE_NAME)),
                    exerciseType = ExerciseType.fromCode(
                        cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EXERCISE_TYPE)),
                    ),
                    nextTargetValue = cursor.getColumnIndexOrThrow(COLUMN_NEXT_TARGET_VALUE).let { index ->
                        if (cursor.isNull(index)) null else cursor.getInt(index)
                    },
                    repsPerSet = cursor.getColumnIndexOrThrow(COLUMN_REPS_PER_SET).let { index ->
                        if (cursor.isNull(index)) {
                            emptyList()
                        } else {
                            cursor.getString(index).split(",")
                                .mapNotNull { part -> part.trim().toIntOrNull() }
                                .filter { it > 0 }
                        }
                    },
                    extraSets = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_EXTRA_SETS)).coerceAtLeast(0),
                )
                entriesBySession.getOrPut(sessionId) { mutableListOf() } += entry
            }
        }

        val history = mutableListOf<WorkoutSession>()
        db.query(
            TABLE_SESSIONS,
            SESSION_COLUMNS,
            null,
            null,
            null,
            null,
            "$COLUMN_FINISHED_AT DESC, $COLUMN_SESSION_ID DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_SESSION_ID))
                history += WorkoutSession(
                    id = id,
                    dayIndex = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_DAY_INDEX)),
                    dayTitle = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DAY_TITLE)),
                    startedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_STARTED_AT)),
                    finishedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_FINISHED_AT)),
                    entries = entriesBySession[id].orEmpty(),
                    recoveryWeek = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_RECOVERY_WEEK)) != 0,
                )
            }
        }
        return history
    }

    private class DatabaseHelper(context: Context) :
        SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

        init {
            setWriteAheadLoggingEnabled(true)
        }

        override fun onConfigure(db: SQLiteDatabase) {
            super.onConfigure(db)
            db.setForeignKeyConstraintsEnabled(true)
        }

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE $TABLE_META ($COLUMN_KEY TEXT PRIMARY KEY, $COLUMN_VALUE TEXT NOT NULL)")
            db.execSQL(
                """
                CREATE TABLE $TABLE_PROGRAMS (
                    $COLUMN_PROGRAM_ID TEXT PRIMARY KEY,
                    $COLUMN_PROGRAM_TEXT TEXT NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE $TABLE_SESSIONS (
                    $COLUMN_SESSION_ID INTEGER PRIMARY KEY,
                    $COLUMN_DAY_INDEX INTEGER NOT NULL,
                    $COLUMN_DAY_TITLE TEXT NOT NULL,
                    $COLUMN_STARTED_AT INTEGER NOT NULL,
                    $COLUMN_FINISHED_AT INTEGER NOT NULL,
                    $COLUMN_RECOVERY_WEEK INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE $TABLE_SESSION_ENTRIES (
                    $COLUMN_SESSION_ID INTEGER NOT NULL,
                    $COLUMN_POSITION INTEGER NOT NULL,
                    $COLUMN_EXERCISE_ID TEXT NOT NULL,
                    $COLUMN_WEIGHT_KG REAL NOT NULL,
                    $COLUMN_COMPLETED_SETS INTEGER NOT NULL,
                    $COLUMN_TARGET_SETS INTEGER NOT NULL,
                    $COLUMN_TARGET_REPS INTEGER NOT NULL,
                    $COLUMN_FAILED INTEGER NOT NULL,
                    $COLUMN_NEXT_WEIGHT_KG REAL NOT NULL,
                    $COLUMN_DELOADED INTEGER NOT NULL,
                    $COLUMN_EXERCISE_NAME_KEY TEXT,
                    $COLUMN_EXERCISE_NAME TEXT NOT NULL,
                    $COLUMN_EXERCISE_TYPE TEXT NOT NULL,
                    $COLUMN_NEXT_TARGET_VALUE INTEGER,
                    $COLUMN_REPS_PER_SET TEXT,
                    $COLUMN_EXTRA_SETS INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY ($COLUMN_SESSION_ID, $COLUMN_POSITION),
                    FOREIGN KEY ($COLUMN_SESSION_ID) REFERENCES $TABLE_SESSIONS($COLUMN_SESSION_ID) ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX idx_sessions_finished_at ON $TABLE_SESSIONS($COLUMN_FINISHED_AT DESC)")
            db.execSQL(
                """
                CREATE TABLE $TABLE_ONE_REP_MAX (
                    $COLUMN_ORM_EXERCISE_ID TEXT PRIMARY KEY,
                    $COLUMN_ORM_WEIGHT_KG REAL NOT NULL,
                    $COLUMN_ORM_SOURCE TEXT NOT NULL,
                    $COLUMN_ORM_UPDATED_AT INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                db.execSQL(
                    "ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COLUMN_RECOVERY_WEEK INTEGER NOT NULL DEFAULT 0",
                )
            }
            if (oldVersion < 3) {
                db.execSQL("ALTER TABLE $TABLE_SESSION_ENTRIES ADD COLUMN $COLUMN_REPS_PER_SET TEXT")
                db.execSQL(
                    "ALTER TABLE $TABLE_SESSION_ENTRIES ADD COLUMN $COLUMN_EXTRA_SETS INTEGER NOT NULL DEFAULT 0",
                )
            }
            if (oldVersion < 4) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS $TABLE_ONE_REP_MAX (
                        $COLUMN_ORM_EXERCISE_ID TEXT PRIMARY KEY,
                        $COLUMN_ORM_WEIGHT_KG REAL NOT NULL,
                        $COLUMN_ORM_SOURCE TEXT NOT NULL,
                        $COLUMN_ORM_UPDATED_AT INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }
    }

    private companion object {
        const val TAG = "AppDataStore"
        const val DATABASE_NAME = "freelift.db"
        const val DATABASE_VERSION = 4

        const val LEGACY_PREFS_NAME = "workout_data"
        const val LEGACY_KEY_DATA = "data_json"

        const val TABLE_META = "meta"
        const val TABLE_PROGRAMS = "custom_programs"
        const val TABLE_SESSIONS = "sessions"
        const val TABLE_SESSION_ENTRIES = "session_entries"
        const val TABLE_ONE_REP_MAX = "one_rep_max"

        const val COLUMN_KEY = "key"
        const val COLUMN_VALUE = "value"
        const val META_STATE = "app_state"

        const val COLUMN_PROGRAM_ID = "id"
        const val COLUMN_PROGRAM_TEXT = "text"

        const val COLUMN_SESSION_ID = "session_id"
        const val COLUMN_POSITION = "position"
        const val COLUMN_DAY_INDEX = "day_index"
        const val COLUMN_DAY_TITLE = "day_title"
        const val COLUMN_STARTED_AT = "started_at"
        const val COLUMN_FINISHED_AT = "finished_at"
        const val COLUMN_RECOVERY_WEEK = "recovery_week"
        const val COLUMN_EXERCISE_ID = "exercise_id"
        const val COLUMN_WEIGHT_KG = "weight_kg"
        const val COLUMN_COMPLETED_SETS = "completed_sets"
        const val COLUMN_TARGET_SETS = "target_sets"
        const val COLUMN_TARGET_REPS = "target_reps"
        const val COLUMN_FAILED = "failed"
        const val COLUMN_NEXT_WEIGHT_KG = "next_weight_kg"
        const val COLUMN_DELOADED = "deloaded"
        const val COLUMN_EXERCISE_NAME_KEY = "exercise_name_key"
        const val COLUMN_EXERCISE_NAME = "exercise_name"
        const val COLUMN_EXERCISE_TYPE = "exercise_type"
        const val COLUMN_NEXT_TARGET_VALUE = "next_target_value"
        const val COLUMN_REPS_PER_SET = "reps_per_set"
        const val COLUMN_EXTRA_SETS = "extra_sets"
        const val COLUMN_ORM_EXERCISE_ID = "exercise_id"
        const val COLUMN_ORM_WEIGHT_KG = "weight_kg"
        const val COLUMN_ORM_SOURCE = "source"
        const val COLUMN_ORM_UPDATED_AT = "updated_at"

        val SESSION_COLUMNS = arrayOf(
            COLUMN_SESSION_ID,
            COLUMN_DAY_INDEX,
            COLUMN_DAY_TITLE,
            COLUMN_STARTED_AT,
            COLUMN_FINISHED_AT,
            COLUMN_RECOVERY_WEEK,
        )

        val ENTRY_COLUMNS = arrayOf(
            COLUMN_SESSION_ID,
            COLUMN_POSITION,
            COLUMN_EXERCISE_ID,
            COLUMN_WEIGHT_KG,
            COLUMN_COMPLETED_SETS,
            COLUMN_TARGET_SETS,
            COLUMN_TARGET_REPS,
            COLUMN_FAILED,
            COLUMN_NEXT_WEIGHT_KG,
            COLUMN_DELOADED,
            COLUMN_EXERCISE_NAME_KEY,
            COLUMN_EXERCISE_NAME,
            COLUMN_EXERCISE_TYPE,
            COLUMN_NEXT_TARGET_VALUE,
            COLUMN_REPS_PER_SET,
            COLUMN_EXTRA_SETS,
        )
    }
}
