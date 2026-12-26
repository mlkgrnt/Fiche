package app.fiche.render

/** A block-level piece of a rendered card face. */
sealed interface Block {
    data class Paragraph(val inlines: List<Inline>) : Block
    data class Heading(val level: Int, val inlines: List<Inline>) : Block

    /** Muted supporting line (pronunciation, translation under the word, etc.). */
    data class Meta(val inlines: List<Inline>) : Block
    data class ListBlock(val ordered: Boolean, val items: List<List<Block>>) : Block
    data class Quote(val blocks: List<Block>) : Block
    data class Code(val text: String) : Block
    data class Image(val src: String, val alt: String?) : Block
    data class Audio(val name: String) : Block

    /** A labelled field group, used on answer sides ("释义", "例句", or an extra field's name). */
    data class Section(val label: String, val blocks: List<Block>) : Block
    /** A multiple-choice option row; [correct] is null before submission, then true/false on the answer side. */
    data class Choice(val label: String, val blocks: List<Block>, val correct: Boolean? = null) : Block
    data object Divider : Block
}

sealed interface Inline {
    data class Text(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strike: Boolean = false,
        val code: Boolean = false,
        /** Revealed active cloze: drawn with a highlight background. */
        val cloze: Boolean = false,
    ) : Inline

    /** Active cloze on the question side: "【提示】" or "[…]". */
    data class ClozeBlank(val hint: String?) : Inline
    data object Break : Inline
}
