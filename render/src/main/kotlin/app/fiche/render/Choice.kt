package app.fiche.render

import org.jsoup.Jsoup

/** One answer choice after parsing: [text] is plain text, [label] is what the UI shows (A/B/C or a source label). */
data class ChoiceOption(val label: String, val text: String)

/** Structured multiple-choice content stored on a note and used by the study screen. */
data class ChoiceContent(
    val options: List<ChoiceOption>,
    val correctIndices: Set<Int>,
) {
    val multiple: Boolean get() = correctIndices.size > 1

    fun isCorrect(selected: Set<Int>): Boolean = selected == correctIndices
}

/**
 * Where a multiple-choice note keeps its option and answer data. Indexes refer to the raw Anki
 * fields of the note type:
 * - [optionFields]: separate fields each holding one option (e.g. A, B, C, D or Option 1..4);
 * - [optionsTextFields]: a single field whose lines / br-separated segments are the options
 *   (the common "Options" convention, with a leading * marking the correct one);
 * - [answerFields]: fields holding correct letters, exact option texts or a 0/1 mask.
 */
data class ChoiceSpec(
    val optionFields: List<Int> = emptyList(),
    val optionsTextFields: List<Int> = emptyList(),
    val answerFields: List<Int> = emptyList(),
    val optionLabels: List<String> = emptyList(),
) {
    val dataFields: Set<Int> get() = (optionFields + optionsTextFields + answerFields).toSet()
    val valid: Boolean get() = (optionFields.size >= 2 || optionsTextFields.isNotEmpty()) && dataFields.isNotEmpty()
}

/**
 * Generic parser for the multiple-choice conventions found in real Anki decks:
 *
 * 1. One Options field, one option per line or <br>-separated, correct option prefixed with * / ✓
 *    (e.g. CC-BY-4.0 sample "互动 · 选择题": Front, Options, Back, Dict).
 * 2. One Options / Choices / "Multiple Choice" field plus a Correct Answer / Answers field holding
 *    letters ("A,C"), exact option texts, or a 0/1 mask.
 * 3. Separate option fields A..J (or Option 1..N) plus an Answers field (letters, text or mask).
 *
 * The parser is intentionally conservative: if fewer than two options or no correct answer can be
 * determined, the card falls back to normal rendering instead of showing a broken quiz.
 */
object ChoiceParser {
    private val LABELS = ('A'..'Z').map { it.toString() }
    private val STAR = Regex("^\\s*(?:\\*+|✓|✔|√|\\[x\\]|\\[X\\]|\\(correct\\)|（正确）)\\s*")
    private val PREFIX = Regex("^\\s*(?:\\(([A-Za-z])\\)|（([A-Za-z])）|([A-Za-z])\\s*[.)、:：\\-]|([1-9]|1[0-2])\\s*[.)、:：\\-])\\s*(.+)$")
    private val ANSWER_PREFIX = Regex("^\\s*(?:(?:correct\\s+answer|answer|答案|正确答案|参考答案|标准答案)\\s*[:：-]\\s*)", RegexOption.IGNORE_CASE)
    private val LETTERS_ONLY = Regex("^[A-Za-z](?:[\\s,;，、|]*[A-Za-z])*$")
    private val SEPARATORS = Regex("[,;，、|]+")

    private val ANSWER_NAMES = setOf(
        "answer", "answers", "correct", "correctanswer", "correctanswers", "correctchoice",
        "correctchoices", "correctoption", "correctoptions", "key", "answerkey", "correctkey",
        "rightanswer", "rightchoice", "答案", "正确答案", "参考答案", "标准答案", "正确选项",
    )
    private val OPTION_LIST_NAMES = setOf(
        "options", "choices", "optionlist", "choicelist", "choicefield", "multiplechoice",
        "multiplechoices", "optionslist", "选项", "候选项", "备选项", "选择项", "答案选项",
    )
    private val QUESTION_NAMES = setOf(
        "question", "front", "prompt", "stem", "questiontext", "questionstem", "题干", "问题", "题目", "问题描述",
    )
    private val HINT_WORDS = listOf("choice", "mcq", "multiplechoice", "quiz", "选择题", "单项选择", "多项选择", "选择")

    private fun normalizeName(name: String): String =
        name.lowercase().filter { it.isLetterOrDigit() }

    private fun normText(text: String): String =
        text.lowercase().replace(Regex("\\s+"), " ").trim().trim('。', '.', ' ')

    private fun labelForIndex(index: Int, provided: List<String>): String =
        provided.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (index < LABELS.size) LABELS[index] else (index + 1).toString()

