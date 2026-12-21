package app.fiche.data

import app.fiche.render.CardDirection
import app.fiche.render.CardLayout
import app.fiche.render.CustomField
import app.fiche.render.ExtraField
import app.fiche.render.FieldMapping
import app.fiche.render.FieldRole
import app.fiche.render.FieldTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

class FieldMappingStoreTest {

    @Test
    fun mappingRoundTripsThroughNoteTypeColumns() {
        val fields = listOf("Word", "Meaning", "Example Translation", "Source")
        val mapping = FieldMapping(
            fields,
            listOf(
                FieldTarget.BuiltIn(FieldRole.WORD),
                FieldTarget.BuiltIn(FieldRole.DEFINITION),
                FieldTarget.Custom("cf_Example_Translation"),
                FieldTarget.Unused,
            ),
            CardLayout.VOCABULARY,
            listOf(CustomField("cf_Example_Translation", "例句译文")),
        )

        val rolesRaw = FicheStore.encodeMappingRoles(mapping)
        assertEquals("""["WORD","DEFINITION","custom:cf_Example_Translation",""]""", rolesRaw)
        val customs = FicheStore.decodeCustomFields(FicheStore.encodeCustomFields(mapping.customFields))
        assertEquals(mapping.customFields, customs)

        val decoded = FicheStore.decodeMapping(fields, rolesRaw, customs, CardLayout.VOCABULARY)
        assertEquals(mapping, decoded)
        assertEquals("例句译文", decoded.displayLabel(2))
        assertEquals(FieldTarget.Unused, decoded.targetAt(3))
    }

    @Test
    fun decodingDropsDanglingCustomTargetsAndUnknownRoles() {
        val fields = listOf("A", "B", "C")
        val rolesRaw = """["WORD","custom:gone","SOMETHING_OLD"]"""
        val decoded = FicheStore.decodeMapping(fields, rolesRaw, emptyList(), CardLayout.FIELDS)
        assertEquals(
            listOf(FieldTarget.BuiltIn(FieldRole.WORD), FieldTarget.Unused, FieldTarget.Unused),
            decoded.targets,
        )
        assertTrue(decoded.customFields.isEmpty())
    }

    @Test
    fun extrasKeepCustomKeysAndTreatLegacyExtraRoleAsCustom() {
        val extras = listOf(
            ExtraField("词性", "v.", FieldRole.PART_OF_SPEECH),
            ExtraField("例句译文", "我说西班牙语。", null, "cf_Example_Translation"),
            ExtraField("来源", "ELE A1", null, "cf_Source"),
        )
        val raw = FicheStore.encodeExtras(extras)
        assertEquals(extras, FicheStore.decodeExtras(raw))

        // Schema v4 wrote role="EXTRA" for generic additional fields; they still decode as custom.
        val legacy = FicheStore.decodeExtras("""[{"label":"附加","value":"x","role":"EXTRA"}]""")
        assertEquals(1, legacy.size)
        assertNull(legacy[0].role)
        assertTrue(legacy[0].isCustom)
        assertEquals("EXTRA", legacy[0].key)
        assertEquals("附加", legacy[0].label)
    }

    @Test
    fun customExtrasWithoutKeyStillDecodeAsCustom() {
        val decoded = FicheStore.decodeExtras("""[{"label":"自定义","value":"v"}]""")
        assertEquals(1, decoded.size)
        assertNull(decoded[0].role)
        assertTrue(decoded[0].isCustom)
    }

    @Test
    fun migrateV4MappingTurnsExtraAndCustomIntoOneToOneCustomFields() {
        val fields = listOf("Word", "Definition", "Example Translation", "Source", "Notes")
        val rolesRaw = """["WORD","DEFINITION","custom:tp","EXTRA","NOTE"]"""
        val customRaw = """[{"id":"tp","label":"例句译文"}]"""
        val migrated = FicheStore.migrateV4Mapping(fields, rolesRaw, customRaw, "{}", CardLayout.VOCABULARY)

        assertEquals(
            listOf(
                FieldTarget.BuiltIn(FieldRole.WORD),
                FieldTarget.BuiltIn(FieldRole.DEFINITION),
                FieldTarget.Custom("cf_Example_Translation"),
                FieldTarget.Custom("cf_Source"),
                FieldTarget.BuiltIn(FieldRole.NOTE),
            ),
            migrated.mapping.targets,
        )
        assertEquals(
            listOf(CustomField("cf_Example_Translation", "例句译文"), CustomField("cf_Source", "Source")),
            migrated.mapping.customFields,
        )
        assertEquals(mapOf("tp" to listOf("cf_Example_Translation"), "EXTRA" to listOf("cf_Source")), migrated.keyRemap)
        assertEquals(CardLayout.VOCABULARY, migrated.mapping.layout)

        // The migrated mapping renders through the regular content columns.
        val content = migrated.mapping.toContent(
            listOf("hablar", "to speak", "I speak Spanish.", "ELE A1", "memo"),
        )
        assertEquals("hablar", content.word)
        assertEquals("to speak", content.definition)
        assertEquals(listOf("例句译文", "Source", "备注"), content.extras.map { it.label })
        assertEquals(listOf("cf_Example_Translation", "cf_Source", "NOTE"), content.extras.map { it.key })
        assertEquals(listOf(null, null, FieldRole.NOTE), content.extras.map { it.role })
    }

