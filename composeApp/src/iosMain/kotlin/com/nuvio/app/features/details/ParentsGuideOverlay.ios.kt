package com.nuvio.app.features.details

internal actual object ParentsGuideOverlay {
    actual fun isSupported(): Boolean = false

    actual fun onGuideUrlOpened(url: String) = Unit

    actual fun onFloatingButtonChanged(enabled: Boolean) = Unit
}
