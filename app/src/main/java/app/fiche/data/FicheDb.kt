package app.fiche.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Local SQLite database: imported decks, structured notes, FSRS cards, review logs, settings. */
class FicheDb(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) = createSchema(db)

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // v2: keep the original Anki fields so a package's field mapping can be adjusted later.
            db.execSQL("ALTER TABLE notes ADD COLUMN raw_fields TEXT")
            db.execSQL(CREATE_NOTE_TYPES)
        }
        if (oldVersion < 3) {
            // v3: per-field custom display names for extra-storage roles (superseded in v4).
            db.execSQL("ALTER TABLE note_types ADD COLUMN extra_labels TEXT NOT NULL DEFAULT '{}'")
        }
        if (oldVersion < 4) {
            // v4: user-defined custom fields (附加 split into several named fields) and disabled categories.
            db.execSQL("ALTER TABLE note_types ADD COLUMN custom_fields TEXT NOT NULL DEFAULT '[]'")
            db.execSQL("ALTER TABLE note_types ADD COLUMN disabled TEXT NOT NULL DEFAULT '{}'")
        }
        if (oldVersion < 5) {
            // v5: one-to-one field mapping; unmatched raw fields become their own custom fields.
            FicheMigration.v4ToV5(db)
        }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    companion object {
        const val NAME = "fiche.db"
        const val VERSION = 5

        private const val CREATE_NOTE_TYPES = """
            CREATE TABLE note_types(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                package TEXT NOT NULL,
                name TEXT NOT NULL,
                is_cloze INTEGER NOT NULL DEFAULT 0,
                fields TEXT NOT NULL DEFAULT '[]',
                layout TEXT NOT NULL DEFAULT 'FIELDS',
                roles TEXT NOT NULL DEFAULT '[]',
                custom_fields TEXT NOT NULL DEFAULT '[]',
                disabled TEXT NOT NULL DEFAULT '{}',
                UNIQUE(package, name)
            )
        """

        fun createSchema(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE decks(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE,
                    created_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE notes(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    guid TEXT NOT NULL UNIQUE,
                    note_type TEXT NOT NULL,
                    layout TEXT NOT NULL,
                    word TEXT NOT NULL DEFAULT '',
                    definition TEXT NOT NULL DEFAULT '',
                    translation TEXT NOT NULL DEFAULT '',
                    example TEXT NOT NULL DEFAULT '',
                    pronunciation TEXT NOT NULL DEFAULT '',
                    image TEXT NOT NULL DEFAULT '',
                    extras TEXT NOT NULL DEFAULT '[]',
                    raw_fields TEXT,
                    tags TEXT NOT NULL DEFAULT '',
                    created_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(CREATE_NOTE_TYPES.trimIndent())
            db.execSQL(
                """
                CREATE TABLE cards(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    note_id INTEGER NOT NULL REFERENCES notes(id) ON DELETE CASCADE,
                    deck_id INTEGER NOT NULL REFERENCES decks(id) ON DELETE CASCADE,
                    ord INTEGER NOT NULL DEFAULT 0,
                    state INTEGER NOT NULL DEFAULT 1,
                    step INTEGER NOT NULL DEFAULT 0,
                    stability REAL,
                    difficulty REAL,
                    due INTEGER NOT NULL,
                    last_review INTEGER,
                    reps INTEGER NOT NULL DEFAULT 0,
                    lapses INTEGER NOT NULL DEFAULT 0,
                    suspended INTEGER NOT NULL DEFAULT 0,
                    created_at INTEGER NOT NULL,
                    UNIQUE(note_id, ord)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX idx_cards_deck_due ON cards(deck_id, due)")
            db.execSQL(
                """
                CREATE TABLE revlogs(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    card_id INTEGER NOT NULL,
                    rating INTEGER NOT NULL,
                    state_before INTEGER NOT NULL,
                    state_after INTEGER NOT NULL,
                    stability REAL NOT NULL,
                    difficulty REAL NOT NULL,
                    due INTEGER NOT NULL,
                    duration_ms INTEGER,
                    reviewed_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX idx_revlogs_time ON revlogs(reviewed_at)")
            db.execSQL(
                """
                CREATE TABLE meta(
                    key TEXT PRIMARY KEY NOT NULL,
                    value TEXT NOT NULL
                )
                """.trimIndent()
            )
        }
    }
}