    @Test
    fun migrateV4MappingHonoursDisabledCategoriesAndDuplicateRoles() {
        val fields = listOf("Word", "Alias", "Extra", "Custom", "Ignored")
        val rolesRaw = """["WORD","WORD","EXTRA","custom:old",""]"""
        val customRaw = """[{"id":"old","label":"旧自定义"}]"""
        val disabled = """{"roles":["EXTRA","WORD"],"custom":["old"]}"""
        val migrated = FicheStore.migrateV4Mapping(fields, rolesRaw, customRaw, disabled, CardLayout.FIELDS)

        // "WORD" is disabled, so the first Word is unused; duplicates are disabled as well.
        // EXTRA and the disabled custom field are unused too; the empty token follows EXTRA's rule.
        assertEquals(
            listOf(
                FieldTarget.Unused,
                FieldTarget.Unused,
                FieldTarget.Unused,
                FieldTarget.Unused,
                FieldTarget.Unused,
            ),
            migrated.mapping.targets,
        )
        assertTrue(migrated.mapping.customFields.isEmpty())
        assertTrue(migrated.keyRemap.isEmpty())

        // Without disabling, the second WORD becomes a custom field labelled 词条, and the empty
        // token becomes a custom field named after its raw field.
        val enabled = FicheStore.migrateV4Mapping(fields, rolesRaw, customRaw, "{}", CardLayout.FIELDS)
        assertEquals(FieldTarget.BuiltIn(FieldRole.WORD), enabled.mapping.targetAt(0))
        assertEquals(FieldTarget.Custom("cf_Alias"), enabled.mapping.targetAt(1))
        assertEquals("词条", enabled.mapping.displayLabel(1))
        assertEquals(FieldTarget.Custom("cf_Extra"), enabled.mapping.targetAt(2))
        assertEquals("Extra", enabled.mapping.displayLabel(2))
        assertEquals(FieldTarget.Custom("cf_Custom"), enabled.mapping.targetAt(3))
        assertEquals("旧自定义", enabled.mapping.displayLabel(3))
        assertEquals(FieldTarget.Custom("cf_Ignored"), enabled.mapping.targetAt(4))
        assertEquals("Ignored", enabled.mapping.displayLabel(4))
        assertEquals(listOf("cf_Extra", "cf_Ignored"), enabled.keyRemap["EXTRA"])
        assertEquals(listOf("cf_Custom"), enabled.keyRemap["old"])
    }

    @Test
    fun migrateV4PackageConfigRewritesTokensAndDropsUnknownOnes() {
        val raw = JSONObject().apply {
            put("order", "SHUFFLED")
            put("direction", "TARGET_TO_MEANING")
            put("customFields", true)
            put("front", org.json.JSONArray(listOf("WORD", "EXTRA", "custom:tp")))
            put("back", org.json.JSONArray(listOf("DEFINITION", "custom:tp", "OLD_UNKNOWN", "NOTE")))
        }.toString()
        val remap = mapOf("EXTRA" to listOf("cf_Source"), "tp" to listOf("cf_Example_Translation"))
        val out = FicheStore.migrateV4PackageConfig(raw, remap)
        val cfg = FicheStore.decodePackageConfig(out)
        assertEquals(StudyOrder.SHUFFLED, cfg.order)
        assertEquals(CardDirection.TARGET_TO_MEANING, cfg.direction)
        assertTrue(cfg.customFields)
        assertEquals(setOf("WORD", "cf_Source", "cf_Example_Translation"), cfg.frontKeys)
        assertEquals(setOf("DEFINITION", "cf_Example_Translation", "NOTE"), cfg.backKeys)

        // Disabled tokens (absent from the remap) are simply dropped.
        val dropped = FicheStore.migrateV4PackageConfig(raw, mapOf("tp" to listOf("cf_Example_Translation")))
        val droppedCfg = FicheStore.decodePackageConfig(dropped)
        assertEquals(setOf("WORD", "cf_Example_Translation"), droppedCfg.frontKeys)
        assertEquals(setOf("DEFINITION", "cf_Example_Translation", "NOTE"), droppedCfg.backKeys)
    }
}
