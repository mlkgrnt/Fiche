package app.fiche.render

import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class ChoiceTest {

    @Test
    fun starPrefixedOptionsFromCommunitySampleBecomeChoiceLayout() {
        val fields = listOf("Front", "Options", "Back", "Dict")
        val sample = listOf(
            "在 Anki 中，下面关于卡片最小信息原则的说法，正确的是？",
            "*一张卡只包含一个可独立回忆的知识点\n一张卡的答案不能包含多个要点\n所有卡片都必须使用同一个模板\n卡片容量越大越好",
            "卡片设计时主要区分知识单位，而不是把整段内容塞进一张卡。",
            "",
        )
        val mapping = FieldMapping.guess("互动 · 选择题", false, fields, sample)
        assertEquals(CardLayout.CHOICE, mapping.layout)
        assertNotNull(mapping.choiceSpec)

        val content = mapping.toContent(sample)
        assertEquals(CardLayout.CHOICE, content.layout)
        assertEquals(sample[0], content.word)
        assertEquals("卡片设计时主要区分知识单位，而不是把整段内容塞进一张卡。", content.definition)
        val choice = content.choice
        assertNotNull(choice)
        assertEquals(4, choice.options.size)
        assertEquals(setOf(0), choice.correctIndices)
        assertEquals(listOf("A", "B", "C", "D"), choice.options.map { it.label })
        assertEquals("一张卡只包含一个可独立回忆的知识点", choice.options[0].text)
        assertTrue(choice.options.none { it.text.startsWith("*") })
        // Option / answer fields are consumed by the choice structure, not duplicated as extras.
        assertTrue(content.extras.none { it.label == "Options" || it.label == "Correct Answer" })

        val render = CardRenderer.render(content)
        assertTrue(render.front.any { it is Block.Choice })
        val backChoices = render.back.filterIsInstance<Block.Choice>()
        assertEquals(listOf(true, false, false, false), backChoices.map { it.correct })
    }

    @Test
    fun lineBreaksAndMultipleCorrectAnswerTextsAreSupported() {
        val fields = listOf("Question", "Multiple Choice", "Correct Answer", "Extra")
        val sample = listOf(
            "Which are prime?",
            "4<br>5<br>6<br>7",
            "5<br>7",
            "5 and 7 are prime.",
        )
        val mapping = FieldMapping.guess("Advanced Multiple Choice", false, fields, sample)
        assertEquals(CardLayout.CHOICE, mapping.layout)
        val content = mapping.toContent(sample)
        val choice = content.choice
        assertNotNull(choice)
        assertEquals(listOf("4", "5", "6", "7"), choice.options.map { it.text })
        assertEquals(setOf(1, 3), choice.correctIndices)
        assertTrue(choice.multiple)
        assertTrue(choice.isCorrect(setOf(1, 3)))
        assertTrue(!choice.isCorrect(setOf(1)))

        val render = CardRenderer.render(content)
        val backChoices = render.back.filterIsInstance<Block.Choice>()
        assertEquals(listOf(false, true, false, true), backChoices.map { it.correct })
    }

    @Test
    fun separateOptionFieldsAndLetterAnswersFromSharedNoteType() {
        val fields = listOf("number", "question", "a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "answers")
        val sample = mutableListOf("1", "Capital of France?").apply {
            add("Paris"); add("London"); add("Berlin"); add("Madrid")
            repeat(6) { add("") }
            add("A, C")
        }
        val mapping = FieldMapping.guess("Multiple Choice Note Type", false, fields, sample)
        assertEquals(CardLayout.CHOICE, mapping.layout)
        val choice = mapping.toContent(sample).choice
        assertNotNull(choice)
        assertEquals(4, choice.options.size)
        assertEquals("Paris", choice.options[0].text)
        assertEquals(setOf(0, 2), choice.correctIndices)
        assertEquals(FieldRole.WORD, mapping.roleAt(1))
    }

    @Test
    fun bitMaskAnswersAndStarMarkersAreBothHonoured() {
        val fields = listOf("Question", "Option 1", "Option 2", "Option 3", "Option 4", "Answers")
        val sample = listOf("Pick two", "one", "two", "three", "four", "1 0 1 0")
        val spec = ChoiceParser.detectSpec("Quiz", fields, sample)
        assertNotNull(spec)
        val choice = ChoiceParser.buildContent(sample, spec)
        assertNotNull(choice)
        assertEquals(setOf(0, 2), choice.correctIndices)

        val bare = ChoiceParser.parseOptionsText("✓ Alpha\nBeta\n* Gamma\nDelta")
        assertEquals(2, bare.count { it.starred })
        assertEquals(listOf("✓ Alpha", "Beta", "Gamma", "Delta").size, bare.size)
        val content = ChoiceParser.buildContent(listOf("Q", "✓ Alpha\nBeta\n* Gamma\nDelta"), ChoiceSpec(optionsTextFields = listOf(1)))
        assertNotNull(content)
        assertEquals(setOf(0, 2), content.correctIndices)
    }

    @Test
    fun normalCardsAndMalformedChoiceCardsFallBackToRegularLayouts() {
        val basic = FieldMapping.guess("Basic", false, listOf("Front", "Back"), listOf("Q", "A"))
        assertEquals(CardLayout.BASIC, basic.layout)
        assertNull(basic.choiceSpec)

        val malformedFields = listOf("Question", "Options", "Extra")
        val malformedSample = listOf("No stars here", "A\nB\nC", "some note")
        val mapping = FieldMapping.guess("Multiple Choice", false, malformedFields, malformedSample)
        assertTrue(mapping.layout != CardLayout.CHOICE)
        assertNull(mapping.toContent(malformedSample).choice)
    }
}
