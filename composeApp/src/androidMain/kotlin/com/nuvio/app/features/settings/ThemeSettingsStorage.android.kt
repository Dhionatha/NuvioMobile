package com.nuvio.app.features.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.nuvio.app.core.sync.decodeSyncBoolean
import com.nuvio.app.core.sync.decodeSyncString
import com.nuvio.app.core.sync.encodeSyncBoolean
import com.nuvio.app.core.sync.encodeSyncString
import com.nuvio.app.core.storage.ProfileScopedKey
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

actual object ThemeSettingsStorage {
    private const val preferencesName = "nuvio_theme_settings"
    private const val selectedThemeKey = "selected_theme"
    private const val customThemeColorsKey = "custom_theme_colors"
    private const val amoledEnabledKey = "amoled_enabled"
    private const val liquidGlassNativeTabBarEnabledKey = "liquid_glass_native_tab_bar_enabled"
    private const val selectedAppLanguageKey = "selected_app_language"
    private const val NAV_BAR_STYLE_KEY = "nav_bar_style"
    private const val navBarGlowEnabledKey = "nav_bar_glow_enabled"
    private const val streamingServicesEnabledKey = "streaming_services_enabled"
    private const val streamingServicesLayoutKey = "streaming_services_layout"
    private const val streamingServicesMasterEnabledKey = "streaming_services_master_enabled"
    private const val streamingServicesEnabledLibraryKey = "streaming_services_enabled_library"
    private const val streamingServicesLayoutLibraryKey = "streaming_services_layout_library"
    private val profileScopedSyncKeys = listOf(
        selectedThemeKey,
        customThemeColorsKey,
        amoledEnabledKey,
        navBarGlowEnabledKey,
        liquidGlassNativeTabBarEnabledKey,
        NAV_BAR_STYLE_KEY,
        streamingServicesEnabledKey,
        streamingServicesLayoutKey,
        streamingServicesMasterEnabledKey,
        streamingServicesEnabledLibraryKey,
        streamingServicesLayoutLibraryKey,
    )

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        applySelectedAppLanguage(loadSelectedAppLanguage() ?: AppLanguage.DEVICE.code)
    }

    actual fun loadSelectedTheme(profileId: Int): String? =
        preferences?.getString(ProfileScopedKey.of(selectedThemeKey, profileId), null)

    actual fun saveSelectedTheme(themeName: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(selectedThemeKey), themeName)
            ?.apply()
    }

    actual fun loadCustomThemeColors(profileId: Int): String? =
        preferences?.getString(ProfileScopedKey.of(customThemeColorsKey, profileId), null)

    actual fun saveCustomThemeColors(colors: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(customThemeColorsKey), colors)
            ?.apply()
    }

    actual fun loadAmoledEnabled(): Boolean? =
        preferences?.let { prefs ->
            val key = ProfileScopedKey.of(amoledEnabledKey)
            if (prefs.contains(key)) prefs.getBoolean(key, false) else null
        }

    actual fun saveAmoledEnabled(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(ProfileScopedKey.of(amoledEnabledKey), enabled)
            ?.apply()
    }

    actual fun loadNavBarGlowEnabled(): Boolean? =
        preferences?.let { prefs ->
            val key = ProfileScopedKey.of(navBarGlowEnabledKey)
            if (prefs.contains(key)) prefs.getBoolean(key, false) else null
        }

    actual fun saveNavBarGlowEnabled(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(ProfileScopedKey.of(navBarGlowEnabledKey), enabled)
            ?.apply()
    }

    actual fun loadStreamingServicesEnabled(): Boolean? =
        preferences?.let { prefs ->
            val key = ProfileScopedKey.of(streamingServicesEnabledKey)
            if (prefs.contains(key)) prefs.getBoolean(key, true) else null
        }

    actual fun saveStreamingServicesEnabled(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(ProfileScopedKey.of(streamingServicesEnabledKey), enabled)
            ?.apply()
    }

    actual fun loadStreamingServicesLayout(): String? =
        preferences?.getString(ProfileScopedKey.of(streamingServicesLayoutKey), null)

    actual fun saveStreamingServicesLayout(layoutKey: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(streamingServicesLayoutKey), layoutKey)
            ?.apply()
    }

    actual fun loadStreamingServicesMasterEnabled(): Boolean? =
        preferences?.let { prefs ->
            val key = ProfileScopedKey.of(streamingServicesMasterEnabledKey)
            if (prefs.contains(key)) prefs.getBoolean(key, true) else null
        }

    actual fun saveStreamingServicesMasterEnabled(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(ProfileScopedKey.of(streamingServicesMasterEnabledKey), enabled)
            ?.apply()
    }

    actual fun loadStreamingServicesEnabledLibrary(): Boolean? =
        preferences?.let { prefs ->
            val key = ProfileScopedKey.of(streamingServicesEnabledLibraryKey)
            if (prefs.contains(key)) prefs.getBoolean(key, true) else null
        }

    actual fun saveStreamingServicesEnabledLibrary(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(ProfileScopedKey.of(streamingServicesEnabledLibraryKey), enabled)
            ?.apply()
    }

    actual fun loadStreamingServicesLayoutLibrary(): String? =
        preferences?.getString(ProfileScopedKey.of(streamingServicesLayoutLibraryKey), null)

    actual fun saveStreamingServicesLayoutLibrary(layoutKey: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(streamingServicesLayoutLibraryKey), layoutKey)
            ?.apply()
    }

    actual fun loadLiquidGlassNativeTabBarEnabled(): Boolean? =
        preferences?.let { prefs ->
            val key = ProfileScopedKey.of(liquidGlassNativeTabBarEnabledKey)
            if (prefs.contains(key)) prefs.getBoolean(key, false) else null
        }

    actual fun saveLiquidGlassNativeTabBarEnabled(enabled: Boolean) {
        preferences
            ?.edit()
            ?.putBoolean(ProfileScopedKey.of(liquidGlassNativeTabBarEnabledKey), enabled)
            ?.apply()
    }

    actual fun loadSelectedAppLanguage(): String? {
        val value = preferences?.getString(selectedAppLanguageKey, null)
        if (value != null) return value
        val legacy = preferences?.getString(ProfileScopedKey.of(selectedAppLanguageKey), null)
        if (legacy != null) saveSelectedAppLanguage(legacy)
        return legacy
    }

    actual fun saveSelectedAppLanguage(languageCode: String) {
        preferences
            ?.edit()
            ?.putString(selectedAppLanguageKey, languageCode)
            ?.apply()
    }

    actual fun applySelectedAppLanguage(languageCode: String) {
        if (languageCode.equals("device", ignoreCase = true)) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        } else {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(languageCode),
            )
        }
    }

    actual fun loadNavBarStyle(): String? =
        preferences?.getString(ProfileScopedKey.of(NAV_BAR_STYLE_KEY), null)

    actual fun saveNavBarStyle(styleKey: String) {
        preferences
            ?.edit()
            ?.putString(ProfileScopedKey.of(NAV_BAR_STYLE_KEY), styleKey)
            ?.apply()
    }

    actual fun exportToSyncPayload(): JsonObject = buildJsonObject {
        loadSelectedTheme()?.let { put(selectedThemeKey, encodeSyncString(it)) }
        loadCustomThemeColors()?.let { put(customThemeColorsKey, encodeSyncString(it)) }
        loadNavBarGlowEnabled()?.let { put(navBarGlowEnabledKey, encodeSyncBoolean(it)) }
        loadStreamingServicesEnabled()?.let { put(streamingServicesEnabledKey, encodeSyncBoolean(it)) }
        loadStreamingServicesLayout()?.let { put(streamingServicesLayoutKey, encodeSyncString(it)) }
        loadStreamingServicesMasterEnabled()?.let { put(streamingServicesMasterEnabledKey, encodeSyncBoolean(it)) }
        loadStreamingServicesEnabledLibrary()?.let { put(streamingServicesEnabledLibraryKey, encodeSyncBoolean(it)) }
        loadStreamingServicesLayoutLibrary()?.let { put(streamingServicesLayoutLibraryKey, encodeSyncString(it)) }
        loadAmoledEnabled()?.let { put(amoledEnabledKey, encodeSyncBoolean(it)) }
        loadLiquidGlassNativeTabBarEnabled()?.let { put(liquidGlassNativeTabBarEnabledKey, encodeSyncBoolean(it)) }
        loadNavBarStyle()?.let { put(NAV_BAR_STYLE_KEY, encodeSyncString(it)) }
    }

    actual fun replaceFromSyncPayload(payload: JsonObject) {
        val localStreamingEnabled = loadStreamingServicesEnabled()
        val localStreamingLayout = loadStreamingServicesLayout()
        val localStreamingMasterEnabled = loadStreamingServicesMasterEnabled()
        val localStreamingEnabledLibrary = loadStreamingServicesEnabledLibrary()
        val localStreamingLayoutLibrary = loadStreamingServicesLayoutLibrary()
        preferences?.edit()?.apply {
            profileScopedSyncKeys.forEach { remove(ProfileScopedKey.of(it)) }
        }?.apply()

        payload.decodeSyncString(selectedThemeKey)?.let(::saveSelectedTheme)
        payload.decodeSyncString(customThemeColorsKey)?.let(::saveCustomThemeColors)
        payload.decodeSyncBoolean(navBarGlowEnabledKey)?.let(::saveNavBarGlowEnabled)
        payload.decodeSyncBoolean(streamingServicesEnabledKey)?.let(::saveStreamingServicesEnabled)
            ?: localStreamingEnabled?.let(::saveStreamingServicesEnabled)
        payload.decodeSyncString(streamingServicesLayoutKey)?.let(::saveStreamingServicesLayout)
            ?: localStreamingLayout?.let(::saveStreamingServicesLayout)
        payload.decodeSyncBoolean(streamingServicesMasterEnabledKey)?.let(::saveStreamingServicesMasterEnabled)
            ?: localStreamingMasterEnabled?.let(::saveStreamingServicesMasterEnabled)
        payload.decodeSyncBoolean(streamingServicesEnabledLibraryKey)?.let(::saveStreamingServicesEnabledLibrary)
            ?: localStreamingEnabledLibrary?.let(::saveStreamingServicesEnabledLibrary)
        payload.decodeSyncString(streamingServicesLayoutLibraryKey)?.let(::saveStreamingServicesLayoutLibrary)
            ?: localStreamingLayoutLibrary?.let(::saveStreamingServicesLayoutLibrary)
        payload.decodeSyncBoolean(amoledEnabledKey)?.let(::saveAmoledEnabled)
        payload.decodeSyncBoolean(liquidGlassNativeTabBarEnabledKey)?.let(::saveLiquidGlassNativeTabBarEnabled)
        payload.decodeSyncString(NAV_BAR_STYLE_KEY)?.let(::saveNavBarStyle)
        applySelectedAppLanguage(loadSelectedAppLanguage() ?: AppLanguage.DEVICE.code)
    }
}
