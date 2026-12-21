package com.nuvio.app.features.settings

/** How provider logos are presented for selection on the Discover screen. */
enum class StreamingServicesLayout(
    val key: String,
) {
    RAIL("rail"),
    SHEET("sheet"),
    ;

    companion object {
        fun fromKey(key: String?): StreamingServicesLayout =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SHEET
    }
}
