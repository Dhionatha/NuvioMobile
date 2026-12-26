package com.nuvio.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_rail_title
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_sheet_description
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_sheet_title
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_title
import nuvio.composeapp.generated.resources.settings_layout_library_description
import nuvio.composeapp.generated.resources.settings_layout_library_section
import nuvio.composeapp.generated.resources.settings_library_streaming_layout_rail_description
import nuvio.composeapp.generated.resources.settings_library_streaming_services_enabled_description
import nuvio.composeapp.generated.resources.settings_library_streaming_services_enabled_title
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.librarySettingsContent(
    isTablet: Boolean,
) {
    item {
        var showLayoutDialog by rememberSaveable { mutableStateOf(false) }
        val servicesEnabled by ThemeSettingsRepository.streamingServicesEnabledLibrary.collectAsStateWithLifecycle()
        val masterEnabled by ThemeSettingsRepository.streamingServicesMasterEnabled.collectAsStateWithLifecycle()
        val effectiveEnabled = masterEnabled && servicesEnabled
        val servicesLayout by ThemeSettingsRepository.streamingServicesLayoutLibrary.collectAsStateWithLifecycle()
        SettingsSection(
            title = stringResource(Res.string.settings_layout_library_section),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_library_streaming_services_enabled_title),
                    description = stringResource(Res.string.settings_library_streaming_services_enabled_description),
                    checked = servicesEnabled,
                    isTablet = isTablet,
                    onCheckedChange = ThemeSettingsRepository::setStreamingServicesEnabledLibrary,
                )
                SettingsGroupDivider(isTablet = isTablet)
                if (!isTablet) {
                    SettingsNavigationRow(
                        title = stringResource(Res.string.settings_discover_streaming_layout_title),
                        description = stringResource(
                            when (servicesLayout) {
                                StreamingServicesLayout.RAIL ->
                                    Res.string.settings_discover_streaming_layout_rail_title
                                StreamingServicesLayout.SHEET ->
                                    Res.string.settings_discover_streaming_layout_sheet_title
                            },
                        ),
                        enabled = effectiveEnabled,
                        isTablet = false,
                        onClick = { showLayoutDialog = true },
                    )
                } else {
                    StreamingLayoutOptionRow(
                        title = stringResource(Res.string.settings_discover_streaming_layout_rail_title),
                        description = stringResource(Res.string.settings_library_streaming_layout_rail_description),
                        selected = servicesLayout == StreamingServicesLayout.RAIL,
                        enabled = effectiveEnabled,
                        isTablet = isTablet,
                        onClick = {
                            ThemeSettingsRepository.setStreamingServicesLayoutLibrary(StreamingServicesLayout.RAIL)
                        },
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    StreamingLayoutOptionRow(
                        title = stringResource(Res.string.settings_discover_streaming_layout_sheet_title),
                        description = stringResource(Res.string.settings_discover_streaming_layout_sheet_description),
                        selected = servicesLayout == StreamingServicesLayout.SHEET,
                        enabled = effectiveEnabled,
                        isTablet = isTablet,
                        onClick = {
                            ThemeSettingsRepository.setStreamingServicesLayoutLibrary(StreamingServicesLayout.SHEET)
                        },
                    )
                }
            }
        }
        if (showLayoutDialog && !isTablet) {
            StreamingServicesLayoutDialog(
                selectedLayout = servicesLayout,
                descriptionRes = Res.string.settings_layout_library_description,
                railDescriptionRes = Res.string.settings_library_streaming_layout_rail_description,
                onLayoutSelected = { layout ->
                    ThemeSettingsRepository.setStreamingServicesLayoutLibrary(layout)
                    showLayoutDialog = false
                },
                onDismiss = { showLayoutDialog = false },
            )
        }
    }
}
