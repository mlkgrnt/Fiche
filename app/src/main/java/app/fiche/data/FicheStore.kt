package app.fiche.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import app.fiche.render.CardDirection
import app.fiche.render.CardLayout
import app.fiche.render.ChoiceContent
import app.fiche.render.ChoiceOption
import app.fiche.render.ChoiceSpec
import app.fiche.render.CustomField
import app.fiche.render.ExtraField
import app.fiche.render.FieldMapping
import app.fiche.render.FieldRole
import app.fiche.render.FieldTarget
import app.fiche.render.NoteContent
import app.fiche.srs.CardState
import app.fiche.srs.Rating
import app.fiche.srs.ReviewLog
import app.fiche.srs.SrsCard
import org.json.JSONArray
import org.json.JSONObject

/** All reads and writes on [FicheDb]. Call from a background thread. */
class FicheStore(private val helper: FicheDb) {

    private val db: SQLiteDatabase get() = helper.writableDatabase

    // ------------------------------------------------------------------ decks & queue

    fun decks(now: Long): List<DeckSummary> {
        val sql = """
            SELECT d.id, d.name,
                   COUNT(c.id) AS total,
                   COALESCE(SUM(CASE WHEN c.suspended = 0 AND c.due <= ? THEN 1 ELSE 0 END), 0) AS due,
                   COALESCE(SUM(CASE WHEN c.suspended = 0 AND c.due <= ? AND c.stability IS NULL THEN 1 ELSE 0 END), 0) AS fresh
            FROM decks d JOIN cards c ON c.deck_id = d.id
            GROUP BY d.id
            HAVING total > 0
            ORDER BY d.name COLLATE NOCASE
        """.trimIndent()
        val out = ArrayList<DeckSummary>()
        db.rawQuery(sql, arrayOf(now.toString(), now.toString())).use { c ->
            while (c.moveToNext()) {
                out.add(
                    DeckSummary(
                        id = c.getLong(0),
                        name = c.getString(1),
                        total = c.getInt(2),
                        due = c.getInt(3),
                        newCards = c.getInt(4),
                    )
                )
            }
        }
        return out
    }

    fun deckName(deckId: Long): String? =
        db.rawQuery("SELECT name FROM decks WHERE id = ?", arrayOf(deckId.toString())).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    /**
     * Deck holding the due card that became due most recently (largest due timestamp ≤ now,
     * newest card first on ties). Used to scroll the home list to the freshest due deck on launch.
     *
     * Only cards that have been reviewed at least once ([last_review] set) count: brand-new and
     * freshly reset cards share the import / reset time as their due stamp, which would otherwise
     * mark a deck that was never studied as 最新到期.
     */
    fun newestDueDeckId(now: Long): Long? =
        db.rawQuery(
            """
            SELECT c.deck_id FROM cards c
            WHERE c.suspended = 0 AND c.due <= ? AND c.last_review IS NOT NULL
            ORDER BY c.due DESC, c.id DESC
            LIMIT 1
            """.trimIndent(),
            arrayOf(now.toString()),
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }

