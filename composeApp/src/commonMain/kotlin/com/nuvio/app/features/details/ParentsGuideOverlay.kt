package com.nuvio.app.features.details

/**
 * Platform hook for the opt-in floating Parents Guide button.
 *
 * Android draws a small floating button above other apps while the IMDb Parents Guide page is
 * open externally, letting the user set the compatibility indicator without leaving the guide.
 * Platforms without an overlay implementation report no support and ignore every call.
 */
internal expect object ParentsGuideOverlay {
    /** Whether this platform can draw a floating button over other apps. */
    fun isSupported(): Boolean

    /** Called after a URL was opened externally, with the URL that was opened. */
    fun onGuideUrlOpened(url: String)

    /** Called whenever the floating-button setting changes. */
    fun onFloatingButtonChanged(enabled: Boolean)
}
