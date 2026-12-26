package com.nuvio.app.features.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.search.SearchRepository
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_cancel
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_rail_description
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_rail_title
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_sheet_description
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_sheet_title
import nuvio.composeapp.generated.resources.settings_discover_streaming_layout_title
import nuvio.composeapp.generated.resources.settings_discover_streaming_services_enabled_description
import nuvio.composeapp.generated.resources.settings_discover_streaming_services_enabled_title
import nuvio.composeapp.generated.resources.settings_layout_discover_description
import nuvio.composeapp.generated.resources.settings_layout_discover_section
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.discoverSettingsContent(
    isTablet: Boolean,
) {
    item {
        var showLayoutDialog by rememberSaveable { mutableStateOf(false) }
        val servicesEnabled by ThemeSettingsRepository.streamingServicesEnabled.collectAsStateWithLifecycle()
        val masterEnabled by ThemeSettingsRepository.streamingServicesMasterEnabled.collectAsStateWithLifecycle()
        val effectiveEnabled = masterEnabled && servicesEnabled
        val servicesLayout by ThemeSettingsRepository.streamingServicesLayout.collectAsStateWithLifecycle()
        SettingsSection(
            title = stringResource(Res.string.settings_layout_discover_section),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_discover_streaming_services_enabled_title),
                    description = stringResource(Res.string.settings_discover_streaming_services_enabled_description),
                    checked = servicesEnabled,
                    isTablet = isTablet,
                    onCheckedChange = { value ->
                        ThemeSettingsRepository.setStreamingServicesEnabled(value)
                        SearchRepository.onStreamingServicesEnabledChanged()
                    },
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
                        description = stringResource(Res.string.settings_discover_streaming_layout_rail_description),
                        selected = servicesLayout == StreamingServicesLayout.RAIL,
                        enabled = effectiveEnabled,
                        isTablet = isTablet,
                        onClick = {
                            ThemeSettingsRepository.setStreamingServicesLayout(StreamingServicesLayout.RAIL)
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
                            ThemeSettingsRepository.setStreamingServicesLayout(StreamingServicesLayout.SHEET)
                        },
                    )
                }
            }
        }
        if (showLayoutDialog && !isTablet) {
            StreamingServicesLayoutDialog(
                selectedLayout = servicesLayout,
                descriptionRes = Res.string.settings_layout_discover_description,
                railDescriptionRes = Res.string.settings_discover_streaming_layout_rail_description,
                onLayoutSelected = { layout ->
                    ThemeSettingsRepository.setStreamingServicesLayout(layout)
                    showLayoutDialog = false
                },
                onDismiss = { showLayoutDialog = false },
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun StreamingServicesLayoutDialog(
    selectedLayout: StreamingServicesLayout,
    descriptionRes: StringResource,
    railDescriptionRes: StringResource,
    onLayoutSelected: (StreamingServicesLayout) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    DialogSurface(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_discover_streaming_layout_title),
    ) {
        Text(
            text = stringResource(descriptionRes),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
        )
        StreamingServicesLayout.entries.forEach { layout ->
            Row(
                modifier = Modifier.fillMaxWidth().selectable(
                    selected = layout == selectedLayout,
                    role = Role.RadioButton,
                    onClick = { onLayoutSelected(layout) },
                ).padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacing.controlGap),
            ) {
                RadioButton(selected = layout == selectedLayout, onClick = null)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(
                            when (layout) {
                                StreamingServicesLayout.RAIL ->
                                    Res.string.settings_discover_streaming_layout_rail_title
                                StreamingServicesLayout.SHEET ->
                                    Res.string.settings_discover_streaming_layout_sheet_title
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.colors.textPrimary,
                    )
                    Text(
                        text = stringResource(
                            when (layout) {
                                StreamingServicesLayout.RAIL ->
                                    railDescriptionRes
                                StreamingServicesLayout.SHEET ->
                                    Res.string.settings_discover_streaming_layout_sheet_description
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.colors.textSecondary,
                    )
                }
            }
        }
        DialogButtons {
            DialogButton(
                text = stringResource(Res.string.action_cancel),
                onClick = onDismiss,
            )
        }
    }
}

@Composable
internal fun StreamingLayoutOptionRow(
    title: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    isTablet: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val horizontalPadding = if (isTablet) 20.dp else 16.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = horizontalPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
                .alpha(if (enabled) 1f else tokens.opacity.medium),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
            )
        }
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(
                selectedColor = tokens.colors.accent,
                unselectedColor = tokens.colors.textMuted,
            ),
        )
    }
}
