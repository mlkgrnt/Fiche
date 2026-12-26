package app.fiche.render

/**
 * Semantic role of a note field in Fiche's structured card model.
 *
 * [FieldRole] entries are the built-in categories provided by the app. They cannot be deleted,
 * but a note type maps each of them to at most one raw field (a one-to-one mapping with the raw
 * fields). The first six roles ([isFixed]) are stored in dedicated columns of [NoteContent];
 * every role after them is kept inside [NoteContent.extras] tagged with that role. Raw fields
 * that do not match a built-in role become [CustomField]s of their own.
 */
enum class FieldRole(val label: String, val aliases: List<String>, val hint: String = "") {
    WORD(
        "词条",
        listOf("word", "term", "vocab", "vocabulary", "front", "question", "expression", "单词", "词语", "词条", "正面", "问题"),
        "正面显示的目标词",
    ),
    DEFINITION(
        "释义",
        listOf("definition", "meaning", "def", "back", "answer", "释义", "解释", "定义", "答案", "背面", "意思"),
        "用目标语言解释这个词",
    ),
    TRANSLATION(
        "翻译",
        listOf("translation", "translate", "译文", "翻译"),
        "母语翻译",
    ),
    EXAMPLE(
        "例句",
        listOf("example", "examples", "sentence", "usage", "例句", "例子", "示例"),
        "例句 / 用法",
    ),
    PRONUNCIATION(
        "读音",
        listOf("pronunciation", "phonetic", "ipa", "reading", "音标", "读音", "发音"),
        "音标或读音",
    ),
    IMAGE(
        "图片",
        listOf("image", "img", "picture", "photo", "pic", "图片", "图像"),
        "图片字段（文件名 / URL / <img>）",
    ),
    PART_OF_SPEECH(
        "词性",
        listOf("part of speech", "pos", "词性"),
        "n. / v. / adj. 等",
    ),
    SYNONYM(
        "同义词",
        listOf("synonym", "synonyms", "同义词", "近义词"),
        "同义词 / 近义词",
    ),
    ANTONYM(
        "反义词",
        listOf("antonym", "antonyms", "反义词", "反义"),
        "反义词",
    ),
    COLLOCATION(
        "搭配",
        listOf("collocation", "collocations", "phrase", "phrases", "搭配", "短语", "词组"),
        "搭配 / 短语 / 词组",
    ),
    FORM(
        "词形",
        listOf(
            "inflection", "inflections", "word forms", "forms", "plural", "conjugation", "conjugations",
            "verb forms", "inflected forms", "变形", "词形", "复数", "变位", "变位形式",
        ),
        "变形 / 变位 / 复数 / 时态",
    ),
    ETYMOLOGY(
        "词源",
        listOf("etymology", "origin", "root", "roots", "词源", "词根", "词根词缀"),
        "词根词缀 / 词源",
    ),
    NOTE(
        "备注",
        listOf("note", "notes", "memo", "remark", "remarks", "备注", "笔记", "说明"),
        "备注 / 记忆技巧 / 笔记",
    );

    /** True for roles that live in a fixed [NoteContent] column instead of [NoteContent.extras]. */
    val isFixed: Boolean get() = ordinal <= IMAGE.ordinal

    /** True for roles stored as tagged extras. */
    val isStoredAsExtra: Boolean get() = !isFixed
}

/** A user-named field category on a note type; one custom field corresponds to one raw field. */
data class CustomField(
    val id: String,
    val label: String,
)

/** What one raw field of a note type is mapped to. Every raw field has exactly one target. */
sealed interface FieldTarget {
    /** A built-in category ([FieldRole]); each role is used by at most one raw field. */
    data class BuiltIn(val role: FieldRole) : FieldTarget

    /** A custom field category, identified by [CustomField.id]. */
    data class Custom(val id: String) : FieldTarget

    /** Deleted / ignored raw field: its value is not shown anywhere. */
    data object Unused : FieldTarget
}

/** How a card face is laid out natively. */
enum class CardLayout(val label: String, val hint: String) {
    VOCABULARY("词汇卡", "大字词条 + 读音/词性，答案侧显示释义、翻译、例句、搭配、同义词、备注等"),
    BASIC("问答卡", "正面问题，背面答案"),
    CLOZE("填空卡", "挖空显示，答案高亮"),
    CHOICE("选择题", "选项直接作答，支持单选 / 多选、星标或答案字段"),
    FIELDS("字段卡", "字段逐条列出，兜底版式"),
}