    /** Splits Anki HTML into lines: br tags and closing block tags become line breaks. */
    fun htmlLines(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val marked = raw
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(?:p|div|li|tr|h[1-6]|blockquote|dt|dd)>"), "\n")
        val text = Jsoup.parseBodyFragment(marked).body().wholeText()
        return text.split('\n')
            .map { it.replace('\u00a0', ' ').replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
    }

    fun plainText(raw: String): String = htmlLines(raw).joinToString(" ")

    data class ParsedOption(val label: String, val text: String, val starred: Boolean)

    private fun parseOptionLine(rawLine: String, defaultLabel: String): ParsedOption? {
        var line = rawLine.trim()
        if (line.isEmpty()) return null
        var starred = false
        STAR.find(line)?.let { m ->
            starred = true
            line = line.substring(m.range.last + 1).trim()
        }
        var label = defaultLabel
        PREFIX.matchEntire(line)?.let { m ->
            val provided = listOf(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
                .firstOrNull { it.isNotEmpty() }
            val text = m.groupValues[5].trim()
            if (text.isNotEmpty()) {
                if (provided != null) label = provided.uppercase()
                line = text
            }
        }
        STAR.find(line)?.let { m ->
            starred = true
            line = line.substring(m.range.last + 1).trim()
        }
        if (line.isEmpty()) return null
        return ParsedOption(label, line, starred)
    }

    fun parseOptionsText(raw: String): List<ParsedOption> {
        val lines = htmlLines(raw)
        return lines.mapIndexedNotNull { index, line ->
            parseOptionLine(line, labelForIndex(index, emptyList()))
        }
    }

    private fun cleanAnswerToken(token: String): String =
        token.trim().trim('(', ')', '[', ']', '（', '）', '.', '。', ' ', '\t')

    private fun indexOfLabel(token: String, options: List<ChoiceOption>): Int? {
        val clean = cleanAnswerToken(token).lowercase()
        if (clean.isEmpty()) return null
        val direct = options.indexOfFirst { it.label.trim().lowercase() == clean }
        if (direct >= 0) return direct
        // Numeric answers may refer to option positions (1-based) when labels are letters.
        if (clean.all { it.isDigit() }) {
            val n = clean.toIntOrNull() ?: return null
            if (n in 1..options.size && options.none { it.label.trim() == n.toString() }) return n - 1
        }
        return null
    }

    private fun indexOfOptionText(token: String, options: List<ChoiceOption>): Int? {
        val clean = normText(cleanAnswerToken(token))
        if (clean.isEmpty()) return null
        return options.indexOfFirst { normText(it.text) == clean }.takeIf { it >= 0 }
    }

    private fun matchToken(token: String, options: List<ChoiceOption>): Set<Int> {
        val out = LinkedHashSet<Int>()
        indexOfLabel(token, options)?.let { out.add(it) }
        if (out.isEmpty()) indexOfOptionText(token, options)?.let { out.add(it) }
        if (out.isEmpty()) {
            // "A. option text" style answer — trust the leading label when it exists.
            PREFIX.matchEntire(token.trim())?.let { m ->
                val provided = listOf(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
                    .firstOrNull { it.isNotEmpty() }
                if (provided != null) indexOfLabel(provided, options)?.let { out.add(it) }
            }
        }
        return out
    }

    /** Parses the answer field against [options]; returns indices into [options], empty if unknown. */
    fun parseAnswerIndices(answerRaw: String, options: List<ChoiceOption>): Set<Int> {
        if (answerRaw.isBlank() || options.isEmpty()) return emptySet()
        val cleanedRaw = ANSWER_PREFIX.replace(htmlLines(answerRaw).joinToString("\n"), "")
        val answer = cleanedRaw.trim()
        if (answer.isEmpty()) return emptySet()

        // 0/1 mask, one flag per option (commas/spaces ignored): e.g. "1 0 1 0" or "1010".
        val compactMask = answer.replace(Regex("[\\s,;，、|]+"), "")
        if (compactMask.length == options.size && compactMask.all { it == '0' || it == '1' }) {
            return options.indices.filter { compactMask[it] == '1' }.toSet()
        }

        val lines = answer.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val out = LinkedHashSet<Int>()
        for (line in lines) {
            // Exact label or full option text first (option texts may itself contain commas).
            indexOfLabel(line, options)?.let { out.add(it); continue }
            indexOfOptionText(line, options)?.let { out.add(it); continue }

            // "A, C", "A C", "AC": letter-only answers.
            if (LETTERS_ONLY.matches(line)) {
                val letters = line.filter { it.isLetter() }.map { it.uppercaseChar().toString() }
                val indices = letters.mapNotNull { label -> options.indexOfFirst { it.label.trim().equals(label, true) }.takeIf { it >= 0 } }
                if (letters.isNotEmpty() && indices.size == letters.size) {
                    out.addAll(indices)
                    continue
                }
            }

            // Several tokens separated by commas/semicolons/pipes.
            val chunks = if (SEPARATORS.containsMatchIn(line)) {
                line.split(SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }
            } else {
                listOf(line)
            }
            var matchedChunk = false
            for (chunk in chunks) {
                val hits = matchToken(chunk, options)
                if (hits.isNotEmpty()) {
                    out.addAll(hits)
                    matchedChunk = true
                } else if (chunk.contains(' ')) {
                    val parts = chunk.split(Regex("\\s+")).filter { it.isNotEmpty() }
                    val partHits = parts.map { matchToken(it, options) }
                    if (parts.isNotEmpty() && partHits.all { it.isNotEmpty() }) {
                        partHits.forEach { out.addAll(it) }
                        matchedChunk = true
                    }
                }
            }
            if (!matchedChunk && chunks.size == 1) {
                PREFIX.matchEntire(line)?.let { m ->
                    val provided = listOf(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
                        .firstOrNull { it.isNotEmpty() }
                    if (provided != null) indexOfLabel(provided, options)?.let { out.add(it) }
                }
            }
        }
        return out
    }

    /** Builds structured choice content for [fieldValues] according to [spec]; null if malformed. */
    fun buildContent(fieldValues: List<String>, spec: ChoiceSpec): ChoiceContent? {
        if (!spec.valid) return null
        val parsed: List<ParsedOption> = if (spec.optionFields.isNotEmpty()) {
            spec.optionFields.mapIndexedNotNull { i, fieldIndex ->
                val raw = fieldValues.getOrElse(fieldIndex) { "" }
                val text = plainText(raw)
                if (text.isBlank()) null
                else ParsedOption(labelForIndex(i, spec.optionLabels), text, starred = false)
            }
        } else {
            val fieldIndex = spec.optionsTextFields.firstOrNull() ?: return null
            parseOptionsText(fieldValues.getOrElse(fieldIndex) { "" })
        }
        if (parsed.size < 2) return null
        val options = parsed.map { ChoiceOption(it.label, it.text) }
        val correct = when {
            parsed.any { it.starred } -> parsed.indices.filter { parsed[it].starred }.toSet()
            spec.answerFields.isNotEmpty() -> {
                val answerRaw = spec.answerFields.joinToString("<br>") { fieldValues.getOrElse(it) { "" } }
                parseAnswerIndices(answerRaw, options)
            }
            else -> emptySet()
        }
        if (correct.isEmpty() || correct.any { it !in options.indices }) return null
        return ChoiceContent(options, correct)
    }

    /**
     * Detects a multiple-choice note layout from field names and, when available, one sample row.
     * A sample is used to reject false positives (two options and a derivable correct answer required).
     */
    fun detectSpec(
        noteTypeName: String,
        fields: List<String>,
        sampleFields: List<String> = emptyList(),
    ): ChoiceSpec? {
        if (fields.size < 2) return null
        val norms = fields.map { normalizeName(it) }
        val hint = HINT_WORDS.any { normalizeName(noteTypeName).contains(normalizeName(it)) }

        val answerFields = norms.indices.filter { norms[it] in ANSWER_NAMES }
        val separateCandidates = ArrayList<Pair<Int, String>>()
        for (i in norms.indices) {
            val norm = norms[i]
            if (norm in ANSWER_NAMES || norm in OPTION_LIST_NAMES) continue
            if (norm.length == 1 && norm[0] in 'a'..'j') {
                separateCandidates += i to norm.uppercase()
                continue
            }
            val m = Regex("^(?:option|choice|选项|选择项|答案选项)([a-j]|[1-9]|1[0-2])$").matchEntire(norm)
            if (m != null) separateCandidates += i to m.groupValues[1].uppercase()
        }
        val letterLike = separateCandidates.count { it.second.length == 1 && it.second[0] in 'A'..'J' }
        val allowSeparate = separateCandidates.size >= 2 && (letterLike >= 3 || hint || answerFields.isNotEmpty())
        val optionsTextFields = if (allowSeparate) emptyList() else {
            norms.indices.filter { norms[it] in OPTION_LIST_NAMES && it !in answerFields }.take(1)
        }
        if (!allowSeparate && optionsTextFields.isEmpty()) return null

        val spec = if (allowSeparate) {
            ChoiceSpec(
                optionFields = separateCandidates.map { it.first },
                answerFields = answerFields,
                optionLabels = separateCandidates.map { it.second },
            )
        } else {
            ChoiceSpec(optionsTextFields = optionsTextFields, answerFields = answerFields)
        }
        if (sampleFields.isNotEmpty()) {
            return spec.takeIf { buildContent(sampleFields, it) != null }
        }
        return spec.takeIf { hint || answerFields.isNotEmpty() }
    }

    fun questionIndex(noteTypeName: String, fields: List<String>, spec: ChoiceSpec, wordIndex: Int?): Int {
        val data = spec.dataFields
        val questionNames = fields.map { normalizeName(it) }
        val named = questionNames.indexOfFirst { it in QUESTION_NAMES }
        if (named >= 0 && named !in data) return named
        if (wordIndex != null && wordIndex in fields.indices && wordIndex !in data) return wordIndex
        return fields.indices.firstOrNull { it !in data } ?: 0
    }
}
