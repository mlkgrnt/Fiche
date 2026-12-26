package app.fiche.render

/**
 * A field kept as a tagged extra. [role] is the built-in role it belongs to, or null for a
 * custom field (and for legacy extras imported before v0.8); [key] is the category key used for
 * filtering and ordering: [FieldRole.name] for built-in roles or the [CustomField.id] of a
 * user-defined field.
 */
data class ExtraField(
    val label: String,
    val value: String,
    val role: FieldRole? = null,
    val key: String = role?.name ?: "",
) {
    val isCustom: Boolean get() = role == null
}

/** Structured card content after import-time field mapping. Raw values are Anki field HTML. */
data class NoteContent(
    val layout: CardLayout,
    val word: String = "",
    val definition: String = "",
    val translation: String = "",
    val example: String = "",
    val pronunciation: String = "",
    val image: String = "",
    val extras: List<ExtraField> = emptyList(),
    /** Parsed multiple-choice options and correct indices; non-null only for CHOICE notes with valid data. */
    val choice: ChoiceContent? = null,
)

data class CardRender(val front: List<Block>, val back: List<Block>)

/** Which language the question side asks for. */
enum class CardDirection(val label: String) {
    /** Front shows the target-language word, the answer side reveals its meaning. */
    TARGET_TO_MEANING("看词想义"),

    /** Front shows the native-language meaning, the answer side reveals the target word. */
    MEANING_TO_TARGET("看义想词"),
}

/**
 * Rendering preferences for a package's cards.
 *
 * - [direction] flips the default front/back layout for non-cloze cards.
 * - When [frontKeys] / [backKeys] are non-null they override the layout defaults: that side only
 *   shows blocks belonging to the chosen categories. Category keys are [FieldRole.name] for
 *   built-in roles or a [CustomField.id] for custom fields. A side that ends up empty falls back
 *   to the layout default.
 * - Cloze cards ignore the direction (the cloze text must always be on the question side);
 *   [backKeys] still filters which additional fields are shown on the answer side.
 */
data class RenderOptions(
    val direction: CardDirection = CardDirection.TARGET_TO_MEANING,
    val frontKeys: Set<String>? = null,
    val backKeys: Set<String>? = null,
) {
    val customized: Boolean get() = frontKeys != null || backKeys != null
}

/**
 * Lays out one note as a question side and an answer side according to its [CardLayout].
 * Anki templates and CSS are intentionally ignored; everything here is native Compose content.
 */
object CardRenderer {

    /** Wildcard used in the default key sets: include every custom field on that face. */
    private const val ALL_CUSTOM = "*"

    /**
     * @param clozeOrd zero-based card ordinal; for cloze layouts card `ord` reveals cloze `ord + 1`.
     */
    fun render(
        note: NoteContent,
        clozeOrd: Int = -1,
        options: RenderOptions = RenderOptions(),
    ): CardRender = when (note.layout) {
        CardLayout.VOCABULARY -> vocabulary(note, options)
        CardLayout.BASIC -> basic(note, options)
        CardLayout.CLOZE -> cloze(note, if (clozeOrd >= 0) clozeOrd + 1 else 0, options)
        CardLayout.CHOICE -> if (note.choice != null) choice(note, note.choice!!) else fields(note, options)
        CardLayout.FIELDS -> fields(note, options)
    }

    /**
     * Renders a choice note as a static question/answer preview (used by the card library).
     * The study screen drives its own interactive option rows and uses [ChoiceContent] directly.
     */
    private fun choice(note: NoteContent, choice: ChoiceContent): CardRender {
        val stem = if (note.word.isNotBlank()) AnkiHtml.parse(note.word) else emptyList()
        fun options(markCorrect: Boolean): List<Block> = choice.options.mapIndexed { index, option ->
            Block.Choice(
                label = option.label,
                blocks = listOf(Block.Paragraph(listOf(Inline.Text(option.text)))),
                correct = if (markCorrect) index in choice.correctIndices else null,
            )
        }
        val front = stem + options(false)
        val back = ArrayList<Block>()
        back += stem
        back += options(true)
        if (note.definition.isNotBlank()) {
            back += Block.Section(RenderLabels.roleLabel(FieldRole.DEFINITION), AnkiHtml.parse(note.definition))
        }
        if (note.translation.isNotBlank()) {
            back += Block.Section(RenderLabels.roleLabel(FieldRole.TRANSLATION), AnkiHtml.parse(note.translation))
        }
        if (note.example.isNotBlank()) {
            back += Block.Section(RenderLabels.roleLabel(FieldRole.EXAMPLE), AnkiHtml.parse(note.example))
        }
        back += supportingBlocks(note.pronunciation, meta = true)
        back += extraSections(note.extras)
        imageBlock(note.image)?.let { back += it }
        return CardRender(front, back)
    }

