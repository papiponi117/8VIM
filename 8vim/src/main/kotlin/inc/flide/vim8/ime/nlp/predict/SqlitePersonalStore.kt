package inc.flide.vim8.ime.nlp.predict

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Keeps the personal counts in a private SQLite database in the app's own storage. The
 * database holds three tables, and nothing else: words (word, count), the forms each word
 * was typed in (word, form, count) and word pairs (previous word, word, count), plus the
 * day of the last decay.
 *
 * [clear] closes the database and deletes its files ([Context.deleteDatabase] removes the
 * database, its journal and its write-ahead log), so cleared data cannot be read back.
 * It also deletes the database of the older word prediction ([LEGACY_DB_NAME]), which
 * learned single words without checking for password fields.
 *
 * All methods block: call them off the main thread.
 */
class SqlitePersonalStore(private val context: Context) : PersonalStore {
    private val lock = Any()
    private var helper: Helper? = null

    private fun db(): SQLiteDatabase = synchronized(lock) {
        (helper ?: Helper(context).also { helper = it }).writableDatabase
    }

    override fun load(): PersonalData = synchronized(lock) {
        val db = db()
        val forms = HashMap<String, HashMap<String, Float>>()
        db.rawQuery("SELECT word, form, count FROM forms", null).use { c ->
            while (c.moveToNext()) {
                forms.getOrPut(c.getString(0)) { HashMap() }[c.getString(1)] = c.getFloat(2)
            }
        }
        val words = HashMap<String, StoredWord>()
        db.rawQuery("SELECT word, count FROM words", null).use { c ->
            while (c.moveToNext()) {
                val word = c.getString(0)
                words[word] = StoredWord(c.getFloat(1), forms[word] ?: emptyMap())
            }
        }
        val pairs = HashMap<String, HashMap<String, Float>>()
        db.rawQuery("SELECT previous, word, count FROM pairs", null).use { c ->
            while (c.moveToNext()) {
                pairs.getOrPut(c.getString(0)) { HashMap() }[c.getString(1)] = c.getFloat(2)
            }
        }
        val lastDecay = db.rawQuery(
            "SELECT value FROM meta WHERE name = ?",
            arrayOf(META_LAST_DECAY_DAY)
        ).use { c -> if (c.moveToFirst()) c.getString(0).toLongOrNull() else null }
        PersonalData(words, pairs, lastDecay)
    }

    override fun saveWord(key: String, count: Float, forms: Map<String, Float>) {
        synchronized(lock) {
            val db = db()
            db.beginTransaction()
            try {
                db.insertWithOnConflict(
                    "words",
                    null,
                    ContentValues().apply {
                        put("word", key)
                        put("count", count)
                    },
                    SQLiteDatabase.CONFLICT_REPLACE
                )
                db.delete("forms", "word = ?", arrayOf(key))
                forms.forEach { (form, formCount) -> insertForm(db, key, form, formCount) }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    override fun savePair(previous: String, key: String, count: Float) {
        synchronized(lock) { insertPair(db(), previous, key, count) }
    }

    override fun replaceAll(data: PersonalData) {
        synchronized(lock) {
            val db = db()
            db.beginTransaction()
            try {
                db.delete("words", null, null)
                db.delete("forms", null, null)
                db.delete("pairs", null, null)
                data.words.forEach { (key, word) ->
                    db.insert(
                        "words",
                        null,
                        ContentValues().apply {
                            put("word", key)
                            put("count", word.count)
                        }
                    )
                    word.forms.forEach { (form, count) -> insertForm(db, key, form, count) }
                }
                data.pairs.forEach { (previous, next) ->
                    next.forEach { (key, count) -> insertPair(db, previous, key, count) }
                }
                data.lastDecayDay?.let {
                    db.insertWithOnConflict(
                        "meta",
                        null,
                        ContentValues().apply {
                            put("name", META_LAST_DECAY_DAY)
                            put("value", it.toString())
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    override fun clear() {
        synchronized(lock) {
            helper?.close()
            helper = null
            context.deleteDatabase(DB_NAME)
            context.deleteDatabase(LEGACY_DB_NAME)
        }
    }

    private fun insertForm(db: SQLiteDatabase, key: String, form: String, count: Float) {
        db.insertWithOnConflict(
            "forms",
            null,
            ContentValues().apply {
                put("word", key)
                put("form", form)
                put("count", count)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    private fun insertPair(db: SQLiteDatabase, previous: String, key: String, count: Float) {
        db.insertWithOnConflict(
            "pairs",
            null,
            ContentValues().apply {
                put("previous", previous)
                put("word", key)
                put("count", count)
            },
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    private class Helper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE words (word TEXT PRIMARY KEY, count REAL NOT NULL)")
            db.execSQL(
                "CREATE TABLE forms (word TEXT NOT NULL, form TEXT NOT NULL, " +
                    "count REAL NOT NULL, PRIMARY KEY (word, form))"
            )
            db.execSQL(
                "CREATE TABLE pairs (previous TEXT NOT NULL, word TEXT NOT NULL, " +
                    "count REAL NOT NULL, PRIMARY KEY (previous, word))"
            )
            db.execSQL("CREATE TABLE meta (name TEXT PRIMARY KEY, value TEXT NOT NULL)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    companion object {
        const val DB_NAME = "personal_words.db"

        /** Database of the older single-word prediction, replaced by this one. */
        const val LEGACY_DB_NAME = "word_frequency.db"
        private const val META_LAST_DECAY_DAY = "last_decay_day"
    }
}
