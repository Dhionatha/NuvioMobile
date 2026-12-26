package com.nuvio.app.features.settings

import kotlinx.serialization.json.JsonObject

internal expect object ThemeSettingsStorage {
    fun loadSelectedTheme(): String?
    fun saveSelectedTheme(themeName: String)
    fun loadCustomThemeColors(): String?
    fun saveCustomThemeColors(colors: String)
    fun loadAmoledEnabled(): Boolean?
    fun saveAmoledEnabled(enabled: Boolean)
    fun loadLiquidGlassNativeTabBarEnabled(): Boolean?
    fun saveLiquidGlassNativeTabBarEnabled(enabled: Boolean)
    fun loadSelectedAppLanguage(): String?
    fun saveSelectedAppLanguage(languageCode: String)
    fun applySelectedAppLanguage(languageCode: String)
    fun loadNavBarStyle(): String?
    fun saveNavBarStyle(styleKey: String)
    fun loadNavBarGlowEnabled(): Boolean?
    fun saveNavBarGlowEnabled(enabled: Boolean)
    fun loadStreamingServicesEnabled(): Boolean?
    fun saveStreamingServicesEnabled(enabled: Boolean)
    fun loadStreamingServicesLayout(): String?
    fun saveStreamingServicesLayout(layoutKey: String)
    fun loadStreamingServicesMasterEnabled(): Boolean?
    fun saveStreamingServicesMasterEnabled(enabled: Boolean)
    fun loadStreamingServicesEnabledLibrary(): Boolean?
    fun saveStreamingServicesEnabledLibrary(enabled: Boolean)
    fun loadStreamingServicesLayoutLibrary(): String?
    fun saveStreamingServicesLayoutLibrary(layoutKey: String)
    fun exportToSyncPayload(): JsonObject
    fun replaceFromSyncPayload(payload: JsonObject)
}
