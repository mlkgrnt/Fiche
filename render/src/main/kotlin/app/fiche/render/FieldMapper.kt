package app.fiche.render

/**
 * Semantic role of a note field in Fiche's structured card model.
 *
 * [FieldRole] entries are the built-in categories provided by the app. They are always available
 * (cannot be deleted) but a note type may disable any of them. The first six roles ([isFixed])
 * are stored in dedicated columns of [NoteContent]; every role after them is kept inside
 * [NoteContent.extras] tagged with that role. Users can additionally define any number of
 * [CustomField]s on a note type; raw fields mapped to a custom field are stored as extras with
 * that custom field's id as their category key.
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
    ),
    EXTRA(
        "附加",
        emptyList(),
        "未归入其他分类的字段：保留原字段名成段显示，也可拆成自定义字段",
    );

    /** True for roles that live in a fixed [NoteContent] column instead of [NoteContent.extras]. */
    val isFixed: Boolean get() = ordinal <= IMAGE.ordinal

    /** True for roles stored as tagged extras. */
    val isStoredAsExtra: Boolean get() = !isFixed
}

/** A user-defined field category on a note type (created in package settings). */
data class CustomField(
    val id: String,
    val label: String,
)

/** How a card face is laid out natively. */
enum class CardLayout(val label: String, val hint: String) {
    VOCABULARY("词汇卡", "大字词条 + 读音/词性，答案侧显示释义、翻译、例句、搭配、同义词、备注等"),
    BASIC("问答卡", "正面问题，背面答案"),
    CLOZE("填空卡", "挖空显示，答案高亮"),
    FIELDS("字段卡", "字段逐条列出，兜底版式"),
}

/**
 * Which category each note-type field maps to, plus the card layout and the note type's extra
 * field configuration.
 *
 * - [roles] is parallel to [fields] and holds the built-in role of each field. A field mapped to
 *   a custom field keeps [FieldRole.EXTRA] here as a placeholder and stores the custom field id
 *   in [customIds].
 * - [customFields] are the user-defined categories of this note type ("附加" split into several
 *   self-named fields). They can be renamed or deleted freely.
 * - [disabledRoles] / [disabledCustomIds] hide a category completely. Built-in roles cannot be
 *   deleted but can be disabled; disabled categories are skipped when building [NoteContent].
 * - Every fixed role ([FieldRole.isFixed]) should be used at most once, while any number of
 *   fields may map to extra-storage roles or custom fields.
 */