    // ------------------------------------------------------------------ layouts

    private fun vocabulary(note: NoteContent, options: RenderOptions): CardRender {
        val forward = options.direction == CardDirection.TARGET_TO_MEANING
        val defaultFront: List<Block>
        val defaultBack: List<Block>
        if (forward) {
            defaultFront = pickParts(note, wordAsHeading = true, keys = FRONT_WORD_KEYS)
            val back = ArrayList<Block>()
            back += pickParts(note, wordAsHeading = true, keys = MEANING_AND_EXAMPLE_KEYS)
            if (back.isEmpty() && note.word.isNotBlank()) back += AnkiHtml.parse(note.word)
            defaultBack = back
        } else {
            defaultFront = pickParts(note, wordAsHeading = true, keys = MEANING_ONLY_KEYS)
            defaultBack = pickParts(note, wordAsHeading = true, keys = REVEAL_WORD_KEYS)
        }
        val front = when {
            options.frontKeys != null -> pickParts(note, true, options.frontKeys).ifEmpty { defaultFront.ifEmpty { fallbackFront(note) } }
            else -> defaultFront.ifEmpty { fallbackFront(note) }
        }
        val back = when {
            options.backKeys != null -> pickParts(note, true, options.backKeys).ifEmpty { defaultBack }
            else -> defaultBack
        }
        return CardRender(front, back)
    }

    private fun basic(note: NoteContent, options: RenderOptions): CardRender {
        val forward = options.direction == CardDirection.TARGET_TO_MEANING
        val forwardFront = if (note.word.isNotBlank()) AnkiHtml.parse(note.word) else emptyList()
        val forwardBack = ArrayList<Block>()
        if (note.definition.isNotBlank()) forwardBack += AnkiHtml.parse(note.definition)
        if (note.translation.isNotBlank()) forwardBack += Block.Section(RenderLabels.roleLabel(FieldRole.TRANSLATION), AnkiHtml.parse(note.translation))
        if (note.example.isNotBlank()) forwardBack += Block.Section(RenderLabels.roleLabel(FieldRole.EXAMPLE), AnkiHtml.parse(note.example))
        forwardBack += supportingBlocks(note.pronunciation, meta = true)
        forwardBack += extraSections(note.extras)
        imageBlock(note.image)?.let { forwardBack += it }

        if (forward) {
            return applyOverrides(note, options, forwardFront, forwardBack, wordAsHeading = false)
        }
        // Meaning -> word: front shows the meaning, the answer reveals the word.
        val reverseFront = ArrayList<Block>()
        if (note.definition.isNotBlank()) reverseFront += Block.Section(RenderLabels.roleLabel(FieldRole.DEFINITION), AnkiHtml.parse(note.definition))
        if (note.translation.isNotBlank()) reverseFront += Block.Section(RenderLabels.roleLabel(FieldRole.TRANSLATION), AnkiHtml.parse(note.translation))
        val reverseBack = ArrayList<Block>()
        if (note.word.isNotBlank()) reverseBack += AnkiHtml.parse(note.word)
        reverseBack += supportingBlocks(note.pronunciation, meta = true)
        if (note.example.isNotBlank()) reverseBack += Block.Section(RenderLabels.roleLabel(FieldRole.EXAMPLE), AnkiHtml.parse(note.example))
        reverseBack += extraSections(note.extras)
        imageBlock(note.image)?.let { reverseBack += it }
        return applyOverrides(
            note, options,
            reverseFront.ifEmpty { forwardFront },
            reverseBack.ifEmpty { forwardBack },
            wordAsHeading = false,
        )
    }

