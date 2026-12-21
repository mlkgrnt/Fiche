package app.fiche.render

/**
 * Localized labels for the built-in field roles used as section titles on rendered cards.
 *
 * The renderer itself stays language-agnostic: the app installs a label provider before
 * rendering, and tests keep the default (the Chinese labels of [FieldRole]).
 */
object RenderLabels {

    @Volatile
    var roleLabel: (FieldRole) -> String = { it.label }
}
