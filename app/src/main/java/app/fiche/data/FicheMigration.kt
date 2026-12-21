package app.fiche.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import app.fiche.render.CardLayout
import app.fiche.render.FieldMapping
import app.fiche.render.NoteContent

/**
 * Schema upgrade helpers. v4 → v5 moves note types from the old mapping (built-in roles + generic
 * EXTRA + freely mapped custom fields + disabled flags) to the v5 one-to-one model: every
 * unmatched raw field becomes a custom field, disabled categories become unused fields, and
 * notes are re-derived from their stored raw fields so their extras use the new category keys.
 */
internal object FicheMigration {

    private data class Row(
        val id: Long,
        val packageName: String,
        val name: String,
        val fields: List<String>,
        val layout: CardLayout,
        val rolesRaw: String?,
        val customFieldsRaw: String?,
        val disabledRaw: String?,
    )

    fun v4ToV5(db: SQLiteDatabase) {
        val rows = ArrayList<Row>()
        db.rawQuery(
            "SELECT id, package, name, fields, layout, roles, custom_fields, disabled FROM note_types",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                rows += Row(
                    id = c.getLong(0),
                    packageName = c.getString(1),
                    name = c.getString(2),
                    fields = FicheStore.decodeStringArray(c.getString(3)),
                    layout = runCatching { CardLayout.valueOf(c.getString(4)) }.getOrDefault(CardLayout.FIELDS),
                    rolesRaw = c.getString(5),
                    customFieldsRaw = c.getString(6),
                    disabledRaw = c.getString(7),
                )
            }
        }

        val remapsByPackage = HashMap<String, MutableMap<String, MutableList<String>>>()
        for (row in rows) {
            val migrated = FicheStore.migrateV4Mapping(
                fields = row.fields,
                rolesRaw = row.rolesRaw,
                customFieldsRaw = row.customFieldsRaw,
                disabledRaw = row.disabledRaw,
                layout = row.layout,
            )
            val mapping = migrated.mapping
            db.update(
                "note_types",
                ContentValues().apply {
                    put("roles", FicheStore.encodeMappingRoles(mapping))
                    put("custom_fields", FicheStore.encodeCustomFields(mapping.customFields))
                    put("disabled", "{}")
                },
                "id = ?",
                arrayOf(row.id.toString()),
            )
            rewriteNotes(db, row.packageName, row.name, mapping)

            val pkgRemap = remapsByPackage.getOrPut(row.packageName) { LinkedHashMap() }
            for ((oldKey, newIds) in migrated.keyRemap) {
                val list = pkgRemap.getOrPut(oldKey) { ArrayList() }
                for (id in newIds) if (id !in list) list.add(id)
            }
        }

        val metaRows = ArrayList<Pair<String, String>>()
        db.rawQuery("SELECT key, value FROM meta WHERE key LIKE 'package_config:%'", null).use { c ->
            while (c.moveToNext()) metaRows += c.getString(0) to c.getString(1)
        }
        for ((key, value) in metaRows) {
            val pkg = key.removePrefix("package_config:")
            val remap = remapsByPackage[pkg].orEmpty()
            val updated = FicheStore.migrateV4PackageConfig(value, remap)
            if (updated != value) {
                db.update("meta", ContentValues().apply { put("value", updated) }, "key = ?", arrayOf(key))
            }
        }
    }

    private fun rewriteNotes(db: SQLiteDatabase, packageName: String, typeName: String, mapping: FieldMapping) {
        val prefix = "$packageName::"
        val updates = ArrayList<Pair<Long, NoteContent>>()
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
                val values = FicheStore.decodeStringArray(c.getString(1))
                updates += c.getLong(0) to mapping.toContent(values)
            }
        }
        for ((noteId, content) in updates) {
            val values = ContentValues().apply {
                put("layout", mapping.layout.name)
                FicheStore.putNoteContentValues(this, content)
            }
            db.update("notes", values, "id = ?", arrayOf(noteId.toString()))
        }
    }
}