    private fun fields(note: NoteContent, options: RenderOptions): CardRender {
        val forward = options.direction == CardDirection.TARGET_TO_MEANING
        if (note.word.isBlank() && note.extras.isNotEmpty()) {
            // Unnamed fields: the first extra acts as the question.
            val first = note.extras.first()
            val front = AnkiHtml.parse(first.value)
            val back = ArrayList<Block>()
            back += Block.Section(first.label, front)
            note.extras.drop(1).forEach { if (it.value.isNotBlank()) back += Block.Section(it.label, AnkiHtml.parse(it.value)) }
            imageBlock(note.image)?.let { back += it }
            return applyOverrides(note, options, front, back, wordAsHeading = false)
        }
        val forwardFront = if (note.word.isNotBlank()) AnkiHtml.parse(note.word) else emptyList()
        val forwardBack = ArrayList<Block>()
        if (note.word.isNotBlank()) forwardBack += Block.Section(RenderLabels.roleLabel(FieldRole.WORD), forwardFront)
        if (note.definition.isNotBlank()) forwardBack += Block.Section(RenderLabels.roleLabel(FieldRole.DEFINITION), AnkiHtml.parse(note.definition))
        if (note.translation.isNotBlank()) forwardBack += Block.Section(RenderLabels.roleLabel(FieldRole.TRANSLATION), AnkiHtml.parse(note.translation))
        if (note.example.isNotBlank()) forwardBack += Block.Section(RenderLabels.roleLabel(FieldRole.EXAMPLE), AnkiHtml.parse(note.example))
        forwardBack += supportingBlocks(note.pronunciation, meta = true)
        forwardBack += extraSections(note.extras)
        imageBlock(note.image)?.let { forwardBack += it }

        if (forward) {
            return applyOverrides(note, options, forwardFront, forwardBack, wordAsHeading = false)
        }
        val reverseFront = ArrayList<Block>()
        if (note.definition.isNotBlank()) reverseFront += Block.Section(RenderLabels.roleLabel(FieldRole.DEFINITION), AnkiHtml.parse(note.definition))
        if (note.translation.isNotBlank()) reverseFront += Block.Section(RenderLabels.roleLabel(FieldRole.TRANSLATION), AnkiHtml.parse(note.translation))
        val reverseBack = ArrayList<Block>()
        if (note.word.isNotBlank()) reverseBack += Block.Section(RenderLabels.roleLabel(FieldRole.WORD), forwardFront)
        reverseBack += supportingBlocks(note.pronunciation, meta = true)
        if (note.example.isNotBlank()) reverseBack += Block.Section(RenderLabels.roleLabel(FieldRole.EXAMPLE), AnkiHtml.parse(note.example))
        reverseBack += extraSections(note.extras)
        imageBlock(note.image)?.let { reverseBack += it }
        return applyOverrides(
            note, options,
            reverseFront.ifEmpty { forwardFront },
            reverseBack.ifEmpty { forwardBack },
            wordAsHeading = false,
        )
    }

    private fun cloze(note: NoteContent, clozeIndex: Int, options: RenderOptions): CardRender {
        // Usually the cloze text lives in the WORD field; if the mapping put it elsewhere, find it.
        val source: String
        val otherFields: List<ClozeOther>
        if ("{{c" in note.word) {
            source = note.word
            otherFields = clozeOthers(note, excludedExtraIndex = -1)
        } else {
            val fromExtraIndex = note.extras.indexOfFirst { "{{c" in it.value }
            if (fromExtraIndex >= 0) {
                source = note.extras[fromExtraIndex].value
                otherFields = clozeOthers(note, excludedExtraIndex = fromExtraIndex)
            } else {
                source = note.word
                otherFields = clozeOthers(note, excludedExtraIndex = -1)
            }
        }
        val front = AnkiHtml.parse(source, clozeIndex = clozeIndex, reveal = false)
        val back = ArrayList<Block>()
        back += AnkiHtml.parse(source, clozeIndex = clozeIndex, reveal = true)
        val allowed = options.backKeys
        val sections = otherFields
            .filter { it.value.isNotBlank() }
            .filter { allowed == null || it.key in allowed || (it.custom && ALL_CUSTOM in allowed) }
        sections.forEach { section -> back += Block.Section(section.label, AnkiHtml.parse(section.value)) }
        if (allowed == null || FieldRole.IMAGE.name in allowed) imageBlock(note.image)?.let { back += it }
        return CardRender(front, back)
    }

    // ------------------------------------------------------------------ custom fields