    fun deckCount(): Int =
        db.rawQuery("SELECT COUNT(*) FROM decks", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun noteCount(): Int =
        db.rawQuery("SELECT COUNT(*) FROM notes", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun cardCount(): Int =
        db.rawQuery("SELECT COUNT(*) FROM cards", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun dueCards(deckId: Long, now: Long): List<StudyCard> {
        val sql = """
            SELECT c.id, c.note_id, c.deck_id, c.ord, c.state, c.step, c.stability, c.difficulty,
                   c.due, c.last_review, c.reps, c.lapses,
                   n.layout, n.word, n.definition, n.translation, n.example, n.pronunciation, n.image,
                   n.extras, n.choice, n.tags, n.note_type
            FROM cards c JOIN notes n ON n.id = c.note_id
            WHERE c.deck_id = ? AND c.suspended = 0 AND c.due <= ?
            ORDER BY c.due ASC, c.id ASC
        """.trimIndent()
        val out = ArrayList<StudyCard>()
        db.rawQuery(sql, arrayOf(deckId.toString(), now.toString())).use { c ->
            while (c.moveToNext()) {
                out.add(
                    StudyCard(
                        cardId = c.getLong(0),
                        noteId = c.getLong(1),
                        deckId = c.getLong(2),
                        ord = c.getInt(3),
                        srs = SrsCard(
                            state = CardState.of(c.getInt(4)),
                            step = c.getInt(5),
                            stability = if (c.isNull(6)) null else c.getDouble(6),
                            difficulty = if (c.isNull(7)) null else c.getDouble(7),
                            dueMs = c.getLong(8),
                            lastReviewMs = if (c.isNull(9)) null else c.getLong(9),
                            reps = c.getInt(10),
                            lapses = c.getInt(11),
                        ),
                        content = NoteContent(
                            layout = CardLayout.valueOf(c.getString(12)),
                            word = c.getString(13),
                            definition = c.getString(14),
                            translation = c.getString(15),
                            example = c.getString(16),
                            pronunciation = c.getString(17),
                            image = c.getString(18),
                            extras = decodeExtras(c.getString(19)),
                            choice = decodeChoice(c.getString(20)),
                        ),
                        tags = splitTags(c.getString(21)),
                        noteType = c.getString(22),
                    )
                )
            }
        }
        return out
    }

    fun recordReview(cardId: Long, srs: SrsCard, log: ReviewLog) {
        db.beginTransaction()
        try {
            db.update("cards", cardValues(srs), "id = ?", arrayOf(cardId.toString()))
            val logValues = ContentValues().apply {
                put("card_id", cardId)
                put("rating", log.rating.value)
                put("state_before", log.stateBefore.value)
                put("state_after", log.stateAfter.value)
                put("stability", log.stability)
                put("difficulty", log.difficulty)
                put("due", log.dueMs)
                if (log.durationMs == null) putNull("duration_ms") else put("duration_ms", log.durationMs)
                put("reviewed_at", log.reviewedAtMs)
            }
            db.insert("revlogs", null, logValues)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Every card of a deck with its schedule, used by the deck-wide 已学会 / 重置 actions. */
    fun cardsInDeck(deckId: Long): List<CardSchedule> {
        val out = ArrayList<CardSchedule>()
        db.rawQuery(
            "SELECT id, state, step, stability, difficulty, due, last_review, reps, lapses, suspended FROM cards WHERE deck_id = ? ORDER BY id",
            arrayOf(deckId.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    CardSchedule(
                        cardId = c.getLong(0),
                        srs = SrsCard(
                            state = CardState.of(c.getInt(1)),
                            step = c.getInt(2),
                            stability = if (c.isNull(3)) null else c.getDouble(3),
                            difficulty = if (c.isNull(4)) null else c.getDouble(4),
                            dueMs = c.getLong(5),
                            lastReviewMs = if (c.isNull(6)) null else c.getLong(6),
                            reps = c.getInt(7),
                            lapses = c.getInt(8),
                        ),
                        suspended = c.getInt(9) != 0,
                    )
                )
            }
        }
        return out
    }

    /** Updates the schedules of several cards in one transaction, without writing review logs. */
    fun updateCardSchedules(updates: List<Pair<Long, SrsCard>>) {
        if (updates.isEmpty()) return
        db.beginTransaction()
        try {
            for ((cardId, srs) in updates) {
                db.update("cards", cardValues(srs), "id = ?", arrayOf(cardId.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Puts every card of a deck back to brand-new; review history is kept. Returns cards touched. */
    fun resetDeck(deckId: Long, now: Long): Int {
        val values = ContentValues().apply {
            put("state", CardState.LEARNING.value)
            put("step", 0)
            putNull("stability")
            putNull("difficulty")
            put("due", now)
            putNull("last_review")
            put("reps", 0)
            put("lapses", 0)
        }
        return db.update("cards", values, "deck_id = ?", arrayOf(deckId.toString()))
    }

    private fun cardValues(srs: SrsCard): ContentValues = ContentValues().apply {
        put("state", srs.state.value)
        put("step", srs.step)
        if (srs.stability == null) putNull("stability") else put("stability", srs.stability)
        if (srs.difficulty == null) putNull("difficulty") else put("difficulty", srs.difficulty)
        put("due", srs.dueMs)
        if (srs.lastReviewMs == null) putNull("last_review") else put("last_review", srs.lastReviewMs)
        put("reps", srs.reps)
        put("lapses", srs.lapses)
    }

    fun reviewedSince(sinceMs: Long): Int =
        db.rawQuery("SELECT COUNT(*) FROM revlogs WHERE reviewed_at >= ?", arrayOf(sinceMs.toString())).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }

    // ------------------------------------------------------------------ statistics (统计 tab)

    /** Review log rows, oldest first; when [packageName] is set only cards in that package are included. */
    fun reviewEvents(packageName: String? = null): List<ReviewEvent> {
        val out = ArrayList<ReviewEvent>()
        val sql = if (packageName == null) {
            "SELECT card_id, reviewed_at FROM revlogs ORDER BY reviewed_at, id"
        } else {
            "SELECT r.card_id, r.reviewed_at FROM revlogs r " +
                "JOIN cards c ON c.id = r.card_id JOIN decks d ON d.id = c.deck_id " +
                "WHERE d.name = ? OR substr(d.name, 1, length(?)) = ? ORDER BY r.reviewed_at, r.id"
        }
        val args = packageWhereArgs(packageName)
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) out.add(ReviewEvent(c.getLong(0), c.getLong(1)))
        }
        return out
    }

    /** Due timestamps of every learned (reviewed at least once), non-suspended card. */
    fun reviewedCardDues(packageName: String? = null): List<Long> {
        val out = ArrayList<Long>()
        val sql = if (packageName == null) {
            "SELECT due FROM cards WHERE suspended = 0 AND last_review IS NOT NULL"
        } else {
            "SELECT c.due FROM cards c JOIN decks d ON d.id = c.deck_id " +
                "WHERE c.suspended = 0 AND c.last_review IS NOT NULL " +
                "AND (d.name = ? OR substr(d.name, 1, length(?)) = ?)"
        }
        db.rawQuery(sql, packageWhereArgs(packageName)).use { c ->
            while (c.moveToNext()) out.add(c.getLong(0))
        }
        return out
    }

    /** Non-suspended cards that have never been reviewed yet. */
    fun newCardCount(packageName: String? = null): Int {
        val sql = if (packageName == null) {
            "SELECT COUNT(*) FROM cards WHERE suspended = 0 AND last_review IS NULL"
        } else {
            "SELECT COUNT(*) FROM cards c JOIN decks d ON d.id = c.deck_id " +
                "WHERE c.suspended = 0 AND c.last_review IS NULL " +
                "AND (d.name = ? OR substr(d.name, 1, length(?)) = ?)"
        }
        return db.rawQuery(sql, packageWhereArgs(packageName)).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    private fun packageWhereArgs(packageName: String?): Array<String>? =
        packageName?.let { arrayOf(it, "$it::", "$it::") }

    // ------------------------------------------------------------------ import (called inside a transaction)

    fun beginImport(): SQLiteDatabase {
        db.beginTransaction()
        return db
    }

    fun finishImport(success: Boolean) {
        if (success) {
            try {
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } else {
            db.endTransaction()
        }
    }

    fun findOrCreateDeck(name: String, now: Long): Long {
        db.rawQuery("SELECT id FROM decks WHERE name = ?", arrayOf(name)).use { c ->
            if (c.moveToFirst()) return c.getLong(0)
        }
        val values = ContentValues().apply {
            put("name", name)
            put("created_at", now)
        }
        val id = db.insertWithOnConflict("decks", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        if (id != -1L) return id
        return db.rawQuery("SELECT id FROM decks WHERE name = ?", arrayOf(name)).use { c ->
            if (c.moveToFirst()) c.getLong(0) else error("could not create deck $name")
        }
    }

    fun findNoteIdByGuid(guid: String): Long? =
        db.rawQuery("SELECT id FROM notes WHERE guid = ?", arrayOf(guid)).use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }

    fun insertNote(
        guid: String,
        noteType: String,
        layout: CardLayout,
        content: NoteContent,
        tags: String,
        now: Long,
        rawFields: List<String>? = null,
    ): Long {
        val values = ContentValues().apply {
            put("guid", guid)
            put("note_type", noteType)
            put("layout", layout.name)
            putNoteContent(this, content)
            if (rawFields != null) put("raw_fields", encodeStringArray(rawFields))
            put("tags", tags)
            put("created_at", now)
        }
        return db.insertOrThrow("notes", null, values)
    }

    fun updateNote(
        noteId: Long,
        noteType: String,
        layout: CardLayout,
        content: NoteContent,
        tags: String,
        rawFields: List<String>? = null,
    ) {
        val values = ContentValues().apply {
            put("note_type", noteType)
            put("layout", layout.name)
            putNoteContent(this, content)
            if (rawFields != null) put("raw_fields", encodeStringArray(rawFields))
            put("tags", tags)
        }
        db.update("notes", values, "id = ?", arrayOf(noteId.toString()))
    }

    /** Returns true when a new card row was created; existing cards keep their schedule. */
    fun insertCardIfAbsent(noteId: Long, deckId: Long, ord: Int, srs: SrsCard, suspended: Boolean, now: Long): Boolean {
        val values = ContentValues().apply {
            put("note_id", noteId)
            put("deck_id", deckId)
            put("ord", ord)
            put("state", srs.state.value)
            put("step", srs.step)
            if (srs.stability == null) putNull("stability") else put("stability", srs.stability)
            if (srs.difficulty == null) putNull("difficulty") else put("difficulty", srs.difficulty)
            put("due", srs.dueMs)
            if (srs.lastReviewMs == null) putNull("last_review") else put("last_review", srs.lastReviewMs)
            put("reps", srs.reps)
            put("lapses", srs.lapses)
            put("suspended", if (suspended) 1 else 0)
            put("created_at", now)
        }
        val id = db.insertWithOnConflict("cards", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        return id != -1L
    }

    // ------------------------------------------------------------------ browse & edit (M2/M3)

    fun notesInDeck(deckId: Long): List<NoteRow> {
        val sql = """
            SELECT DISTINCT n.id, n.note_type, n.layout, n.word, n.definition, n.translation, n.example,
                   n.pronunciation, n.image, n.extras, n.tags, n.choice
            FROM notes n JOIN cards c ON c.note_id = n.id
            WHERE c.deck_id = ?
            ORDER BY n.word COLLATE NOCASE, n.id
        """.trimIndent()
        return queryNotes(sql, arrayOf(deckId.toString()))
    }

    fun searchNotes(deckId: Long?, query: String, packageName: String? = null): List<NoteRow> {
        val q = "%${query.trim().lowercase()}%"
        val where = StringBuilder("1 = 1")
        val args = ArrayList<String>()
        if (deckId != null) {
            where.append(" AND c.deck_id = ?")
            args.add(deckId.toString())
        }
        if (packageName != null) {
            where.append(" AND (d.name = ? OR substr(d.name, 1, length(?)) = ?)")
            args.add(packageName)
            args.add("$packageName::")
            args.add("$packageName::")
        }
        if (query.isNotBlank()) {
            where.append(
                " AND (lower(n.word) LIKE ? OR lower(n.definition) LIKE ? OR lower(n.translation) LIKE ?" +
                    " OR lower(n.example) LIKE ? OR lower(n.extras) LIKE ? OR lower(n.tags) LIKE ?)"
            )
            repeat(6) { args.add(q) }
        }
        val sql = """
            SELECT DISTINCT n.id, n.note_type, n.layout, n.word, n.definition, n.translation, n.example,
                   n.pronunciation, n.image, n.extras, n.tags, n.choice
            FROM notes n JOIN cards c ON c.note_id = n.id
            JOIN decks d ON d.id = c.deck_id
            WHERE $where
            ORDER BY n.word COLLATE NOCASE, n.id
            LIMIT 500
        """.trimIndent()
        return queryNotes(sql, args.toTypedArray())
    }

    fun noteById(noteId: Long): NoteRow? = queryNotes(
        "SELECT id, note_type, layout, word, definition, translation, example, pronunciation, image, extras, tags, choice FROM notes WHERE id = ?",
        arrayOf(noteId.toString()),
    ).firstOrNull()

    /** Top-level deck (卡包) of the first deck holding a card of [noteId]; null when orphaned. */
    fun packageOfNote(noteId: Long): String? =
        db.rawQuery(
            "SELECT d.name FROM cards c JOIN decks d ON d.id = c.deck_id WHERE c.note_id = ? LIMIT 1",
            arrayOf(noteId.toString()),
        ).use { c -> if (c.moveToFirst()) c.getString(0).substringBefore("::") else null }

    fun cardsOfNote(noteId: Long): List<CardRecord> {
        val out = ArrayList<CardRecord>()
        db.rawQuery(
            "SELECT id, note_id, deck_id, ord, state, step, stability, difficulty, due, last_review, reps, lapses, suspended FROM cards WHERE note_id = ? ORDER BY ord",
            arrayOf(noteId.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    CardRecord(
                        id = c.getLong(0),
                        noteId = c.getLong(1),
                        deckId = c.getLong(2),
                        ord = c.getInt(3),
                        srs = SrsCard(
                            state = CardState.of(c.getInt(4)),
                            step = c.getInt(5),
                            stability = if (c.isNull(6)) null else c.getDouble(6),
                            difficulty = if (c.isNull(7)) null else c.getDouble(7),
                            dueMs = c.getLong(8),
                            lastReviewMs = if (c.isNull(9)) null else c.getLong(9),
                            reps = c.getInt(10),
                            lapses = c.getInt(11),
                        ),
                        suspended = c.getInt(12) != 0,
                    )
                )
            }
        }
        return out
    }

    /** Finds the card row for a note/ordinal pair, or null when it does not exist. */
    fun cardIdFor(noteId: Long, ord: Int): Long? =
        db.rawQuery(
            "SELECT id FROM cards WHERE note_id = ? AND ord = ?",
            arrayOf(noteId.toString(), ord.toString()),
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }

    /** Replaces one card's scheduling state and suspended flag (used for exact Fiche progress restore). */
    fun updateCardSchedule(cardId: Long, srs: SrsCard, suspended: Boolean) {
        val values = cardValues(srs).apply { put("suspended", if (suspended) 1 else 0) }
        db.update("cards", values, "id = ?", arrayOf(cardId.toString()))
    }

    /** Inserts a review log unless the same card/time/rating row already exists. */
    fun insertRevlogIfAbsent(cardId: Long, log: ReviewLog): Boolean {
        val exists = db.rawQuery(
            "SELECT 1 FROM revlogs WHERE card_id = ? AND reviewed_at = ? AND rating = ? LIMIT 1",
            arrayOf(cardId.toString(), log.reviewedAtMs.toString(), log.rating.value.toString()),
        ).use { c -> c.moveToFirst() }
        if (exists) return false
        val values = ContentValues().apply {
            put("card_id", cardId)
            put("rating", log.rating.value)
            put("state_before", log.stateBefore.value)
            put("state_after", log.stateAfter.value)
            put("stability", log.stability)
            put("difficulty", log.difficulty)
            put("due", log.dueMs)
            if (log.durationMs == null) putNull("duration_ms") else put("duration_ms", log.durationMs)
            put("reviewed_at", log.reviewedAtMs)
        }
        return db.insert("revlogs", null, values) != -1L
    }

    fun deleteDeck(deckId: Long) {
        db.beginTransaction()
        try {
            db.delete("cards", "deck_id = ?", arrayOf(deckId.toString()))
            db.execSQL("DELETE FROM notes WHERE id NOT IN (SELECT DISTINCT note_id FROM cards)")
            db.delete("decks", "id = ?", arrayOf(deckId.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Deletes one top-level package: every deck named [packageName] or living under
     * `[packageName]::…`, their cards, review logs, notes that become orphaned, the package's
     * note types, its config / alias and its fold-state entries. Media files are left alone
     * (they may be shared with other packages). Returns the number of decks removed.
     */
    fun deletePackage(packageName: String): Int {
        val prefix = "$packageName::"
        db.beginTransaction()
        try {
            val deckIds = ArrayList<Long>()
            db.rawQuery(
                "SELECT id FROM decks WHERE name = ? OR substr(name, 1, length(?)) = ?",
                arrayOf(packageName, prefix, prefix),
            ).use { c -> while (c.moveToNext()) deckIds.add(c.getLong(0)) }
            for (deckId in deckIds) {
                db.delete("revlogs", "card_id IN (SELECT id FROM cards WHERE deck_id = ?)", arrayOf(deckId.toString()))
                db.delete("cards", "deck_id = ?", arrayOf(deckId.toString()))
                db.delete("decks", "id = ?", arrayOf(deckId.toString()))
            }
            db.execSQL("DELETE FROM notes WHERE id NOT IN (SELECT DISTINCT note_id FROM cards)")
            db.delete("note_types", "package = ?", arrayOf(packageName))
            db.delete("meta", "key = ?", arrayOf("$PACKAGE_ALIAS_PREFIX$packageName"))
            db.delete("meta", "key = ?", arrayOf(packageConfigKey(packageName)))
            scrubFoldState(packageName)
            db.setTransactionSuccessful()
            return deckIds.size
        } finally {
            db.endTransaction()
        }
    }

    private fun scrubFoldState(packageName: String) {
        val expanded = decodeStringArray(getSetting("home_expanded"))
            .filterNot { it == packageName }
        setSetting("home_expanded", encodeStringArray(expanded))
        val volumes = decodeStringArray(getSetting("home_expanded_volumes"))
            .filterNot { it.startsWith("$packageName::") }
        setSetting("home_expanded_volumes", encodeStringArray(volumes))
    }

    fun wipeAll() {
        db.beginTransaction()
        try {
            db.delete("revlogs", null, null)
            db.delete("cards", null, null)
            db.delete("notes", null, null)
            db.delete("note_types", null, null)
            db.delete("decks", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ------------------------------------------------------------------ package behaviour & note-type mapping

    /** Reads the stored config for a top-level package, falling back to defaults. */
    fun packageConfig(packageName: String): PackageConfig {
        val raw = getSetting(packageConfigKey(packageName)) ?: return PackageConfig()
        return runCatching { decodePackageConfig(raw) }.getOrDefault(PackageConfig())
    }

    fun savePackageConfig(packageName: String, config: PackageConfig) {
        setSetting(packageConfigKey(packageName), encodePackageConfig(config))
    }

    // ------------------------------------------------------------------ package display names (aliases)

    /**
     * Custom display names keyed by the canonical top-level deck name. Renaming never touches
     * deck paths, note types or configs, so re-importing the same .apkg keeps the new name.
     */
    fun packageAliases(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        db.rawQuery(
            "SELECT key, value FROM meta WHERE key GLOB '$PACKAGE_ALIAS_PREFIX*' ORDER BY key",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val canonical = c.getString(0).removePrefix(PACKAGE_ALIAS_PREFIX)
                val alias = c.getString(1).trim()
                if (canonical.isNotEmpty() && alias.isNotEmpty() && alias != canonical) out[canonical] = alias
            }
        }
        return out
    }

    /** Sets the display name of a package; blank or the canonical name clears the alias. */
    fun setPackageAlias(canonical: String, alias: String?) {
        val trimmed = alias?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == canonical) {
            db.delete("meta", "key = ?", arrayOf("$PACKAGE_ALIAS_PREFIX$canonical"))
        } else {
            setSetting("$PACKAGE_ALIAS_PREFIX$canonical", trimmed)
        }
    }

    /** Stores (or refreshes) a package's note type with the mapping currently applied to it. */
    fun upsertNoteType(
        packageName: String,
        name: String,
        isCloze: Boolean,
        fields: List<String>,
        mapping: FieldMapping,
    ): Long {
        val fieldsJson = encodeStringArray(fields)
        val rolesJson = encodeMappingRoles(mapping)
        val existing = db.rawQuery(
            "SELECT id FROM note_types WHERE package = ? AND name = ?",
            arrayOf(packageName, name),
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
        val values = ContentValues().apply {
            put("package", packageName)
            put("name", name)
            put("is_cloze", if (isCloze) 1 else 0)
            put("fields", fieldsJson)
            put("layout", mapping.layout.name)
            put("roles", rolesJson)
            put("custom_fields", encodeCustomFields(mapping.customFields))
            put("disabled", "{}")
            put("choice_spec", encodeChoiceSpec(mapping.choiceSpec))
        }
        return if (existing != null) {
            db.update("note_types", values, "id = ?", arrayOf(existing.toString()))
            existing
        } else {
            db.insertOrThrow("note_types", null, values)
        }
    }

    fun noteTypes(packageName: String): List<NoteTypeRecord> {
        val sql = """
            SELECT nt.id, nt.name, nt.is_cloze, nt.fields, nt.layout, nt.roles, nt.custom_fields, nt.choice_spec,
                   (SELECT COUNT(DISTINCT c.note_id) FROM cards c
                      JOIN decks d ON d.id = c.deck_id
                      JOIN notes n ON n.id = c.note_id
                     WHERE n.note_type = nt.name
                       AND (d.name = ? OR substr(d.name, 1, length(?)) = ?)) AS cnt
            FROM note_types nt
            WHERE nt.package = ?
            ORDER BY nt.name COLLATE NOCASE
        """.trimIndent()
        val prefix = "$packageName::"
        val out = ArrayList<NoteTypeRecord>()
        db.rawQuery(sql, arrayOf(packageName, prefix, prefix, packageName)).use { c ->
            while (c.moveToNext()) {
                val fields = decodeStringArray(c.getString(3))
                val layout = runCatching { CardLayout.valueOf(c.getString(4)) }.getOrDefault(CardLayout.FIELDS)
                val customFields = decodeCustomFields(c.getString(6))
                val mapping = decodeMapping(fields, c.getString(5), customFields, layout, decodeChoiceSpec(c.getString(7)))
                out.add(
                    NoteTypeRecord(
                        id = c.getLong(0),
                        packageName = packageName,
                        name = c.getString(1),
                        isCloze = c.getInt(2) != 0,
                        fields = fields,
                        mapping = mapping,
                        noteCount = c.getInt(8),
                    )
                )
            }
        }
        return out
    }

    /** The stored note type with [name] in [packageName], or null when it was not imported yet. */
    fun noteType(packageName: String, name: String): NoteTypeRecord? =
        noteTypes(packageName).firstOrNull { it.name == name }

    /**
     * Saves a new mapping for the note type and re-derives the content of every note of that type
     * inside the package from its stored original fields. Card rows and schedules are untouched.
     * @return number of notes rewritten
     */
    fun applyNoteTypeMapping(noteTypeId: Long, mapping: FieldMapping): Int {
        val (packageName, typeName) = db.rawQuery(
            "SELECT package, name FROM note_types WHERE id = ?",
            arrayOf(noteTypeId.toString()),
        ).use { c ->
            if (c.moveToFirst()) c.getString(0) to c.getString(1) else return 0
        }
        val rolesJson = encodeMappingRoles(mapping)
        val prefix = "$packageName::"
        val rewritten = ArrayList<Pair<Long, NoteContent>>()
        db.beginTransaction()
        try {
            db.update(
                "note_types",
                ContentValues().apply {
                    put("layout", mapping.layout.name)
                    put("roles", rolesJson)
                    put("custom_fields", encodeCustomFields(mapping.customFields))
                    put("disabled", "{}")
                    put("choice_spec", encodeChoiceSpec(mapping.choiceSpec))
                },
                "id = ?",
                arrayOf(noteTypeId.toString()),
            )
            db.rawQuery(
                """
                SELECT DISTINCT n.id, n.raw_fields
                FROM notes n
                JOIN cards c ON c.note_id = n.id
                JOIN decks d ON d.id = c.deck_id
                WHERE n.note_type = ? AND n.raw_fields IS NOT NULL
                  AND (d.name = ? OR substr(d.name, 1, length(?)) = ?)
                """.trimIndent(),
                arrayOf(typeName, packageName, prefix, prefix),
            ).use { c ->
                while (c.moveToNext()) {
                    val values = decodeStringArray(c.getString(1))
                    rewritten.add(c.getLong(0) to mapping.toContent(values))
                }
            }
            for ((noteId, content) in rewritten) {
                val values = ContentValues().apply {
                    put("layout", mapping.layout.name)
                    putNoteContent(this, content)
                }
                db.update("notes", values, "id = ?", arrayOf(noteId.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return rewritten.size
    }

    // ------------------------------------------------------------------ settings

    /**
     * Snapshots one package (or every package when [packageName] is null) for Anki-compatible
     * export: decks, note types + mappings, notes with raw fields, cards with FSRS state and logs.
     */
    fun exportSnapshot(packageName: String? = null): ExportSnapshot {
        val deckRows = ArrayList<Pair<Long, String>>()
        db.rawQuery(
            "SELECT d.id, d.name FROM decks d WHERE EXISTS (SELECT 1 FROM cards c WHERE c.deck_id = d.id) ORDER BY d.name",
            null,
        ).use { c -> while (c.moveToNext()) deckRows += c.getLong(0) to c.getString(1) }
        val selectedPackages = deckRows.map { it.second.substringBefore("::") }.distinct()
            .filter { packageName == null || it == packageName }
            .sorted()
        val selected = selectedPackages.toSet()
        if (selected.isEmpty()) {
            return ExportSnapshot(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        }
        val decks = deckRows.filter { it.second.substringBefore("::") in selected }
            .map { ExportDeckRow(it.first, it.second) }
        val deckIds = decks.mapTo(HashSet()) { it.id }
        val noteTypes = selectedPackages.flatMap { pkg ->
            noteTypes(pkg).filter { it.noteCount > 0 }.map { nt ->
                ExportNoteTypeRow(
                    packageName = pkg,
                    name = nt.name,
                    isCloze = nt.isCloze,
                    fields = nt.fields,
                    mapping = nt.mapping,
                )
            }
        }

        val notes = LinkedHashMap<Long, ExportNoteRow>()
        val cards = ArrayList<ExportCardRow>()
        val cardById = HashMap<Long, ExportCardRow>()
        db.rawQuery(
            """
            SELECT c.id, c.note_id, c.deck_id, c.ord, c.state, c.step, c.stability, c.difficulty,
                   c.due, c.last_review, c.reps, c.lapses, c.suspended, c.created_at,
                   d.name, n.guid, n.note_type, n.layout, n.word, n.definition, n.translation,
                   n.example, n.pronunciation, n.image, n.extras, n.choice, n.tags, n.raw_fields, n.created_at
            FROM cards c
            JOIN notes n ON n.id = c.note_id
            JOIN decks d ON d.id = c.deck_id
            ORDER BY c.id
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val deckId = c.getLong(2)
                if (deckId !in deckIds) continue
                val deckName = c.getString(14)
                val pkg = deckName.substringBefore("::")
                val card = ExportCardRow(
                    id = c.getLong(0),
                    noteId = c.getLong(1),
                    deckId = deckId,
                    ord = c.getInt(3),
                    srs = SrsCard(
                        state = CardState.of(c.getInt(4)),
                        step = c.getInt(5),
                        stability = if (c.isNull(6)) null else c.getDouble(6),
                        difficulty = if (c.isNull(7)) null else c.getDouble(7),
                        dueMs = c.getLong(8),
                        lastReviewMs = if (c.isNull(9)) null else c.getLong(9),
                        reps = c.getInt(10),
                        lapses = c.getInt(11),
                    ),
                    suspended = c.getInt(12) != 0,
                    createdAt = c.getLong(13),
                )
                cards += card
                cardById[card.id] = card
                val noteId = c.getLong(1)
                if (noteId !in notes) {
                    val layout = runCatching { CardLayout.valueOf(c.getString(17)) }.getOrDefault(CardLayout.FIELDS)
                    notes[noteId] = ExportNoteRow(
                        id = noteId,
                        guid = c.getString(15),
                        noteType = c.getString(16),
                        packageName = pkg,
                        rawFields = if (c.isNull(27)) null else decodeStringArray(c.getString(27)),
                        content = NoteContent(
                            layout = layout,
                            word = c.getString(18),
                            definition = c.getString(19),
                            translation = c.getString(20),
                            example = c.getString(21),
                            pronunciation = c.getString(22),
                            image = c.getString(23),
                            extras = decodeExtras(c.getString(24)),
                            choice = decodeChoice(c.getString(25)),
                        ),
                        tags = splitTags(c.getString(26)),
                        createdAt = c.getLong(28),
                    )
                }
            }
        }

        val revlogs = ArrayList<ExportRevlogRow>()
        db.rawQuery(
            """
            SELECT r.id, r.card_id, r.rating, r.state_before, r.state_after, r.stability,
                   r.difficulty, r.due, r.duration_ms, r.reviewed_at
            FROM revlogs r JOIN cards c ON c.id = r.card_id
            ORDER BY r.reviewed_at, r.id
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val cardId = c.getLong(1)
                if (cardId !in cardById) continue
                val rating = runCatching { Rating.of(c.getInt(2)) }.getOrNull() ?: continue
                revlogs += ExportRevlogRow(
                    id = c.getLong(0),
                    cardId = cardId,
                    log = ReviewLog(
                        rating = rating,
                        reviewedAtMs = c.getLong(9),
                        durationMs = if (c.isNull(8)) null else c.getLong(8),
                        stateBefore = CardState.of(c.getInt(3)),
                        stateAfter = CardState.of(c.getInt(4)),
                        stability = c.getDouble(5),
                        difficulty = c.getDouble(6),
                        dueMs = c.getLong(7),
                    ),
                )
            }
        }
        val aliases = packageAliases()
        val configs = selectedPackages.map { pkg ->
            FichePackageConfigExtension(pkg, aliases[pkg], packageConfig(pkg))
        }
        return ExportSnapshot(selectedPackages, decks, noteTypes, notes.values.toList(), cards, revlogs, configs)
    }

    fun getSetting(key: String): String? =
        db.rawQuery("SELECT value FROM meta WHERE key = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    fun setSetting(key: String, value: String) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict("meta", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ------------------------------------------------------------------ helpers

    private fun putNoteContent(values: ContentValues, content: NoteContent) {
        putNoteContentValues(values, content)
    }

    private fun queryNotes(sql: String, args: Array<String>): List<NoteRow> {
        val out = ArrayList<NoteRow>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                out.add(
                    NoteRow(
                        id = c.getLong(0),
                        noteType = c.getString(1),
                        layout = CardLayout.valueOf(c.getString(2)),
                        content = NoteContent(
                            layout = CardLayout.valueOf(c.getString(2)),
                            word = c.getString(3),
                            definition = c.getString(4),
                            translation = c.getString(5),
                            example = c.getString(6),
                            pronunciation = c.getString(7),
                            image = c.getString(8),
                            extras = decodeExtras(c.getString(9)),
                            choice = if (c.columnCount > 11) decodeChoice(c.getString(11)) else null,
                        ),
                        tags = splitTags(c.getString(10)),
                    )
                )
            }
        }
        return out
    }

    companion object {
        fun putNoteContentValues(values: ContentValues, content: NoteContent) {
            values.put("word", content.word)
            values.put("definition", content.definition)
            values.put("translation", content.translation)
            values.put("example", content.example)
            values.put("pronunciation", content.pronunciation)
            values.put("image", content.image)
            values.put("extras", encodeExtras(content.extras))
            values.put("choice", encodeChoice(content.choice))
        }

        fun encodeChoice(choice: ChoiceContent?): String {
            if (choice == null) return ""
            return JSONObject().apply {
                put("options", JSONArray().apply {
                    for (option in choice.options) {
                        put(JSONObject().put("label", option.label).put("text", option.text))
                    }
                })
                put("correct", JSONArray().apply { choice.correctIndices.sorted().forEach { put(it) } })
            }.toString()
        }

        fun decodeChoice(raw: String?): ChoiceContent? {
            if (raw.isNullOrBlank()) return null
            return try {
                val o = JSONObject(raw)
                val arr = o.optJSONArray("options") ?: return null
                val options = ArrayList<ChoiceOption>()
                for (i in 0 until arr.length()) {
                    val opt = arr.optJSONObject(i) ?: continue
                    val text = opt.optString("text")
                    if (text.isNotBlank()) options += ChoiceOption(opt.optString("label"), text)
                }
                if (options.size < 2) return null
                val correctArr = o.optJSONArray("correct") ?: return null
                val correct = HashSet<Int>()
                for (i in 0 until correctArr.length()) {
                    val idx = correctArr.optInt(i, -1)
                    if (idx in options.indices) correct += idx
                }
                if (correct.isEmpty()) null else ChoiceContent(options, correct)
            } catch (t: Throwable) {
                null
            }
        }

        fun encodeChoiceSpec(spec: ChoiceSpec?): String {
            if (spec == null) return ""
            return JSONObject().apply {
                put("optionFields", JSONArray().apply { spec.optionFields.forEach { put(it) } })
                put("optionsTextFields", JSONArray().apply { spec.optionsTextFields.forEach { put(it) } })
                put("answerFields", JSONArray().apply { spec.answerFields.forEach { put(it) } })
                put("optionLabels", JSONArray().apply { spec.optionLabels.forEach { put(it) } })
            }.toString()
        }

        fun decodeChoiceSpec(raw: String?): ChoiceSpec? {
            if (raw.isNullOrBlank()) return null
            return try {
                val o = JSONObject(raw)
                fun ints(key: String): List<Int> {
                    val arr = o.optJSONArray(key) ?: return emptyList()
                    return (0 until arr.length()).mapNotNull { i -> arr.optInt(i, -1).takeIf { it >= 0 } }
                }
                fun strings(key: String): List<String> {
                    val arr = o.optJSONArray(key) ?: return emptyList()
                    return (0 until arr.length()).map { arr.optString(it, "") }
                }
                val spec = ChoiceSpec(
                    optionFields = ints("optionFields"),
                    optionsTextFields = ints("optionsTextFields"),
                    answerFields = ints("answerFields"),
                    optionLabels = strings("optionLabels"),
                )
                spec.takeIf { it.valid }
            } catch (t: Throwable) {
                null
            }
        }

        fun encodeExtras(extras: List<ExtraField>): String {
            val arr = JSONArray()
            for (extra in extras) {
                val o = JSONObject().put("label", extra.label).put("value", extra.value)
                extra.role?.let { o.put("role", it.name) }
                val defaultKey = extra.role?.name ?: ""
                if (extra.key.isNotEmpty() && extra.key != defaultKey) o.put("key", extra.key)
                arr.put(o)
            }
            return arr.toString()
        }

        fun decodeExtras(json: String?): List<ExtraField> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    val role = FieldRole.entries.firstOrNull { r -> r.name == o.optString("role") }
                    val key = o.optString("key").ifEmpty { role?.name ?: "EXTRA" }
                    ExtraField(o.optString("label"), o.optString("value"), role, key)
                }
            } catch (t: Throwable) {
                emptyList()
            }
        }

        /**
         * Tokens parallel to the fields: a built-in role name, `custom:<id>` for a custom field,
         * or an empty string for an unused (deleted) raw field.
         */
        fun encodeMappingRoles(mapping: FieldMapping): String = JSONArray().apply {
            for (i in mapping.fields.indices) {
                put(
                    when (val target = mapping.targetAt(i)) {
                        is FieldTarget.BuiltIn -> target.role.name
                        is FieldTarget.Custom -> "custom:${target.id}"
                        FieldTarget.Unused -> ""
                    }
                )
            }
        }.toString()

        fun encodeCustomFields(fields: List<CustomField>): String = JSONArray().apply {
            for (field in fields) put(JSONObject().put("id", field.id).put("label", field.label))
        }.toString()

        fun decodeCustomFields(raw: String?): List<CustomField> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id").trim()
                    if (id.isEmpty()) null else CustomField(id, o.optString("label"))
                }
            } catch (t: Throwable) {
                emptyList()
            }
        }

        /** Rebuilds a [FieldMapping] from the columns stored in `note_types` (schema v6). */
        fun decodeMapping(
            fields: List<String>,
            rolesRaw: String?,
            customFields: List<CustomField>,
            layout: CardLayout,
            choiceSpec: ChoiceSpec? = null,
        ): FieldMapping {
            val tokens = runCatching { decodeStringArray(rolesRaw) }.getOrDefault(emptyList())
            val knownCustom = customFields.mapTo(HashSet()) { it.id }
            val targets = fields.indices.map { i ->
                val token = tokens.getOrNull(i)?.trim().orEmpty()
                val customId = token.takeIf { it.startsWith("custom:") }
                    ?.removePrefix("custom:")?.takeIf { it in knownCustom }
                when {
                    customId != null -> FieldTarget.Custom(customId)
                    else -> {
                        val role = FieldRole.entries.firstOrNull { it.name == token }
                        if (role != null) FieldTarget.BuiltIn(role) else FieldTarget.Unused
                    }
                }
            }
            return FieldMapping(fields, targets, layout, customFields, choiceSpec).sanitized()
        }

        // ------------------------------------------------------------------ schema v4 → v5 migration

        /** Result of migrating one v4 note-type mapping row. */
        data class MigratedMapping(
            val mapping: FieldMapping,
            /** Old category key ("EXTRA" or a v4 custom field id) → new custom field ids. */
            val keyRemap: Map<String, List<String>>,
        )

        private fun decodeDisabledV4(raw: String?): Pair<Set<String>, Set<String>> {
            if (raw.isNullOrBlank()) return emptySet<String>() to emptySet()
            return try {
                val o = JSONObject(raw)
                val roles = LinkedHashSet<String>()
                o.optJSONArray("roles")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val name = arr.optString(i).trim()
                        if (name.isNotEmpty()) roles.add(name)
                    }
                }
                val custom = LinkedHashSet<String>()
                o.optJSONArray("custom")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i).trim()
                        if (id.isNotEmpty()) custom.add(id)
                    }
                }
                roles to custom
            } catch (t: Throwable) {
                emptySet<String>() to emptySet()
            }
        }

        /**
         * Converts a v4 mapping (built-in roles + generic EXTRA + freely mapped custom fields,
         * possibly disabled) into the v5 one-to-one model: every matched built-in stays, every
         * unmatched/EXTRA field and every v4 custom-mapped field becomes its own custom field,
         * and disabled categories become unused fields. Duplicate built-in roles beyond the first
         * occurrence become custom fields as well.
         */
        fun migrateV4Mapping(
            fields: List<String>,
            rolesRaw: String?,
            customFieldsRaw: String?,
            disabledRaw: String?,
            layout: CardLayout,
        ): MigratedMapping {
            val tokens = runCatching { decodeStringArray(rolesRaw) }.getOrDefault(emptyList())
            val oldCustoms = decodeCustomFields(customFieldsRaw).associateBy { it.id }
            val (disabledRoles, disabledCustom) = decodeDisabledV4(disabledRaw)
            val targets = ArrayList<FieldTarget>(fields.size)
            val newCustoms = ArrayList<CustomField>()
            val remap = LinkedHashMap<String, MutableList<String>>()
            val usedRoles = HashSet<FieldRole>()

            fun addCustom(id: String, label: String, oldKey: String) {
                newCustoms += CustomField(id, label)
                targets += FieldTarget.Custom(id)
                remap.getOrPut(oldKey) { ArrayList() }.add(id)
            }

            for (i in fields.indices) {
                val rawName = fields.getOrElse(i) { "" }.trim().ifBlank { "字段 ${i + 1}" }
                val token = tokens.getOrNull(i)?.trim().orEmpty()
                val oldCustomId = token.takeIf { it.startsWith("custom:") }?.removePrefix("custom:")
                when {
                    oldCustomId != null -> {
                        val old = oldCustoms[oldCustomId]
                        if (old == null || oldCustomId in disabledCustom) {
                            targets += FieldTarget.Unused
                        } else {
                            val label = old.label.trim().ifEmpty { rawName }
                            addCustom(FieldMapping.freshCustomId(rawName, newCustoms), label, oldCustomId)
                        }
                    }
                    token.isEmpty() || token == "EXTRA" -> {
                        if ("EXTRA" in disabledRoles) {
                            targets += FieldTarget.Unused
                        } else {
                            addCustom(FieldMapping.freshCustomId(rawName, newCustoms), rawName, "EXTRA")
                        }
                    }
                    else -> {
                        val role = FieldRole.entries.firstOrNull { it.name == token }
                        when {
                            role == null -> targets += FieldTarget.Unused
                            role.name in disabledRoles -> targets += FieldTarget.Unused
                            role in usedRoles -> addCustom(FieldMapping.freshCustomId(rawName, newCustoms), role.label, token)
                            else -> {
                                usedRoles += role
                                targets += FieldTarget.BuiltIn(role)
                            }
                        }
                    }
                }
            }
            return MigratedMapping(FieldMapping(fields, targets, layout, newCustoms), remap)
        }

        /**
         * Rewrites a v4 `package_config` JSON: old tokens (EXTRA / v4 custom ids) are replaced by
         * the new custom field ids in [keyRemap], disabled or unknown old tokens are dropped.
         */
        fun migrateV4PackageConfig(raw: String, keyRemap: Map<String, List<String>>): String {
            val o = runCatching { JSONObject(raw) }.getOrNull() ?: return raw
            val roleNames = FieldRole.entries.mapTo(HashSet()) { it.name }
            for (key in listOf("front", "back")) {
                val arr = o.optJSONArray(key) ?: continue
                val out = LinkedHashSet<String>()
                for (i in 0 until arr.length()) {
                    val token = arr.optString(i).trim()
                    if (token.isEmpty()) continue
                    when {
                        token in roleNames -> out.add(token)
                        token.startsWith("custom:") -> keyRemap[token.removePrefix("custom:")]?.let { out.addAll(it) }
                        else -> keyRemap[token]?.let { out.addAll(it) }
                    }
                }
                o.put(key, JSONArray().apply { out.forEach { put(it) } })
            }
            return o.toString()
        }

        fun encodeCustomIntervals(c: CustomIntervals): String = JSONObject().apply {
            put("enabled", c.enabled)
            put("again", c.again)
            put("hard", c.hard)
            put("good", c.good)
            put("easy", c.easy)
        }.toString()

        fun decodeCustomIntervals(raw: String?): CustomIntervals {
            val defaults = CustomIntervals()
            if (raw.isNullOrBlank()) return defaults
            return try {
                val o = JSONObject(raw)
                CustomIntervals(
                    enabled = o.optBoolean("enabled", false),
                    again = o.optLong("again", defaults.again).coerceIn(1L, CustomIntervals.MAX_SECONDS),
                    hard = o.optLong("hard", defaults.hard).coerceIn(1L, CustomIntervals.MAX_SECONDS),
                    good = o.optLong("good", defaults.good).coerceIn(1L, CustomIntervals.MAX_SECONDS),
                    easy = o.optLong("easy", defaults.easy).coerceIn(1L, CustomIntervals.MAX_SECONDS),
                )
            } catch (t: Throwable) {
                defaults
            }
        }

        fun splitTags(raw: String?): List<String> =
            raw?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: emptyList()

        fun encodeStringArray(values: List<String>): String {
            val arr = JSONArray()
            values.forEach { arr.put(it) }
            return arr.toString()
        }

        fun decodeStringArray(json: String?): List<String> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).map { arr.optString(it, "") }
            } catch (t: Throwable) {
                emptyList()
            }
        }

        private const val PACKAGE_ALIAS_PREFIX = "package_alias:"
        private fun packageConfigKey(packageName: String): String = "package_config:$packageName"

        fun encodePackageConfig(config: PackageConfig): String = JSONObject().apply {
            put("order", config.order.name)
            put("direction", config.direction.name)
            put("customFields", config.customFields)
            put("front", JSONArray().apply { config.frontKeys.forEach { put(it) } })
            put("back", JSONArray().apply { config.backKeys.forEach { put(it) } })
        }.toString()

        fun decodePackageConfig(raw: String): PackageConfig {
            val o = JSONObject(raw)
            val direction = runCatching { CardDirection.valueOf(o.optString("direction")) }
                .getOrDefault(CardDirection.TARGET_TO_MEANING)
            val order = runCatching { StudyOrder.valueOf(o.optString("order")) }.getOrDefault(StudyOrder.SEQUENTIAL)
            fun keys(key: String, fallback: Set<String>): Set<String> {
                val arr = o.optJSONArray(key) ?: return fallback
                val out = LinkedHashSet<String>()
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotEmpty()) out.add(value)
                }
                return out.ifEmpty { fallback }
            }
            return PackageConfig(
                order = order,
                direction = direction,
                customFields = o.optBoolean("customFields", false),
                frontKeys = keys("front", PackageConfig.defaultFront(direction)),
                backKeys = keys("back", PackageConfig.defaultBack(direction)),
            )
        }
    }
}
