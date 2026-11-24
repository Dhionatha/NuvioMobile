package com.nuvio.app.features.details

/**
 * Compatibility state the user picked for a title's or episode's Parents Guide.
 *
 * The indicator is never inferred from the guide data: the user reads the guide inside the
 * sheet and chooses one of these states manually. [null] (no entry) means "not evaluated yet"
 * and renders no indicator at all.
 */
enum class ParentsGuideCompatibility(val storageId: String) {
    /** No occurrence related to what the user dislikes was found in the guide. */
    NO_INCOMPATIBILITY("none"),

    /** The guide mentions content that may be unpleasant but does not have enough info to confirm. */
    POSSIBLE("possible"),

    /** The guide confirms content the user considers incompatible. */
    IDENTIFIED("identified"),

    /** The guide is empty for this title, so nothing can be confirmed. */
    UNCONFIRMED("unconfirmed"),
    ;

    companion object {
        fun fromStorageId(raw: String?): ParentsGuideCompatibility? =
            entries.firstOrNull { it.storageId == raw }
    }
}