    /**
     * Applies custom [RenderOptions.frontKeys]/[RenderOptions.backKeys] on top of the layout's
     * default faces. Cloze cards never reach this path.
     */
    private fun applyOverrides(
        note: NoteContent,
        options: RenderOptions,
        defaultFront: List<Block>,
        defaultBack: List<Block>,
        wordAsHeading: Boolean,
    ): CardRender {
        if (!options.customized) return CardRender(defaultFront, defaultBack)
        val front = options.frontKeys?.let { keys ->
            pickParts(note, wordAsHeading, keys).ifEmpty { defaultFront }
        } ?: defaultFront
        val back = options.backKeys?.let { keys ->
            pickParts(note, wordAsHeading, keys).ifEmpty { defaultBack }
        } ?: defaultBack
        return CardRender(front, back)
    }

    // ------------------------------------------------------------------ role-tagged building blocks

    private data class Part(val key: String, val blocks: List<Block>, val custom: Boolean)

    private data class ClozeOther(val key: String, val label: String, val value: String, val custom: Boolean)

    /** Built-in display order; user-defined fields follow in mapping order, images stay last. */
    private val ROLE_ORDER = listOf(
        FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.PART_OF_SPEECH,
        FieldRole.DEFINITION, FieldRole.TRANSLATION, FieldRole.EXAMPLE,
        FieldRole.COLLOCATION, FieldRole.SYNONYM, FieldRole.ANTONYM, FieldRole.FORM,
        FieldRole.ETYMOLOGY, FieldRole.NOTE,
    )

    private fun keys(vararg roles: FieldRole): Set<String> = roles.mapTo(LinkedHashSet()) { it.name }

    private val FRONT_WORD_KEYS = keys(FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.PART_OF_SPEECH)
    private val MEANING_ONLY_KEYS = keys(FieldRole.DEFINITION, FieldRole.TRANSLATION)
    private val VOCAB_DETAIL_KEYS = keys(
        FieldRole.EXAMPLE, FieldRole.COLLOCATION, FieldRole.SYNONYM, FieldRole.ANTONYM,
        FieldRole.FORM, FieldRole.ETYMOLOGY, FieldRole.NOTE, FieldRole.IMAGE,
    ) + ALL_CUSTOM
    private val MEANING_AND_EXAMPLE_KEYS = keys(FieldRole.DEFINITION, FieldRole.TRANSLATION) + VOCAB_DETAIL_KEYS
    private val REVEAL_WORD_KEYS = keys(
        FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.PART_OF_SPEECH,
    ) + VOCAB_DETAIL_KEYS

    /** Builds every non-empty category block for [note] once, then selects [keys] in display order. */
    private fun pickParts(note: NoteContent, wordAsHeading: Boolean, keys: Set<String>): List<Block> {
        val out = ArrayList<Block>()
        for (part in parts(note, wordAsHeading)) {
            if (part.key in keys || (part.custom && ALL_CUSTOM in keys)) out += part.blocks
        }
        return out
    }

    private fun parts(note: NoteContent, wordAsHeading: Boolean): List<Part> {
        val builtIn = HashMap<FieldRole, MutableList<Block>>()
        fun add(role: FieldRole, blocks: List<Block>) {
            if (blocks.isNotEmpty()) builtIn.getOrPut(role) { ArrayList() }.addAll(blocks)
        }
        if (note.word.isNotBlank()) {
            add(
                FieldRole.WORD,
                if (wordAsHeading) listOf(Block.Heading(1, singleLine(note.word))) else AnkiHtml.parse(note.word),
            )
        }
        add(FieldRole.PRONUNCIATION, supportingBlocks(note.pronunciation, meta = true))
        if (note.definition.isNotBlank()) {
            add(FieldRole.DEFINITION, listOf(Block.Section(RenderLabels.roleLabel(FieldRole.DEFINITION), AnkiHtml.parse(note.definition))))
        }
        if (note.translation.isNotBlank()) {
            add(FieldRole.TRANSLATION, listOf(Block.Section(RenderLabels.roleLabel(FieldRole.TRANSLATION), AnkiHtml.parse(note.translation))))
        }
        if (note.example.isNotBlank()) {
            add(FieldRole.EXAMPLE, listOf(Block.Section(RenderLabels.roleLabel(FieldRole.EXAMPLE), AnkiHtml.parse(note.example))))
        }
        // Extras are tagged with their category key (built-in role name or custom field id), so
        // each category can be toggled on custom faces independently. Part of speech reads better
        // as a muted line; custom fields always render as their own labeled section.
        val customOrder = LinkedHashSet<String>()
        val customBlocks = HashMap<String, MutableList<Block>>()
        for (extra in note.extras) {
            if (extra.value.isBlank()) continue
            val role = extra.role
            if (role == null) {
                if (customOrder.add(extra.key)) customBlocks[extra.key] = ArrayList()
                customBlocks.getValue(extra.key) += Block.Section(extra.label, AnkiHtml.parse(extra.value))
            } else {
                val blocks = if (role == FieldRole.PART_OF_SPEECH) {
                    listOf(Block.Meta(singleLine(extra.value)))
                } else {
                    listOf(Block.Section(RenderLabels.roleLabel(role), AnkiHtml.parse(extra.value)))
                }
                add(role, blocks)
            }
        }
        imageBlock(note.image)?.let { add(FieldRole.IMAGE, listOf(it)) }

        val out = ArrayList<Part>()
        for (role in ROLE_ORDER) {
            builtIn[role]?.let { out += Part(role.name, it, custom = false) }
        }
        for (key in customOrder) {
            customBlocks[key]?.let { out += Part(key, it, custom = true) }
        }
        builtIn[FieldRole.IMAGE]?.let { out += Part(FieldRole.IMAGE.name, it, custom = false) }
        return out
    }