/**
 * One-to-one mapping between a note type's raw fields and Fiche's categories.
 *
 * - [fields] are the original Anki field names, in order.
 * - [targets] is parallel to [fields]: every raw field maps to a built-in role, a custom field,
 *   or is [FieldTarget.Unused]. Built-in roles and custom fields are never shared between two
 *   raw fields.
 * - [customFields] holds the user-defined categories referenced by [targets]; unmatched raw
 *   fields become custom fields named after the raw field at import time.
 */
data class FieldMapping(
    val fields: List<String>,
    val targets: List<FieldTarget>,
    val layout: CardLayout,
    val customFields: List<CustomField> = emptyList(),
    /** Extra structure used when [layout] is [CardLayout.CHOICE]. */
    val choiceSpec: ChoiceSpec? = null,
) {
    init {
        require(fields.size == targets.size) { "fields and targets must have the same size" }
    }

    fun targetAt(index: Int): FieldTarget = targets.getOrElse(index) { FieldTarget.Unused }

    /** Built-in role mapped to raw field [index], or null when it is custom / unused. */
    fun roleAt(index: Int): FieldRole? = (targetAt(index) as? FieldTarget.BuiltIn)?.role

    /** The custom field raw field [index] is mapped to, or null when it is not a custom field. */
    fun customAt(index: Int): CustomField? {
        val id = (targetAt(index) as? FieldTarget.Custom)?.id ?: return null
        return customFields.firstOrNull { it.id == id }
    }

    fun isCustom(index: Int): Boolean = targetAt(index) is FieldTarget.Custom

    /** Category key of raw field [index]: [FieldRole.name] or custom field id; null when unused. */
    fun categoryKeyAt(index: Int): String? = when (val target = targetAt(index)) {
        is FieldTarget.BuiltIn -> target.role.name
        is FieldTarget.Custom -> target.id
        FieldTarget.Unused -> null
    }

    /** Raw field name for display, with a fallback for blank Anki field names. */
    fun rawName(index: Int): String = fields.getOrElse(index) { "" }.trim().ifBlank { "字段 ${index + 1}" }

    /** Display label of raw field [index]: custom field name, role label, or the raw field name. */
    fun displayLabel(index: Int): String {
        customAt(index)?.let { return it.label.trim().ifBlank { rawName(index) } }
        roleAt(index)?.let { return it.label }
        return rawName(index)
    }

    /** Index of the raw field mapped to built-in [role], or null when the role is unused. */
    fun indexOfRole(role: FieldRole): Int? = targets.indexOf(FieldTarget.BuiltIn(role)).takeIf { it >= 0 }

    /** Raw field name mapped to built-in [role], if any. */
    fun fieldFor(role: FieldRole): String? = indexOfRole(role)?.let { fields.getOrNull(it) }

    /** Index of the raw field mapped to custom field [id], or null. */
    fun indexOfCustom(id: String): Int? = targets.indexOf(FieldTarget.Custom(id)).takeIf { it >= 0 }

    /**
     * Maps raw field [index] to built-in [role]. If another field already holds that role the two
     * fields swap when the current target is also a built-in role; otherwise the displaced field
     * becomes unused. Custom fields left without a raw field are dropped.
     */
    fun withBuiltIn(index: Int, role: FieldRole): FieldMapping {
        if (index !in fields.indices) return this
        val current = targetAt(index)
        val target = FieldTarget.BuiltIn(role)
        if (current == target) return this
        val next = targets.toMutableList()
        val existing = next.indexOf(target)
        if (existing >= 0 && existing != index) {
            next[existing] = if (current is FieldTarget.BuiltIn) current else FieldTarget.Unused
        }
        next[index] = target
        return copy(targets = next).sanitized()
    }

    /**
     * Maps raw field [index] to a custom field named [label]. An existing custom field on this
     * raw field is renamed in place; a built-in mapped field is converted (freeing its role).
     */
    fun withCustom(index: Int, label: String): FieldMapping {
        if (index !in fields.indices) return this
        val name = label.trim().ifBlank { rawName(index) }
        val current = customAt(index)
        if (current != null) {
            return copy(customFields = customFields.map { if (it.id == current.id) it.copy(label = name) else it })
        }
        val id = freshCustomId(rawName(index), customFields)
        val next = targets.toMutableList().also { it[index] = FieldTarget.Custom(id) }
        return copy(targets = next, customFields = customFields + CustomField(id, name)).sanitized()
    }

    /** Removes the mapping of raw field [index]; its custom field (if any) is deleted too. */
    fun withoutTarget(index: Int): FieldMapping {
        if (index !in fields.indices) return this
        val next = targets.toMutableList().also { it[index] = FieldTarget.Unused }
        return copy(targets = next).sanitized()
    }

    fun withLayout(newLayout: CardLayout): FieldMapping = copy(layout = newLayout)

    /** Drops custom fields that are not attached to any raw field and repairs dangling targets. */
    fun sanitized(): FieldMapping {
        val known = customFields.mapTo(HashSet()) { it.id }
        val next = targets.map { target ->
            if (target is FieldTarget.Custom && target.id !in known) FieldTarget.Unused else target
        }
        val used = next.mapNotNullTo(HashSet()) { (it as? FieldTarget.Custom)?.id }
        return copy(targets = next, customFields = customFields.filter { it.id in used })
    }

    /** Converts this mapping into the renderer's structured content for one note's fields. */
    fun toContent(fieldValues: List<String>): NoteContent {
        val choiceFields = if (layout == CardLayout.CHOICE) choiceSpec?.dataFields.orEmpty() else emptySet()
        fun value(role: FieldRole): String {
            val i = indexOfRole(role) ?: return ""
            if (i in choiceFields) return ""
            return fieldValues.getOrElse(i) { "" }
        }
        val extras = ArrayList<ExtraField>()
        for (i in fields.indices) {
            if (i in choiceFields) continue
            val value = fieldValues.getOrElse(i) { "" }
            if (value.isBlank()) continue
            when (val target = targetAt(i)) {
                is FieldTarget.BuiltIn -> if (target.role.isStoredAsExtra) {
                    extras += ExtraField(target.role.label, value, target.role)
                }
                is FieldTarget.Custom -> {
                    val custom = customAt(i) ?: continue
                    extras += ExtraField(displayLabel(i), value, null, custom.id)
                }
                FieldTarget.Unused -> Unit
            }
        }
        val choice = if (layout == CardLayout.CHOICE) {
            choiceSpec?.let { ChoiceParser.buildContent(fieldValues, it) }
        } else {
            null
        }
        return NoteContent(
            layout = layout,
            word = value(FieldRole.WORD),
            definition = value(FieldRole.DEFINITION),
            translation = value(FieldRole.TRANSLATION),
            example = value(FieldRole.EXAMPLE),
            pronunciation = value(FieldRole.PRONUNCIATION),
            image = value(FieldRole.IMAGE),
            extras = extras,
            choice = choice,
        )
    }

    companion object {
        private val VOCAB_HINTS = setOf(
            FieldRole.TRANSLATION, FieldRole.EXAMPLE, FieldRole.PRONUNCIATION, FieldRole.IMAGE,
            FieldRole.PART_OF_SPEECH, FieldRole.SYNONYM, FieldRole.ANTONYM, FieldRole.COLLOCATION,
            FieldRole.FORM, FieldRole.ETYMOLOGY, FieldRole.NOTE,
        )

        private fun normalize(name: String): String =
            name.lowercase().filter { it.isLetterOrDigit() }

        /** CJK aliases are compact (词根词缀, 变位形式); allow substring matches from length 3. */
        private fun isCjk(text: String): Boolean = text.any { it.code > 0x2E80 }

        private fun score(role: FieldRole, fieldName: String): Int {
            val norm = normalize(fieldName)
            if (norm.isEmpty()) return 0
            var best = 0
            for (alias in role.aliases) {
                val a = normalize(alias)
                if (a.isEmpty()) continue
                val contains = norm.contains(a) &&
                    (a.length >= 4 || (a.length >= 3 && isCjk(a))) &&
                    !(a == "back" && norm.contains("extra"))
                when {
                    norm == a -> best = maxOf(best, 100 + a.length)
                    contains -> best = maxOf(best, 10 + a.length)
                }
            }
            return best
        }

        /** Builds a stable, readable custom field id from a raw field name, avoiding [existing]. */
        fun freshCustomId(rawName: String, existing: Collection<CustomField>): String {
            val cleaned = rawName.trim().ifEmpty { "字段" }
                .map { ch -> if (ch.isLetterOrDigit() || ch == '_') ch else '_' }
                .joinToString("")
                .trim('_')
                .ifEmpty { "field" }
                .take(40)
            val base = "cf_$cleaned"
            val taken = existing.mapTo(HashSet()) { it.id }
            if (base !in taken) return base
            return generateSequence(2) { it + 1 }.map { "${base}_$it" }.first { it !in taken }
        }

        /**
         * Guesses roles and a layout from a note type's names. Built-in aliases cover the common
         * English and Chinese field naming conventions. Raw fields that match no built-in role
         * each become their own [CustomField], named after the raw field.
         */
        fun guess(
            noteTypeName: String,
            isCloze: Boolean,
            fields: List<String>,
            sampleFields: List<String> = emptyList(),
        ): FieldMapping {
            val targets = MutableList<FieldTarget>(fields.size) { FieldTarget.Unused }
            val used = BooleanArray(fields.size)

            for (role in FieldRole.entries) {
                var bestIndex = -1
                var bestScore = 0
                fields.forEachIndexed { i, name ->
                    if (!used[i]) {
                        val s = score(role, name)
                        if (s > bestScore) {
                            bestScore = s
                            bestIndex = i
                        }
                    }
                }
                if (bestIndex >= 0) {
                    targets[bestIndex] = FieldTarget.BuiltIn(role)
                    used[bestIndex] = true
                }
            }

            if (fields.isNotEmpty() && FieldTarget.BuiltIn(FieldRole.WORD) !in targets) {
                // A note type with no recognizable names still needs a front side.
                val i = targets.indexOfFirst { it == FieldTarget.Unused }.let { if (it >= 0) it else 0 }
                targets[i] = FieldTarget.BuiltIn(FieldRole.WORD)
            }

            val customFields = ArrayList<CustomField>()
            val resolved = fields.indices.map { i ->
                val target = targets[i]
                if (target is FieldTarget.Unused) {
                    val rawName = fields.getOrElse(i) { "" }.trim().ifBlank { "字段 ${i + 1}" }
                    val id = freshCustomId(rawName, customFields)
                    customFields += CustomField(id, rawName)
                    FieldTarget.Custom(id)
                } else {
                    target
                }
            }

            val roles = resolved.mapNotNull { (it as? FieldTarget.BuiltIn)?.role }
            if (!isCloze) {
                val choiceSpec = ChoiceParser.detectSpec(noteTypeName, fields, sampleFields)
                if (choiceSpec != null) {
                    val wordIndex = resolved.indexOfFirst { it == FieldTarget.BuiltIn(FieldRole.WORD) }.takeIf { it >= 0 }
                    val questionIndex = ChoiceParser.questionIndex(noteTypeName, fields, choiceSpec, wordIndex)
                    val choiceTargets = ArrayList<FieldTarget>(fields.size)
                    val choiceCustoms = ArrayList<CustomField>()
                    for (i in fields.indices) {
                        val rawName = fields.getOrElse(i) { "" }.trim().ifBlank { "字段 " + (i + 1) }
                        val target = resolved[i]
                        when {
                            i == questionIndex -> choiceTargets += FieldTarget.BuiltIn(FieldRole.WORD)
                            i in choiceSpec.dataFields || target == FieldTarget.BuiltIn(FieldRole.WORD) -> {
                                val id = freshCustomId(rawName, choiceCustoms)
                                choiceCustoms += CustomField(id, rawName)
                                choiceTargets += FieldTarget.Custom(id)
                            }
                            target is FieldTarget.BuiltIn -> choiceTargets += target
                            target is FieldTarget.Custom -> choiceTargets += target
                            else -> {
                                val id = freshCustomId(rawName, choiceCustoms)
                                choiceCustoms += CustomField(id, rawName)
                                choiceTargets += FieldTarget.Custom(id)
                            }
                        }
                    }
                    return FieldMapping(fields, choiceTargets, CardLayout.CHOICE, choiceCustoms, choiceSpec)
                }
            }
            val layout = when {
                isCloze -> CardLayout.CLOZE
                roles.any { it in VOCAB_HINTS } -> CardLayout.VOCABULARY
                roles.count { it.isFixed } >= 2 -> CardLayout.BASIC
                else -> CardLayout.FIELDS
            }
            return FieldMapping(fields, resolved, layout, customFields)
        }
    }
}
