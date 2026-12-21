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

    @Test
    fun guessesLayoutsForCommonNoteTypes() {
        val basic = FieldMapping.guess("Basic", false, listOf("Front", "Back"))
        assertEquals(listOf(FieldRole.WORD, FieldRole.DEFINITION), basic.roles)
        assertEquals(CardLayout.BASIC, basic.layout)

        val cloze = FieldMapping.guess("Cloze", true, listOf("Text", "Back Extra"))
        assertEquals(CardLayout.CLOZE, cloze.layout)
        assertEquals(listOf(FieldRole.WORD, FieldRole.EXTRA), cloze.roles)

        val rich = FieldMapping.guess(
            "Rich Note", false, listOf("Expression", "Reading", "Meaning", "Example", "Notes"),
        )
        assertEquals(
            listOf(
                FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.DEFINITION,
                FieldRole.EXAMPLE, FieldRole.NOTE,
            ),
            rich.roles,
        )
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
            vocab.roles,
        )

        val chinese = FieldMapping.guess("单词卡", false, listOf("单词", "释义", "例句"))
        assertEquals(listOf(FieldRole.WORD, FieldRole.DEFINITION, FieldRole.EXAMPLE), chinese.roles)
        assertEquals(CardLayout.VOCABULARY, chinese.layout)

        val unknown = FieldMapping.guess("Custom", false, listOf("甲", "乙"))
        assertEquals(listOf(FieldRole.WORD, FieldRole.EXTRA), unknown.roles)
        assertEquals(CardLayout.FIELDS, unknown.layout)
    }

    @Test
    fun reassigningRoleSwapsInsteadOfDuplicating() {
        val mapping = FieldMapping.guess("Mine", false, listOf("Word", "Notes", "Extra2"))
            .withRole(1, FieldRole.DEFINITION)
            .withRole(0, FieldRole.DEFINITION)
        assertEquals(listOf(FieldRole.DEFINITION, FieldRole.WORD, FieldRole.EXTRA), mapping.roles)
        val layout = mapping.withLayout(CardLayout.FIELDS)
        assertEquals(CardLayout.FIELDS, layout.layout)
        assertEquals(listOf(FieldRole.DEFINITION, FieldRole.WORD, FieldRole.EXTRA), layout.roles)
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
            mapping.roles,
        )
        assertEquals(CardLayout.VOCABULARY, mapping.layout)
        assertEquals("词性", mapping.displayLabel(1))
        assertEquals("同义词", mapping.displayLabel(3))
        assertEquals("Notes", FieldMapping(fields, List(fields.size) { FieldRole.EXTRA }, CardLayout.FIELDS).displayLabel(8))

        // Split the generic 附加 category into self-named custom fields.
        var custom = mapping
            .withAddedCustomField("记忆技巧", "cf1")
            .withCustom(8, "cf1")
            .withAddedCustomField("近义表达")
        val secondId = custom.customFields.last().id
        assertTrue(secondId != "cf1" && secondId != FieldRole.SYNONYM.name)
        custom = custom.withCustom(3, secondId)
        assertEquals("记忆技巧", custom.displayLabel(8))
        assertEquals("近义表达", custom.displayLabel(3))
        assertEquals(listOf("cf1", secondId), listOf(custom.categoryKeyAt(8), custom.categoryKeyAt(3)))
        assertTrue(custom.isCustom(3) && custom.isCustom(8) && !custom.isCustom(0))

        val content = custom.toContent(
            listOf(
                "ubiquitous", "adj.", "present everywhere", "omnipresent", "rare",
                "ubiquitous computing", "ubiquitous / more ubiquitous", "Latin ubique", "everywhere at once",
            ),
        )
        assertEquals(ExtraField("近义表达", "omnipresent", FieldRole.EXTRA, secondId), content.extras[1])
        assertEquals(ExtraField("记忆技巧", "everywhere at once", FieldRole.EXTRA, "cf1"), content.extras.last())
        assertEquals(FieldRole.EXTRA, ExtraField("X", "y").role)
        assertTrue(!ExtraField("X", "y").isCustom)

        val forward = CardRenderer.render(content)
        assertIs<Block.Heading>(forward.front.first())
        val pos = assertIs<Block.Meta>(forward.front[1])
        assertEquals("adj.", pos.inlines.joinToString("") { textOf(it) })
        // Custom fields appear on the answer side by default, in mapping order, before the image.
        assertEquals(
            listOf("释义", "搭配", "反义词", "词形", "词源", "近义表达", "记忆技巧"),
            forward.back.filterIsInstance<Block.Section>().map { it.label },
        )

        // Custom faces can pick individual extra categories, including each custom field separately.
        val customFace = CardRenderer.render(
            content,
            options = RenderOptions(
                frontKeys = setOf(FieldRole.PART_OF_SPEECH.name, secondId),
                backKeys = setOf(FieldRole.WORD.name, FieldRole.COLLOCATION.name, "cf1"),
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
    fun builtInRolesCanBeDisabledAndDeletedCustomFieldsFallBack() {
        val fields = listOf("Word", "Definition", "Meaning Note", "Verb Forms", "Irregular")
        val mapping = FieldMapping.guess("Spanish", false, fields)
            .withRole(3, FieldRole.FORM)
            .withAddedCustomField("不规则变化", "cf1")
            .withCustom(4, "cf1")
        assertEquals("不规则变化", mapping.displayLabel(4))
        assertEquals("词形", mapping.displayLabel(3))

        // Disabling a built-in role drops it from the content without deleting its mapping.
        val disabled = mapping.withRoleDisabled(FieldRole.DEFINITION, true)
        assertEquals(FieldRole.DEFINITION, disabled.roleAt(1))
        val content = disabled.toContent(listOf("hablar", "to speak", "memo", "hablo / hablas", "irregular"))
        assertEquals("", content.definition)
        assertEquals(listOf("备注" to FieldRole.NOTE.name, "词形" to FieldRole.FORM.name, "不规则变化" to "cf1"), content.extras.map { it.label to it.key })
        assertEquals("hablar", content.word)
        val reEnabled = disabled.withRoleDisabled(FieldRole.DEFINITION, false)
        assertEquals("to speak", reEnabled.toContent(listOf("hablar", "to speak", "memo", "hablo / hablas", "irregular")).definition)

        // Disabling a custom field hides it too.
        val customOff = mapping.withCustomDisabled("cf1", true)
        assertEquals(listOf("memo", "hablo / hablas"), customOff.toContent(listOf("hablar", "to speak", "memo", "hablo / hablas", "irregular")).extras.map { it.value })

        // Renaming updates the label used in content.
        val renamed = customOff.withCustomFieldLabel("cf1", "不规则变位")
        assertEquals("不规则变位", renamed.withCustomDisabled("cf1", false).toContent(listOf("hablar", "to speak", "memo", "hablo / hablas", "irregular")).extras.last().label)

        // Deleting a custom field turns its fields back into plain 附加 (raw field name label).
        val removed = mapping.withoutCustomField("cf1")
        assertTrue(removed.customFields.isEmpty())
        val afterDelete = removed.toContent(listOf("hablar", "to speak", "memo", "hablo / hablas", "irregular"))
        val last = afterDelete.extras.last()
        assertEquals("Irregular", last.label)
        assertEquals(FieldRole.EXTRA, last.role)
        assertTrue(!last.isCustom)
    }

    @Test
    fun spanishConjugationDeckGuessesAndCustomMapping() {
        val fields = listOf("西语", "音标", "词性", "释义", "例句", "例句译文", "变位形式", "原形", "不规则变化", "来源")
        val guessed = FieldMapping.guess("ELE西语词汇（含音标）", false, fields)
        assertEquals(CardLayout.VOCABULARY, guessed.layout)
        assertEquals(
            listOf(
                FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.PART_OF_SPEECH, FieldRole.DEFINITION,
                FieldRole.EXAMPLE, FieldRole.EXTRA, FieldRole.FORM, FieldRole.EXTRA, FieldRole.EXTRA, FieldRole.EXTRA,
            ),
            guessed.roles,
        )
        assertEquals("词形", guessed.displayLabel(6))
        assertEquals("原形", guessed.displayLabel(7))

        // Turn 变位形式 / 原形 / 不规则变化 / 来源 into their own fields and disable 来源.
        val custom = guessed
            .withAddedCustomField("变位形式", "cf1").withCustom(6, "cf1")
            .withAddedCustomField("原形", "cf2").withCustom(7, "cf2")
            .withAddedCustomField("不规则变化", "cf3").withCustom(8, "cf3")
            .withAddedCustomField("来源", "cf4").withCustom(9, "cf4")
            .withCustomDisabled("cf4", true)
        val content = custom.toContent(
            listOf(
                "hablar", "/aˈβlaɾ/", "v.", "说话", "Yo hablo español.", "我说西班牙语。",
                "hablo, hablas, habla…", "hablar", "irregular (participio: hablado)", "ELE A1 · V_10",
            ),
        )
        assertEquals("hablar", content.word)
        assertEquals("说话", content.definition)
        // Fixed 例句 stays in its column; the custom fields and the remaining 附加 fields live in extras.
        // 来源 was mapped to the disabled EXTRA role, so it is dropped from the content.
        assertEquals(listOf("词性", "例句译文", "变位形式", "原形", "不规则变化"), content.extras.map { it.label })
        assertEquals(
            listOf(FieldRole.PART_OF_SPEECH, FieldRole.EXTRA, FieldRole.EXTRA, FieldRole.EXTRA, FieldRole.EXTRA),
            content.extras.map { it.role },
        )
        assertEquals(listOf("PART_OF_SPEECH", "EXTRA", "cf1", "cf2", "cf3"), content.extras.map { it.key })
        assertTrue(content.extras.drop(2).all { it.isCustom })
        assertTrue(!content.extras[0].isCustom && !content.extras[1].isCustom)

        val render = CardRenderer.render(content)
        assertIs<Block.Heading>(render.front.first())
        assertEquals(
            listOf("释义", "例句", "例句译文", "变位形式", "原形", "不规则变化"),
            render.back.filterIsInstance<Block.Section>().map { it.label },
        )
        // Selecting only custom categories on the front excludes fixed fields.
        val customFront = CardRenderer.render(
            content,
            options = RenderOptions(frontKeys = setOf("WORD", "cf3"), backKeys = setOf("DEFINITION", "cf1", "cf2")),
        )
        assertEquals("hablar", assertIs<Block.Heading>(customFront.front.first()).inlines.joinToString("") { textOf(it) })
        assertEquals(listOf("不规则变化"), customFront.front.filterIsInstance<Block.Section>().map { it.label })
        assertEquals(listOf("释义", "变位形式", "原形"), customFront.back.filterIsInstance<Block.Section>().map { it.label })
    }

    @Test
    fun customRoleSwapsOnlyFixedRoles() {
        // Extra-storage roles can be assigned to several fields at once without displacing each other.
        val mapping = FieldMapping.guess("Vocab", false, listOf("Word", "Meaning", "Note 1", "Note 2"))
        assertEquals(
            listOf(FieldRole.WORD, FieldRole.DEFINITION, FieldRole.NOTE, FieldRole.EXTRA),
            mapping.roles,
        )
        val both = mapping.withRole(3, FieldRole.NOTE)
        assertEquals(listOf(FieldRole.WORD, FieldRole.DEFINITION, FieldRole.NOTE, FieldRole.NOTE), both.roles)
        val swapped = both.withRole(0, FieldRole.DEFINITION)
        assertEquals(listOf(FieldRole.DEFINITION, FieldRole.WORD, FieldRole.NOTE, FieldRole.NOTE), swapped.roles)

        // Fixed-role swap ignores custom-mapped fields; mapping a field to a custom field clears its built-in role.
        val base = FieldMapping(
            listOf("A", "B", "C"),
            listOf(FieldRole.WORD, FieldRole.DEFINITION, FieldRole.EXTRA),
            CardLayout.BASIC,
        ).withAddedCustomField("自定义", "cf1").withCustom(2, "cf1")
        val withCustom = base.withCustom(1, "cf1")
        assertEquals(listOf(FieldRole.WORD, FieldRole.EXTRA, FieldRole.EXTRA), withCustom.roles)
        assertEquals(listOf(null, "cf1", "cf1"), withCustom.customIds)
        val reassigned = withCustom.withRole(1, FieldRole.WORD)
        assertEquals(FieldRole.EXTRA, reassigned.roleAt(0))
        assertEquals(FieldRole.WORD, reassigned.roleAt(1))
        assertNull(reassigned.customIds.getOrNull(1))
        assertNull(reassigned.customIds.getOrNull(0))
        assertEquals("cf1", reassigned.customIds[2])
        // A custom-mapped field is not a swap target: reassigning it clears its custom mapping and
        // swaps the fixed role with the field that held it, leaving the displaced field as 附加.
        val target = base.withRole(2, FieldRole.WORD)
        assertEquals(FieldRole.EXTRA, target.roleAt(0))
        assertEquals(FieldRole.WORD, target.roleAt(2))
        assertNull(target.customIds.getOrNull(2))

        // Unknown custom ids are ignored.
        assertEquals(base, base.withCustom(0, "missing"))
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
        Block.Divider -> ""
    }
}