    private fun clozeOthers(note: NoteContent, excludedExtraIndex: Int): List<ClozeOther> = buildList {
        if (note.definition.isNotBlank()) add(ClozeOther(FieldRole.DEFINITION.name, RenderLabels.roleLabel(FieldRole.DEFINITION), note.definition, false))
        if (note.translation.isNotBlank()) add(ClozeOther(FieldRole.TRANSLATION.name, RenderLabels.roleLabel(FieldRole.TRANSLATION), note.translation, false))
        if (note.example.isNotBlank()) add(ClozeOther(FieldRole.EXAMPLE.name, RenderLabels.roleLabel(FieldRole.EXAMPLE), note.example, false))
        if (note.pronunciation.isNotBlank()) add(ClozeOther(FieldRole.PRONUNCIATION.name, RenderLabels.roleLabel(FieldRole.PRONUNCIATION), note.pronunciation, false))
        note.extras.forEachIndexed { index, extra ->
            if (index != excludedExtraIndex) {
                add(ClozeOther(extra.key, extra.role?.let { r -> RenderLabels.roleLabel(r) } ?: extra.label, extra.value, extra.isCustom))
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun fallbackFront(note: NoteContent): List<Block> =
        if (note.word.isNotBlank()) AnkiHtml.parse(note.word) else emptyList()

    private fun extraSections(extras: List<ExtraField>): List<Block> =
        extras.filter { it.value.isNotBlank() }.map { Block.Section(it.role?.let { r -> RenderLabels.roleLabel(r) } ?: it.label, AnkiHtml.parse(it.value)) }

    /** Pronunciation & co.: inline text as muted [Block.Meta], audio tags kept as [Block.Audio]. */
    private fun supportingBlocks(html: String, meta: Boolean): List<Block> {
        if (html.isBlank()) return emptyList()
        val parsed = AnkiHtml.parse(html)
        val out = ArrayList<Block>()
        for (block in parsed) {
            when (block) {
                is Block.Paragraph -> out += if (meta) Block.Meta(block.inlines) else block
                is Block.Audio -> out += block
                else -> out += block
            }
        }
        return out
    }

    private fun imageBlock(field: String): Block.Image? {
        val src = AnkiHtml.imageSource(field) ?: return null
        return Block.Image(src, null)
    }

    /** Flattens a field into one line of inlines (for headings). */
    private fun singleLine(html: String): List<Inline> {
        val blocks = AnkiHtml.parse(html)
        val out = ArrayList<Inline>()
        for ((i, block) in blocks.withIndex()) {
            val inlines = when (block) {
                is Block.Paragraph -> block.inlines
                is Block.Heading -> block.inlines
                is Block.Meta -> block.inlines
                else -> continue
            }
            if (out.isNotEmpty()) out += Inline.Break
            out += inlines
        }
        return if (out.isEmpty()) listOf(Inline.Text(AnkiHtml.plainText(html))) else out
    }
}
