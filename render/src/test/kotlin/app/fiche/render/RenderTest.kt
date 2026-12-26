package app.fiche.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RenderTest {

    // ------------------------------------------------------------------ HTML parsing

    @Test
    fun paragraphsAndInlineFormatting() {
        val blocks = AnkiHtml.parse("<p>Hello <b>world</b> and <i>friends</i></p><p>Second<br>line</p>")
        assertEquals(2, blocks.size)
        val first = assertIs<Block.Paragraph>(blocks[0]).inlines
        assertEquals("Hello world and friends", first.joinToString("") { textOf(it) })
        assertTrue(first.any { it is Inline.Text && it.text == "world" && it.bold })
        assertTrue(first.any { it is Inline.Text && it.text == "friends" && it.italic })

        val second = assertIs<Block.Paragraph>(blocks[1]).inlines
        assertTrue(second.any { it is Inline.Break })
        assertEquals("Second\nline", second.joinToString("") { textOf(it) })
    }

    @Test
    fun listsQuotesCodeAndHeadings() {
        val html = """
            <h2>Title</h2>
            <ul><li>one</li><li>two <b>bold</b></li></ul>
            <ol><li>first</li></ol>
            <blockquote><p>quoted</p></blockquote>
            <pre>fun main() {}</pre>
            <p><code>inline</code></p>
            <hr>
        """.trimIndent()
        val blocks = AnkiHtml.parse(html)
        val heading = assertIs<Block.Heading>(blocks[0])
        assertEquals(2, heading.level)
        assertEquals("Title", heading.inlines.joinToString("") { textOf(it) })

        val ul = assertIs<Block.ListBlock>(blocks[1])
        assertTrue(!ul.ordered)
        assertEquals(2, ul.items.size)
        assertEquals("two bold", ul.items[1].joinToString("") { block -> blockText(block) })

        val ol = assertIs<Block.ListBlock>(blocks[2])
        assertTrue(ol.ordered)

        val quote = assertIs<Block.Quote>(blocks[3])
        assertEquals("quoted", quote.blocks.joinToString("") { blockText(it) })

        val code = assertIs<Block.Code>(blocks[4])
        assertEquals("fun main() {}", code.text)
        val inline = assertIs<Block.Paragraph>(blocks[5]).inlines.single()
        assertTrue(inline is Inline.Text && inline.code)
        assertIs<Block.Divider>(blocks[6])
    }

    @Test
    fun imagesAndAudioSplitOutOfText() {
        val blocks = AnkiHtml.parse("""<div>see <img src="cell.png" alt="cell"> here</div>[sound:hello.wav]""")
        assertEquals(4, blocks.size)
        assertTrue(blocks[0] is Block.Paragraph)
        val image = assertIs<Block.Image>(blocks[1])
        assertEquals("cell.png", image.src)
        assertEquals("cell", image.alt)
        assertEquals("here", blocks[2].let { blockText(it) })
        assertIs<Block.Audio>(blocks[3])
        val audio = AnkiHtml.parse("[sound:hello.wav]").single()
        assertEquals("hello.wav", assertIs<Block.Audio>(audio).name)
    }

    @Test
    fun clozeFrontIsBlankAndBackIsHighlighted() {
        val text = "The {{c1::chloroplast::plant cell}} makes {{c2::chlorophyll}}."
        val front = AnkiHtml.parse(text, clozeIndex = 1, reveal = false).single() as Block.Paragraph
        val blank = front.inlines.filterIsInstance<Inline.ClozeBlank>().single()
        assertEquals("plant cell", blank.hint)
        assertEquals("The  makes chlorophyll.", front.inlines.joinToString("") { textOf(it) })

        val back = AnkiHtml.parse(text, clozeIndex = 1, reveal = true).single() as Block.Paragraph
        val highlighted = back.inlines.filterIsInstance<Inline.Text>().filter { it.cloze }.single()
        assertEquals("chloroplast", highlighted.text)
        assertEquals("The chloroplast makes chlorophyll.", back.inlines.joinToString("") { textOf(it) })

        // card ord 1 (second cloze) is active
        val second = AnkiHtml.parse(text, clozeIndex = 2, reveal = false).single() as Block.Paragraph
        assertEquals(1, second.inlines.filterIsInstance<Inline.ClozeBlank>().size)
        assertEquals("The chloroplast makes .", second.inlines.joinToString("") { textOf(it) })
    }

    @Test
    fun clozeKeepsNestedFormatting() {
        val back = AnkiHtml.parse("A {{c1::<b>bold</b> cat}}", clozeIndex = 1, reveal = true)
            .single() as Block.Paragraph
        val cat = back.inlines.filterIsInstance<Inline.Text>().first { it.text == "bold" }
        assertTrue(cat.bold && cat.cloze)
        val plainCat = back.inlines.filterIsInstance<Inline.Text>().first { it.text.trim() == "cat" }
        assertTrue(plainCat.cloze && !plainCat.bold)
    }

    @Test
    fun latexIsKeptInMonospaceRuns() {
        val blocks = AnkiHtml.parse("Area \\(\\pi r^2\\) and cost \$5")
        val inlines = (blocks.single() as Block.Paragraph).inlines.filterIsInstance<Inline.Text>()
        assertTrue(inlines.any { it.text == "\\(\\pi r^2\\)" && it.code })
        assertEquals("Area \\(\\pi r^2\\) and cost \$5", blocks.single().let { blockText(it) })
    }

    @Test
    fun plainTextAndImageSource() {
        assertEquals("The chloroplast makes chlorophyll.", AnkiHtml.plainText("The {{c1::<b>chloroplast</b>}} makes {{c2::chlorophyll}}.[sound:x.mp3]"))
        assertEquals("cell.png", AnkiHtml.imageSource("""<div><img src="cell.png"></div>"""))
        assertEquals("pic.jpg", AnkiHtml.imageSource(" pic.jpg "))
        assertEquals("https://example.com/a.png", AnkiHtml.imageSource("https://example.com/a.png"))
        assertNull(AnkiHtml.imageSource("just some words"))
        assertNull(AnkiHtml.imageSource("  "))
        assertEquals("中文 图.png", AnkiHtml.mediaName("../collection.media/中文 图.png?v=1"))
        assertTrue(AnkiHtml.isRemote("https://x/y.png"))
    }

    @Test
    fun scriptsAndStylesAreDropped() {
        val blocks = AnkiHtml.parse("<script>alert(1)</script><style>.x{}</style><p>safe</p>")
        assertEquals("safe", blocks.joinToString("") { blockText(it) })
    }

    // ------------------------------------------------------------------ field mapping

    private fun rolesOf(mapping: FieldMapping): List<FieldRole?> =
        mapping.targets.map { (it as? FieldTarget.BuiltIn)?.role }

    @Test
    fun guessesLayoutsForCommonNoteTypes() {
        val basic = FieldMapping.guess("Basic", false, listOf("Front", "Back"))
        assertEquals(listOf(FieldRole.WORD, FieldRole.DEFINITION), rolesOf(basic))
        assertEquals(CardLayout.BASIC, basic.layout)

        // Unmatched fields become custom fields named after the raw field (one-to-one).
        val cloze = FieldMapping.guess("Cloze", true, listOf("Text", "Back Extra"))
        assertEquals(CardLayout.CLOZE, cloze.layout)
        assertEquals(listOf(FieldRole.WORD, null), rolesOf(cloze))
        assertEquals(listOf("Back Extra"), cloze.customFields.map { it.label })
        assertEquals("Back Extra", cloze.displayLabel(1))
        assertTrue(cloze.isCustom(1))

        val rich = FieldMapping.guess(
            "Rich Note", false, listOf("Expression", "Reading", "Meaning", "Example", "Notes"),
        )
        assertEquals(
            listOf(
                FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.DEFINITION,
                FieldRole.EXAMPLE, FieldRole.NOTE,
            ),
            rolesOf(rich),
        )
        assertTrue(rich.customFields.isEmpty())
        assertEquals(CardLayout.VOCABULARY, rich.layout)

        val vocab = FieldMapping.guess(
            "Vocab", false,
            listOf("Word", "Definition", "Translation", "Example", "Pronunciation", "Image"),
        )
        assertEquals(CardLayout.VOCABULARY, vocab.layout)
        assertEquals(
            listOf(
                FieldRole.WORD, FieldRole.DEFINITION, FieldRole.TRANSLATION,
                FieldRole.EXAMPLE, FieldRole.PRONUNCIATION, FieldRole.IMAGE,
            ),
            rolesOf(vocab),
        )

        val chinese = FieldMapping.guess("单词卡", false, listOf("单词", "释义", "例句"))
        assertEquals(listOf(FieldRole.WORD, FieldRole.DEFINITION, FieldRole.EXAMPLE), rolesOf(chinese))
        assertEquals(CardLayout.VOCABULARY, chinese.layout)

        val unknown = FieldMapping.guess("Custom", false, listOf("甲", "乙"))
        assertEquals(listOf(FieldRole.WORD, null), rolesOf(unknown))
        assertEquals(CardLayout.FIELDS, unknown.layout)
        assertEquals(listOf("乙"), unknown.customFields.map { it.label })
        assertEquals("乙", unknown.displayLabel(1))
        // Raw fields keep a readable, unique custom-field id.
        assertEquals("cf_乙", unknown.customFields.single().id)
    }

    @Test
    fun unmatchedFieldsBecomeDistinctCustomFields() {
        val fields = listOf("Word", "Notes", "Source", "Source")
        val mapping = FieldMapping.guess("Deck", false, fields)
        assertEquals(listOf(FieldRole.WORD, FieldRole.NOTE, null, null), rolesOf(mapping))
        assertEquals(2, mapping.customFields.size)
        assertEquals(listOf("Source", "Source"), mapping.customFields.map { it.label })
        assertTrue(mapping.customFields[0].id != mapping.customFields[1].id)
        assertEquals(mapping.customFields[0].id, mapping.categoryKeyAt(2))
        assertEquals(mapping.customFields[1].id, mapping.categoryKeyAt(3))
        // Every raw field has exactly one target: 2 built-ins + 2 custom fields.
        assertEquals(listOf("Word", "Notes", "Source", "Source"), mapping.fields)
        assertTrue(mapping.targets.none { it == FieldTarget.Unused })
        // Lookups by role / custom id return null (not -1) when nothing is mapped to them.
        assertEquals(0, mapping.indexOfRole(FieldRole.WORD))
        assertEquals(1, mapping.indexOfRole(FieldRole.NOTE))
        assertNull(mapping.indexOfRole(FieldRole.IMAGE))
        assertEquals("Word", mapping.fieldFor(FieldRole.WORD))
        assertNull(mapping.fieldFor(FieldRole.DEFINITION))
        assertEquals(2, mapping.indexOfCustom(mapping.customFields[0].id))
        assertEquals(3, mapping.indexOfCustom(mapping.customFields[1].id))
        assertNull(mapping.indexOfCustom("missing"))
    }

    @Test
    fun reassigningRoleSwapsInsteadOfDuplicating() {
        val mapping = FieldMapping.guess("Mine", false, listOf("Word", "Notes", "Extra2"))
        assertEquals(listOf(FieldRole.WORD, FieldRole.NOTE, null), rolesOf(mapping))
        // NOTE moves from field 1 to field 0? No: swap two built-in roles.
        val swapped = mapping
            .withBuiltIn(1, FieldRole.DEFINITION)
            .withBuiltIn(0, FieldRole.DEFINITION)
        assertEquals(listOf(FieldRole.DEFINITION, FieldRole.WORD, null), rolesOf(swapped))
        assertEquals(CardLayout.VOCABULARY, swapped.layout)
        val layout = swapped.withLayout(CardLayout.FIELDS)
        assertEquals(CardLayout.FIELDS, layout.layout)
        assertEquals(listOf(FieldRole.DEFINITION, FieldRole.WORD, null), rolesOf(layout))

        // Moving a built-in role to a custom-mapped field leaves the displaced field unused and
        // drops the custom field that no longer belongs to any raw field.
        val moved = mapping.withBuiltIn(2, FieldRole.NOTE)
        assertEquals(listOf(FieldRole.WORD, null, FieldRole.NOTE), rolesOf(moved))
        assertEquals(FieldTarget.Unused, moved.targetAt(1))
        assertTrue(moved.customFields.isEmpty())
    }

    // ------------------------------------------------------------------ card layouts

    @Test
    fun vocabularyLayoutSeparatesFrontAndBack() {
        val mapping = FieldMapping.guess(
            "Vocab", false,
            listOf("Word", "Definition", "Translation", "Example", "Pronunciation", "Notes"),
        )
        val content = mapping.toContent(
            listOf(
                "photosynthesis",
                "The process by which <i>green plants</i> convert light.",
                "光合作用",
                "Plants do it <b>daily</b>.",
                "ˌfoʊtoʊˈsɪnθəsɪs [sound:hello.wav]",
                "<div>exam note</div>",
            ),
        )
        assertEquals(CardLayout.VOCABULARY, content.layout)
        assertEquals(1, content.extras.size)

        val render = CardRenderer.render(content)
        val heading = assertIs<Block.Heading>(render.front[0])
        assertEquals("photosynthesis", heading.inlines.joinToString("") { textOf(it) })
        assertIs<Block.Meta>(render.front[1])
        assertIs<Block.Audio>(render.front[2])

        val sections = render.back.filterIsInstance<Block.Section>()
        assertEquals(listOf("释义", "翻译", "例句", "备注"), sections.map { it.label })
        val def = sections[0].blocks.single() as Block.Paragraph
        assertTrue(def.inlines.any { it is Inline.Text && it.text == "green plants" && it.italic })
        val example = sections[2].blocks.single() as Block.Paragraph
        assertTrue(example.inlines.any { it is Inline.Text && it.text == "daily" && it.bold })
    }

    @Test
    fun basicAndFieldsLayouts() {
        val basic = FieldMapping.guess("Basic", false, listOf("Front", "Back")).toContent(
            listOf("photosynthesis", "The process... <i>Chlorophyll</i>"),
        )
        val basicRender = CardRenderer.render(basic)
        assertEquals("photosynthesis", basicRender.front.joinToString("") { blockText(it) })
        assertEquals("The process... Chlorophyll", basicRender.back.joinToString("") { blockText(it) })

        val fields = FieldMapping.guess("Custom", false, listOf("甲", "乙")).toContent(listOf("问题", "答案"))
        val fieldsRender = CardRenderer.render(fields)
        assertEquals("问题", fieldsRender.front.joinToString("") { blockText(it) })
        val sections = fieldsRender.back.filterIsInstance<Block.Section>()
        assertEquals(listOf("词条", "乙"), sections.map { it.label })
    }

    @Test
    fun clozeLayoutUsesCardOrdinal() {
        val mapping = FieldMapping.guess("Cloze", true, listOf("Text", "Back Extra"))
        val content = mapping.toContent(
            listOf("The {{c1::chloroplast}} makes {{c2::chlorophyll}}.", "Recall: <i>plants</i>"),
        )
        val first = CardRenderer.render(content, clozeOrd = 0)
        val front = (first.front.single() as Block.Paragraph).inlines
        assertTrue(front.any { it is Inline.ClozeBlank })
        val revealed = (first.back[0] as Block.Paragraph).inlines.filterIsInstance<Inline.Text>().filter { it.cloze }
        assertEquals(listOf("chloroplast"), revealed.map { it.text })
        val extra = first.back.filterIsInstance<Block.Section>().single()
        assertEquals("Back Extra", extra.label)

        val second = CardRenderer.render(content, clozeOrd = 1)
        val secondRevealed = (second.back[0] as Block.Paragraph).inlines
            .filterIsInstance<Inline.Text>().filter { it.cloze }
        assertEquals(listOf("chlorophyll"), secondRevealed.map { it.text })
    }

    @Test
    fun clozeSourceFallsBackToExtraField() {
        val content = NoteContent(
            layout = CardLayout.CLOZE,
            word = "not a cloze",
            extras = listOf(ExtraField("Text", "A {{c1::cat}}"), ExtraField("Hint", "h")),
        )
        val render = CardRenderer.render(content, clozeOrd = 0)
        assertTrue(render.front.joinToString("") { blockText(it) } == "A cat".replace("cat", ""))
        val backText = render.back.first().let { blockText(it) }
        assertEquals("A cat", backText)
        assertEquals(listOf("Hint"), render.back.filterIsInstance<Block.Section>().map { it.label })
    }

    // ------------------------------------------------------------------ direction & custom fields

    @Test
    fun reverseDirectionShowsMeaningFirstAndWordOnBack() {
        val vocab = FieldMapping.guess(
            "Vocab", false,
            listOf("Word", "Definition", "Translation", "Example", "Pronunciation", "Notes"),
        ).toContent(
            listOf(
                "serendipity", "意外发现珍宝的运气", "机缘巧合",
                "Finding this café was pure luck.", "/ˌserənˈdɪpɪti/", "mnemonic",
            ),
        )
        val reverse = CardRenderer.render(vocab, options = RenderOptions(direction = CardDirection.MEANING_TO_TARGET))
        val frontSections = reverse.front.filterIsInstance<Block.Section>()
        assertEquals(listOf("释义", "翻译"), frontSections.map { it.label })
        assertTrue(reverse.front.none { it is Block.Heading })
        val backHeading = assertIs<Block.Heading>(reverse.back.first())
        assertEquals("serendipity", backHeading.inlines.joinToString("") { textOf(it) })
        val backSections = reverse.back.filterIsInstance<Block.Section>()
        assertEquals(listOf("例句", "备注"), backSections.map { it.label })
        assertTrue(reverse.back.any { it is Block.Meta })
        // The meaning is not repeated on the answer side.
        assertTrue(backSections.none { it.label == "释义" || it.label == "翻译" })

        val basic = FieldMapping.guess("Basic", false, listOf("Front", "Back")).toContent(
            listOf("photosynthesis", "The process by which plants convert light."),
        )
        val basicReverse = CardRenderer.render(basic, options = RenderOptions(direction = CardDirection.MEANING_TO_TARGET))
        assertTrue(basicReverse.front.joinToString("") { blockText(it) }.contains("The process"))
        assertEquals("photosynthesis", basicReverse.back.joinToString("") { blockText(it) })

        // Cloze ignores direction; an empty meaning falls back to the word on the front.
        val cloze = FieldMapping.guess("Cloze", true, listOf("Text", "Back Extra")).toContent(
            listOf("The {{c1::chloroplast}} makes glucose.", "extra"),
        )
        val clozeReverse = CardRenderer.render(cloze, clozeOrd = 0, options = RenderOptions(direction = CardDirection.MEANING_TO_TARGET))
        assertTrue(clozeReverse.front.single() is Block.Paragraph)
        assertTrue(clozeReverse.front.joinToString("") { blockText(it) } == "The  makes glucose.")
    }

    @Test
    fun customRolesSelectFieldsForFrontAndBack() {
        val content = FieldMapping.guess(
            "Vocab", false,
            listOf("Word", "Definition", "Translation", "Example", "Pronunciation", "Notes"),
        ).toContent(
            listOf(
                "serendipity", "意外发现珍宝的运气", "机缘巧合",
                "Finding this café was pure luck.", "/ˌserənˈdɪpɪti/", "mnemonic",
            ),
        )
        val reverse = CardRenderer.render(
            content,
            options = RenderOptions(
                frontKeys = setOf(FieldRole.TRANSLATION.name),
                backKeys = setOf(FieldRole.WORD.name, FieldRole.PRONUNCIATION.name, FieldRole.NOTE.name),
            ),
        )
        assertEquals(listOf("翻译"), reverse.front.filterIsInstance<Block.Section>().map { it.label })
        assertEquals(1, reverse.front.count { it is Block.Section })
        val heading = assertIs<Block.Heading>(reverse.back.first())
        assertEquals("serendipity", heading.inlines.joinToString("") { textOf(it) })
        assertTrue(reverse.back.any { it is Block.Meta })
        assertEquals(listOf("备注"), reverse.back.filterIsInstance<Block.Section>().map { it.label })

        // An empty selection falls back to the layout default instead of producing a blank face.
        val fallback = CardRenderer.render(content, options = RenderOptions(frontKeys = emptySet(), backKeys = emptySet()))
        assertIs<Block.Heading>(fallback.front.first())
        assertEquals(listOf("释义", "翻译", "例句", "备注"), fallback.back.filterIsInstance<Block.Section>().map { it.label })

        // Cloze: backKeys filters the additional fields, the cloze itself stays intact.
        val cloze = FieldMapping.guess("Cloze", true, listOf("Text", "Back Extra")).toContent(
            listOf("The {{c1::chloroplast}} makes {{c2::chlorophyll}}.", "Recall: plants"),
        )
        val filtered = CardRenderer.render(cloze, clozeOrd = 0, options = RenderOptions(backKeys = setOf(FieldRole.WORD.name)))
        assertTrue(filtered.back.filterIsInstance<Block.Section>().isEmpty())
        assertTrue(filtered.back.first() is Block.Paragraph)
        assertTrue(filtered.back.joinToString("") { blockText(it) }.startsWith("The chloroplast makes"))
    }

    // ------------------------------------------------------------------ richer vocabulary roles

    @Test
    fun richerVocabularyRolesAndCustomFields() {
        val fields = listOf(
            "Word", "Part of Speech", "Definition", "Synonyms", "Antonyms",
            "Collocation", "Word Forms", "Etymology", "Notes",
        )
        val mapping = FieldMapping.guess("Rich Vocab", false, fields)
        assertEquals(
            listOf(
                FieldRole.WORD, FieldRole.PART_OF_SPEECH, FieldRole.DEFINITION, FieldRole.SYNONYM,
                FieldRole.ANTONYM, FieldRole.COLLOCATION, FieldRole.FORM, FieldRole.ETYMOLOGY, FieldRole.NOTE,
            ),
            rolesOf(mapping),
        )
        assertEquals(CardLayout.VOCABULARY, mapping.layout)
        assertEquals("词性", mapping.displayLabel(1))
        assertEquals("同义词", mapping.displayLabel(3))
        assertTrue(mapping.customFields.isEmpty())

        // Turn the Synonyms / Notes fields into named custom fields; their ids are derived from
        // the raw field names and stay stable when the label is renamed.
        val custom = mapping
            .withCustom(3, "近义表达")
            .withCustom(8, "记忆技巧")
        val synonymsId = custom.customAt(3)!!.id
        val notesId = custom.customAt(8)!!.id
        assertEquals("记忆技巧", custom.displayLabel(8))
        assertEquals("近义表达", custom.displayLabel(3))
        assertEquals(listOf(synonymsId, notesId), listOf(custom.categoryKeyAt(3), custom.categoryKeyAt(8)))
        assertTrue(custom.isCustom(3) && custom.isCustom(8) && !custom.isCustom(0))
        assertEquals(listOf("cf_Synonyms", "cf_Notes"), listOf(synonymsId, notesId))
        val renamed = custom.withCustom(8, "记忆方法")
        assertEquals(notesId, renamed.customAt(8)!!.id)
        assertEquals("记忆方法", renamed.displayLabel(8))

        val content = custom.toContent(
            listOf(
                "ubiquitous", "adj.", "present everywhere", "omnipresent", "rare",
                "ubiquitous computing", "ubiquitous / more ubiquitous", "Latin ubique", "everywhere at once",
            ),
        )
        assertEquals(ExtraField("近义表达", "omnipresent", null, synonymsId), content.extras[1])
        assertEquals(ExtraField("记忆技巧", "everywhere at once", null, notesId), content.extras.last())
        val plainExtra = ExtraField("X", "y")
        assertNull(plainExtra.role)
        assertTrue(plainExtra.isCustom)

        val forward = CardRenderer.render(content)
        assertIs<Block.Heading>(forward.front.first())
        val pos = assertIs<Block.Meta>(forward.front[1])
        assertEquals("adj.", pos.inlines.joinToString("") { textOf(it) })
        // Custom fields appear on the answer side by default, in mapping order, before the image.
        assertEquals(
            listOf("释义", "搭配", "反义词", "词形", "词源", "近义表达", "记忆技巧"),
            forward.back.filterIsInstance<Block.Section>().map { it.label },
        )

        // Custom faces can pick individual categories, including each custom field separately.
        val customFace = CardRenderer.render(
            content,
            options = RenderOptions(
                frontKeys = setOf(FieldRole.PART_OF_SPEECH.name, synonymsId),
                backKeys = setOf(FieldRole.WORD.name, FieldRole.COLLOCATION.name, notesId),
            ),
        )
        assertEquals(listOf("近义表达"), customFace.front.filterIsInstance<Block.Section>().map { it.label })
        assertTrue(customFace.front.any { it is Block.Meta })
        assertEquals(listOf("搭配", "记忆技巧"), customFace.back.filterIsInstance<Block.Section>().map { it.label })
        assertEquals("ubiquitous", assertIs<Block.Heading>(customFace.back.first()).inlines.joinToString("") { textOf(it) })

        // Reverse direction still shows custom fields on the answer side.
        val reverse = CardRenderer.render(content, options = RenderOptions(direction = CardDirection.MEANING_TO_TARGET))
        assertEquals(
            listOf("搭配", "反义词", "词形", "词源", "近义表达", "记忆技巧"),
            reverse.back.filterIsInstance<Block.Section>().map { it.label },
        )
        assertTrue(reverse.front.none { it is Block.Section && it.label == "近义表达" })
    }

    @Test
    fun builtInAndCustomFieldsCanBeEditedAndDeleted() {
        val fields = listOf("Word", "Definition", "Meaning Note", "Verb Forms", "Irregular")
        val mapping = FieldMapping.guess("Spanish", false, fields)
        // "Irregular" is unmatched and starts out as a custom field named after the raw field.
        assertEquals(listOf(FieldRole.WORD, FieldRole.DEFINITION, FieldRole.NOTE, FieldRole.FORM, null), rolesOf(mapping))
        assertEquals("Irregular", mapping.displayLabel(4))
        assertEquals("词形", mapping.displayLabel(3))
        val custom = mapping.withCustom(4, "不规则变化")
        val irregularId = custom.customAt(4)!!.id
        assertEquals("cf_Irregular", irregularId)
        assertEquals("不规则变化", custom.displayLabel(4))

        val values = listOf("hablar", "to speak", "memo", "hablo / hablas", "irregular")
        val content = custom.toContent(values)
        assertEquals(
            listOf("备注" to "NOTE", "词形" to "FORM", "不规则变化" to irregularId),
            content.extras.map { it.label to it.key },
        )
        assertEquals("hablar", content.word)

        // Deleting the built-in 释义 mapping removes the definition column; restoring it brings it back.
        val withoutDefinition = custom.withoutTarget(1)
        assertEquals(FieldTarget.Unused, withoutDefinition.targetAt(1))
        assertEquals("", withoutDefinition.toContent(values).definition)
        assertEquals(listOf("memo", "hablo / hablas", "irregular"), withoutDefinition.toContent(values).extras.map { it.value })
        val restored = withoutDefinition.withBuiltIn(1, FieldRole.DEFINITION)
        assertEquals("to speak", restored.toContent(values).definition)

        // Deleting the custom field drops it from the content and from the custom field list.
        val withoutCustom = custom.withoutTarget(4)
        assertTrue(withoutCustom.customFields.isEmpty())
        val afterDelete = withoutCustom.toContent(values)
        assertEquals(listOf("备注", "词形"), afterDelete.extras.map { it.label })
        assertEquals("hablar", afterDelete.word)
        assertEquals("to speak", afterDelete.definition)

        // Turning a built-in field into a custom field frees the built-in role.
        val converted = custom.withCustom(2, "记忆备注")
        assertEquals(null, converted.roleAt(2))
        assertTrue(converted.isCustom(2))
        assertEquals("记忆备注", converted.displayLabel(2))
    }

    @Test
    fun spanishConjugationDeckGuessesAndCustomMapping() {
        val fields = listOf("西语", "音标", "词性", "释义", "例句", "例句译文", "变位形式", "原形", "不规则变化", "来源")
        val guessed = FieldMapping.guess("ELE西语词汇（含音标）", false, fields)
        assertEquals(CardLayout.VOCABULARY, guessed.layout)
        assertEquals(
            listOf(
                FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.PART_OF_SPEECH, FieldRole.DEFINITION,
                FieldRole.EXAMPLE, null, FieldRole.FORM, null, null, null,
            ),
            rolesOf(guessed),
        )
        // Every unmatched raw field automatically became its own custom field.
        assertEquals(listOf("例句译文", "原形", "不规则变化", "来源"), guessed.customFields.map { it.label })
        assertEquals("词形", guessed.displayLabel(6))
        assertEquals("原形", guessed.displayLabel(7))
        assertTrue(guessed.isCustom(5) && !guessed.isCustom(6))

        // Remove the 来源 field to hide it everywhere.
        val custom = guessed.withoutTarget(9)
        val content = custom.toContent(
            listOf(
                "hablar", "/aˈβlaɾ/", "v.", "说话", "Yo hablo español.", "我说西班牙语。",
                "hablo, hablas, habla…", "hablar", "irregular (participio: hablado)", "ELE A1 · V_10",
            ),
        )
        assertEquals("hablar", content.word)
        assertEquals("说话", content.definition)
        assertEquals(listOf("词性", "例句译文", "词形", "原形", "不规则变化"), content.extras.map { it.label })
        assertEquals(
            listOf(FieldRole.PART_OF_SPEECH, null, FieldRole.FORM, null, null),
            content.extras.map { it.role },
        )
        assertEquals(
            listOf("PART_OF_SPEECH", "cf_例句译文", "FORM", "cf_原形", "cf_不规则变化"),
            content.extras.map { it.key },
        )
        assertTrue(content.extras[1].isCustom && content.extras[3].isCustom && content.extras[4].isCustom)
        assertTrue(!content.extras[0].isCustom && !content.extras[2].isCustom)

        val render = CardRenderer.render(content)
        assertIs<Block.Heading>(render.front.first())
        assertEquals(
            listOf("释义", "例句", "词形", "例句译文", "原形", "不规则变化"),
            render.back.filterIsInstance<Block.Section>().map { it.label },
        )
        // Selecting only custom categories on the front excludes fixed fields.
        val customFront = CardRenderer.render(
            content,
            options = RenderOptions(
                frontKeys = setOf("WORD", "cf_不规则变化"),
                backKeys = setOf("DEFINITION", "cf_例句译文", "cf_原形"),
            ),
        )
        assertEquals("hablar", assertIs<Block.Heading>(customFront.front.first()).inlines.joinToString("") { textOf(it) })
        assertEquals(listOf("不规则变化"), customFront.front.filterIsInstance<Block.Section>().map { it.label })
        assertEquals(listOf("释义", "例句译文", "原形"), customFront.back.filterIsInstance<Block.Section>().map { it.label })
    }

    @Test
    fun mappingStaysOneToOneWhenEditingTargets() {
        val mapping = FieldMapping.guess("Vocab", false, listOf("Word", "Meaning", "Note 1", "Note 2"))
        assertEquals(listOf(FieldRole.WORD, FieldRole.DEFINITION, FieldRole.NOTE, null), rolesOf(mapping))
        assertEquals("Note 2", mapping.displayLabel(3))

        // NOTE is already held by field 2: moving it to the custom field 3 leaves field 2 unused.
        val both = mapping.withBuiltIn(3, FieldRole.NOTE)
        assertEquals(listOf(FieldRole.WORD, FieldRole.DEFINITION, null, FieldRole.NOTE), rolesOf(both))
        assertEquals(FieldTarget.Unused, both.targetAt(2))
        assertTrue(both.customFields.isEmpty())

        val swapped = both.withBuiltIn(0, FieldRole.NOTE)
        assertEquals(listOf(FieldRole.NOTE, FieldRole.DEFINITION, null, FieldRole.WORD), rolesOf(swapped))
        assertEquals(FieldRole.WORD, swapped.roleAt(3))

        val base = FieldMapping(
            listOf("A", "B", "C"),
            listOf(
                FieldTarget.BuiltIn(FieldRole.WORD),
                FieldTarget.BuiltIn(FieldRole.DEFINITION),
                FieldTarget.Unused,
            ),
            CardLayout.BASIC,
        )
        val converted = base.withCustom(1, "自定义")
        assertEquals(null, converted.roleAt(1))
        assertTrue(converted.isCustom(1))
        assertEquals("自定义", converted.displayLabel(1))
        val customId = converted.customAt(1)!!.id
        // Renaming keeps the same custom field id.
        assertEquals(customId, converted.withCustom(1, "改名").customAt(1)!!.id)
        // Mapping a custom-mapped field back to a built-in role drops the custom field and leaves
        // the displaced built-in field unused.
        val back = converted.withBuiltIn(1, FieldRole.WORD)
        assertEquals(listOf(null, FieldRole.WORD, null), rolesOf(back))
        assertEquals(FieldRole.WORD, back.roleAt(1))
        assertEquals(FieldTarget.Unused, back.targetAt(0))
        assertTrue(back.customFields.isEmpty())

        // Dangling custom targets are repaired when sanitizing.
        val cleaned = FieldMapping(
            listOf("A"),
            listOf(FieldTarget.Custom("missing")),
            CardLayout.FIELDS,
        ).sanitized()
        assertEquals(FieldTarget.Unused, cleaned.targetAt(0))
        assertTrue(cleaned.customFields.isEmpty())
    }

    // ------------------------------------------------------------------ helpers

    private fun textOf(inline: Inline): String = when (inline) {
        is Inline.Text -> inline.text
        is Inline.ClozeBlank -> ""
        Inline.Break -> "\n"
    }

    private fun blockText(block: Block): String = when (block) {
        is Block.Paragraph -> block.inlines.joinToString("") { textOf(it) }
        is Block.Heading -> block.inlines.joinToString("") { textOf(it) }
        is Block.Meta -> block.inlines.joinToString("") { textOf(it) }
        is Block.ListBlock -> block.items.joinToString(" ") { item -> item.joinToString("") { blockText(it) } }
        is Block.Quote -> block.blocks.joinToString("") { blockText(it) }
        is Block.Code -> block.text
        is Block.Image -> block.alt ?: ""
        is Block.Audio -> ""
        is Block.Section -> block.blocks.joinToString("") { blockText(it) }
        is Block.Choice -> block.label + " " + block.blocks.joinToString("") { blockText(it) }
        Block.Divider -> ""
    }
}