data class FieldMapping(
    val fields: List<String>,
    val roles: List<FieldRole>,
    val layout: CardLayout,
    val customFields: List<CustomField> = emptyList(),
    val customIds: List<String?> = emptyList(),
    val disabledRoles: Set<FieldRole> = emptySet(),
    val disabledCustomIds: Set<String> = emptySet(),
) {
    init {
        require(fields.size == roles.size) { "fields and roles must have the same size" }
    }

    fun fieldFor(role: FieldRole): String? {
        val index = fields.indices.firstOrNull { !isCustom(it) && roles[it] == role }
        return if (index != null) fields[index] else null
    }

    /** Built-in role of field [index]; placeholder [FieldRole.EXTRA] when the field is custom-mapped. */
    fun roleAt(index: Int): FieldRole = roles.getOrElse(index) { FieldRole.EXTRA }

    /** The custom field raw field [index] is mapped to, or null when it uses a built-in role. */
    fun customAt(index: Int): CustomField? {
        val id = customIds.getOrNull(index) ?: return null
        return customFields.firstOrNull { it.id == id }
    }

    fun isCustom(index: Int): Boolean = customAt(index) != null

    /** Category key of field [index]: [FieldRole.name] for built-ins, custom field id otherwise. */
    fun categoryKeyAt(index: Int): String = customAt(index)?.id ?: roleAt(index).name

    /** Display label for field [index]: custom field name, role label, or the original field name. */
    fun displayLabel(index: Int): String {
        customAt(index)?.let { return it.label.trim().ifEmpty { "自定义字段" } }
        val role = roleAt(index)
        return if (role == FieldRole.EXTRA) {
            fields.getOrElse(index) { "" }.ifBlank { "字段 ${index + 1}" }
        } else {
            role.label
        }
    }

    /** Label used when role [role] is shown, honouring disabled state only at render time. */
    fun isEnabledAt(index: Int): Boolean {
        val custom = customAt(index)
        return if (custom != null) custom.id !in disabledCustomIds else roleAt(index) !in disabledRoles
    }

    /** Assigns built-in [role] to field [index]; if another field already had a fixed role, the two swap. */
    fun withRole(index: Int, role: FieldRole): FieldMapping {
        if (index !in fields.indices) return this
        if (!isCustom(index) && roles[index] == role) return this
        val next = roles.toMutableList()
        val previous = roleAt(index)
        if (!role.isStoredAsExtra) {
            val existing = fields.indices.firstOrNull { it != index && !isCustom(it) && roles[it] == role }
            if (existing != null) next[existing] = previous
        }
        next[index] = role
        return copy(roles = next, customIds = clearedCustomId(index))
    }

    /** Maps field [index] to custom field [customId]; no effect when that custom field does not exist. */
    fun withCustom(index: Int, customId: String): FieldMapping {
        if (index !in fields.indices) return this
        if (customFields.none { it.id == customId }) return this
        val nextRoles = roles.toMutableList().also { it[index] = FieldRole.EXTRA }
        val nextCustom = normalizedCustomIds().toMutableList().also { it[index] = customId }
        return copy(roles = nextRoles, customIds = nextCustom)
    }

    /** Adds a new custom field (with a fresh id unless given) and returns the updated mapping. */
    fun withAddedCustomField(label: String, id: String = newCustomFieldId()): FieldMapping {
        if (customFields.any { it.id == id }) return this
        return copy(customFields = customFields + CustomField(id, label.trim()))
    }

    /** Renames custom field [id]; the new name may be blank while the user is still typing. */
    fun withCustomFieldLabel(id: String, label: String): FieldMapping =
        copy(customFields = customFields.map { if (it.id == id) it.copy(label = label.trim()) else it })

    /** Deletes custom field [id]; fields mapped to it fall back to the generic EXTRA category. */
    fun withoutCustomField(id: String): FieldMapping = copy(
        customFields = customFields.filterNot { it.id == id },
        customIds = normalizedCustomIds().map { if (it == id) null else it },
        disabledCustomIds = disabledCustomIds - id,
    )

    /** Disables or re-enables a built-in role for this note type. */
    fun withRoleDisabled(role: FieldRole, disabled: Boolean): FieldMapping =
        copy(disabledRoles = if (disabled) disabledRoles + role else disabledRoles - role)

    /** Disables or re-enables a custom field for this note type. */
    fun withCustomDisabled(id: String, disabled: Boolean): FieldMapping =
        copy(disabledCustomIds = if (disabled) disabledCustomIds + id else disabledCustomIds - id)

    fun withLayout(newLayout: CardLayout): FieldMapping = copy(layout = newLayout)

    /** First unused custom field id (`cf1`, `cf2`, …). Never collides with built-in role names. */
    fun newCustomFieldId(): String =
        generateSequence(1) { it + 1 }.map { "cf$it" }.first { id -> customFields.none { it.id == id } }

    /** Converts this mapping into the renderer's structured content for one note's fields. */
    fun toContent(fieldValues: List<String>): NoteContent {
        fun value(role: FieldRole): String {
            if (role in disabledRoles) return ""
            val i = fields.indices.firstOrNull { !isCustom(it) && roleAt(it) == role } ?: return ""
            return fieldValues.getOrElse(i) { "" }
        }
        val extras = ArrayList<ExtraField>()
        for (i in fields.indices) {
            val custom = customAt(i)
            if (custom == null && !roleAt(i).isStoredAsExtra) continue
            if (!isEnabledAt(i)) continue
            val value = fieldValues.getOrElse(i) { "" }
            if (value.isBlank()) continue
            extras += if (custom != null) {
                ExtraField(displayLabel(i), value, FieldRole.EXTRA, custom.id)
            } else {
                ExtraField(displayLabel(i), value, roleAt(i))
            }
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
        )
    }

    private fun normalizedCustomIds(): List<String?> =
        List(fields.size) { i -> customIds.getOrNull(i) }

    private fun clearedCustomId(index: Int): List<String?> =
        if (customIds.isEmpty()) customIds else normalizedCustomIds().toMutableList().also { it[index] = null }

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

        /**
         * Guesses roles and a layout from a note type's name and field names. Aliases cover the
         * common English and Chinese field naming conventions; unmatched fields stay in the
         * generic [FieldRole.EXTRA] category (named after the raw field) and users can adjust the
         * result in the import wizard or per package later.
         */
        fun guess(noteTypeName: String, isCloze: Boolean, fields: List<String>): FieldMapping {
            val roles = MutableList(fields.size) { FieldRole.EXTRA }
            val used = BooleanArray(fields.size)

            for (role in FieldRole.entries) {
                if (role == FieldRole.EXTRA) continue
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
                    roles[bestIndex] = role
                    used[bestIndex] = true
                }
            }

            if (fields.isNotEmpty() && FieldRole.WORD !in roles) {
                // A note type with no recognizable names still needs a front side.
                val i = roles.indexOf(FieldRole.EXTRA).coerceAtLeast(0)
                roles[i] = FieldRole.WORD
            }

            val layout = when {
                isCloze -> CardLayout.CLOZE
                roles.any { it in VOCAB_HINTS } -> CardLayout.VOCABULARY
                roles.count { !it.isStoredAsExtra } >= 2 -> CardLayout.BASIC
                else -> CardLayout.FIELDS
            }
            return FieldMapping(fields, roles, layout)
        }
    }
}
