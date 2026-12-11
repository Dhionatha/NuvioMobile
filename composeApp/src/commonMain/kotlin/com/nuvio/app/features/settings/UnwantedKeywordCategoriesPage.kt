package com.nuvio.app.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.Chip
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtonStyle
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.core.ui.NuvioActionLabel
import com.nuvio.app.core.ui.NuvioIconActionButton
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.details.MaxUnwantedKeywordCategories
import com.nuvio.app.features.details.MaxUnwantedKeywordCategoryNameLength
import com.nuvio.app.features.details.MaxUnwantedKeywords
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.UnwantedKeywordCategory
import com.nuvio.app.features.details.UnwantedKeywordCategoryKind
import com.nuvio.app.features.details.UnwantedKeywordsScope
import com.nuvio.app.features.details.components.ParentsGuideCompatibilityIcon
import com.nuvio.app.features.details.components.UnwantedKeywordCategoryForm
import com.nuvio.app.features.details.filterKeywordSuggestions
import com.nuvio.app.features.details.normalizeUnwantedKeyword
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_cancel
import nuvio.composeapp.generated.resources.action_delete
import nuvio.composeapp.generated.resources.action_save
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_add
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_empty
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_general
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_limit
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_summary
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_add
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_create
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_delete
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_delete_message
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_delete_title
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_duplicate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_edit
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_edit_title
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_keywords
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_keywords_empty
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_inappropriate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_inappropriate_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_possible
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_possible_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_name
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_name_duplicate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_name_hint
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_add_action
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_add_hint
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_duplicate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_limit
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_remove
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_scope
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_scope_active
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_scope_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_searching
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_suggestions
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_scope_global
import nuvio.composeapp.generated.resources.settings_parents_guide_indicator_scope_profile
import org.jetbrains.compose.resources.stringResource

private const val KeywordSuggestionMinChars = 2
private const val KeywordSuggestionDebounceMillis = 350L

/**
 * Inline content of the keyword-categories page, used by the full-screen route and by the
 * phone/tablet settings list. Everything lives in a single item so the editor dialogs stay
 * composed while the page scrolls.
 */
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.unwantedKeywordCategoriesContent(
    isTablet: Boolean,
    uiState: MetaScreenSettingsUiState,
) {
    item {
        var creatingCategory by rememberSaveable { mutableStateOf(false) }
        var editingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
        var deletingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
        val categories = uiState.unwantedKeywordCategories

        SettingsSection(
            title = stringResource(Res.string.settings_meta_unwanted_keywords_scope),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsChipRow(
                    title = stringResource(
                        Res.string.settings_meta_unwanted_keywords_scope_active,
                        stringResource(
                            when (uiState.unwantedKeywordsScope) {
                                UnwantedKeywordsScope.PROFILE ->
                                    Res.string.settings_parents_guide_indicator_scope_profile
                                UnwantedKeywordsScope.GLOBAL ->
                                    Res.string.settings_parents_guide_indicator_scope_global
                            },
                        ),
                    ),
                    description = stringResource(
                        Res.string.settings_meta_unwanted_keywords_scope_description,
                    ),
                    isTablet = isTablet,
                ) {
                    UnwantedKeywordsScope.entries.forEach { scope ->
                        Chip(
                            label = stringResource(
                                when (scope) {
                                    UnwantedKeywordsScope.PROFILE ->
                                        Res.string.settings_parents_guide_indicator_scope_profile
                                    UnwantedKeywordsScope.GLOBAL ->
                                        Res.string.settings_parents_guide_indicator_scope_global
                                },
                            ),
                            selected = uiState.unwantedKeywordsScope == scope,
                            onClick = { MetaScreenSettingsRepository.setUnwantedKeywordsScope(scope) },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SettingsSection(
            title = stringResource(Res.string.settings_meta_unwanted_keyword_categories),
            isTablet = isTablet,
            subtitle = stringResource(
                Res.string.settings_meta_unwanted_keyword_categories_summary,
                categories.size,
                uiState.unwantedKeywords.size,
            ),
            actions = {
                NuvioActionLabel(
                    text = stringResource(Res.string.settings_meta_unwanted_keyword_categories_add),
                    onClick = { creatingCategory = true },
                )
            },
        ) {
            SettingsGroup(isTablet = isTablet) {
                Text(
                    text = stringResource(
                        Res.string.settings_meta_unwanted_keyword_categories_description,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.nuvio.colors.textMuted,
                    modifier = Modifier.padding(
                        horizontal = if (isTablet) 20.dp else 16.dp,
                        vertical = 14.dp,
                    ),
                )
            }
        }

        if (categories.isEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            SettingsGroup(isTablet = isTablet) {
                Text(
                    text = stringResource(
                        Res.string.settings_meta_unwanted_keyword_categories_empty,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.nuvio.colors.textMuted,
                    modifier = Modifier.padding(
                        horizontal = if (isTablet) 20.dp else 16.dp,
                        vertical = 14.dp,
                    ),
                )
            }
        } else {
            categories.forEach { category ->
                Spacer(modifier = Modifier.height(16.dp))
                UnwantedKeywordCategoryCard(
                    isTablet = isTablet,
                    category = category,
                    allKeywords = uiState.unwantedKeywords,
                    onEdit = { editingCategoryId = category.id },
                    onDelete = { deletingCategoryId = category.id },
                )
            }
        }

        if (categories.size >= MaxUnwantedKeywordCategories) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    Res.string.settings_meta_unwanted_keyword_categories_limit,
                    MaxUnwantedKeywordCategories,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.nuvio.colors.textMuted,
                modifier = Modifier.padding(horizontal = NuvioTokens.Radius.card),
            )
        }

        if (creatingCategory) {
            UnwantedKeywordCategoryEditorDialog(
                initial = null,
                onDismiss = { creatingCategory = false },
                onConfirm = { name, kind ->
                    MetaScreenSettingsRepository.addUnwantedKeywordCategory(name, kind)
                    creatingCategory = false
                },
            )
        }

        val editing = editingCategoryId?.let { id -> categories.firstOrNull { it.id == id } }
        if (editing != null) {
            UnwantedKeywordCategoryEditorDialog(
                initial = editing,
                onDismiss = { editingCategoryId = null },
                onConfirm = { name, kind ->
                    MetaScreenSettingsRepository.editUnwantedKeywordCategory(
                        editing.id,
                        name,
                        kind,
                    )
                    editingCategoryId = null
                },
            )
        }

        val deleting = deletingCategoryId?.let { id -> categories.firstOrNull { it.id == id } }
        if (deleting != null) {
            UnwantedKeywordCategoryDeleteDialog(
                category = deleting,
                onDismiss = { deletingCategoryId = null },
                onConfirm = {
                    MetaScreenSettingsRepository.deleteUnwantedKeywordCategory(deleting.id)
                    deletingCategoryId = null
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnwantedKeywordCategoryCard(
    isTablet: Boolean,
    category: UnwantedKeywordCategory,
    allKeywords: List<String>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val displayName = category.name.ifBlank {
        stringResource(Res.string.settings_meta_unwanted_keyword_categories_general)
    }
    val duplicateNameMessage = stringResource(
        Res.string.settings_meta_unwanted_keyword_category_name_duplicate,
    )

    SettingsGroup(isTablet = isTablet) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isTablet) 20.dp else 16.dp,
                    end = if (isTablet) 8.dp else 4.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = displayName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            NuvioIconActionButton(
                icon = Icons.Rounded.Edit,
                contentDescription = stringResource(
                    Res.string.settings_meta_unwanted_keyword_category_edit,
                ),
                tint = tokens.colors.textMuted,
                onClick = onEdit,
            )
            NuvioIconActionButton(
                icon = Icons.Rounded.Delete,
                contentDescription = stringResource(
                    Res.string.settings_meta_unwanted_keyword_category_delete,
                ),
                tint = tokens.colors.textMuted,
                onClick = onDelete,
            )
        }
        HorizontalDivider(
            thickness = tokens.borders.hairline,
            color = tokens.colors.borderSubtle,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isTablet) 20.dp else 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UnwantedKeywordCategoryKind.entries.forEach { kind ->
                    Chip(
                        label = stringResource(
                            when (kind) {
                                UnwantedKeywordCategoryKind.INAPPROPRIATE ->
                                    Res.string.settings_meta_unwanted_keyword_category_kind_inappropriate
                                UnwantedKeywordCategoryKind.POSSIBLE ->
                                    Res.string.settings_meta_unwanted_keyword_category_kind_possible
                            },
                        ),
                        selected = category.kind == kind,
                        onClick = {
                            if (
                                !MetaScreenSettingsRepository.setUnwantedKeywordCategoryKind(
                                    category.id,
                                    kind,
                                )
                            ) {
                                NuvioToastController.show(duplicateNameMessage)
                            }
                        },
                        leadingIcon = {
                            ParentsGuideCompatibilityIcon(
                                state = kind.indicator,
                                contentDescription = null,
                            )
                        },
                    )
                }
            }
            Text(
                text = stringResource(
                    when (category.kind) {
                        UnwantedKeywordCategoryKind.INAPPROPRIATE ->
                            Res.string.settings_meta_unwanted_keyword_category_kind_inappropriate_description
                        UnwantedKeywordCategoryKind.POSSIBLE ->
                            Res.string.settings_meta_unwanted_keyword_category_kind_possible_description
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
            )

            Text(
                text = stringResource(
                    Res.string.settings_meta_unwanted_keyword_category_keywords,
                    category.keywords.size,
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )

            if (category.keywords.isEmpty()) {
                Text(
                    text = stringResource(
                        Res.string.settings_meta_unwanted_keyword_category_keywords_empty,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    category.keywords.forEach { keyword ->
                        UnwantedKeywordChip(
                            keyword = keyword,
                            onRemove = {
                                MetaScreenSettingsRepository.removeUnwantedKeywordFromCategory(
                                    category.id,
                                    keyword,
                                )
                            },
                        )
                    }
                }
            }

            UnwantedKeywordInput(
                category = category,
                allKeywords = allKeywords,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnwantedKeywordInput(
    category: UnwantedKeywordCategory,
    allKeywords: List<String>,
) {
    var draft by rememberSaveable(category.id) { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf(emptyList<String>()) }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val suggestionsRequester = remember { BringIntoViewRequester() }
    val suggestionsScrollState = rememberScrollState()
    val inputScope = rememberCoroutineScope()
    val tokens = MaterialTheme.nuvio

    val duplicateMessage = stringResource(Res.string.settings_meta_unwanted_keywords_duplicate)
    val limitMessage = stringResource(
        Res.string.settings_meta_unwanted_keywords_limit,
        MaxUnwantedKeywords,
    )

    fun add(keyword: String) {
        val normalized = normalizeUnwantedKeyword(keyword)
        if (normalized.isEmpty()) return
        if (allKeywords.size >= MaxUnwantedKeywords) {
            NuvioToastController.show(limitMessage)
            return
        }
        if (allKeywords.any { normalizeUnwantedKeyword(it) == normalized }) {
            NuvioToastController.show(duplicateMessage)
            return
        }
        if (MetaScreenSettingsRepository.addUnwantedKeywordToCategory(category.id, keyword)) {
            draft = ""
            suggestions = emptyList()
        }
    }

    LaunchedEffect(draft, category.id) {
        val query = draft.trim()
        if (query.length < KeywordSuggestionMinChars) {
            searching = false
            suggestions = emptyList()
            return@LaunchedEffect
        }
        searching = true
        suggestions = emptyList()
        delay(KeywordSuggestionDebounceMillis)
        suggestions = filterKeywordSuggestions(
            query = query,
            results = TmdbService.searchKeywords(query).map { it.name },
            existing = allKeywords,
        )
        searching = false
    }

    LaunchedEffect(searching, suggestions) {
        if (!searching && suggestions.isEmpty()) return@LaunchedEffect
        // Keep the suggestion card above the keyboard while the IME animates.
        repeat(2) {
            delay(120)
            runCatching { suggestionsRequester.bringIntoView() }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier
                .weight(1f)
                .bringIntoViewRequester(bringIntoViewRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        inputScope.launch {
                            // Keep the field above the keyboard while the IME animates in.
                            repeat(4) {
                                delay(150)
                                bringIntoViewRequester.bringIntoView()
                            }
                        }
                    }
                },
            singleLine = true,
            label = {
                Text(stringResource(Res.string.settings_meta_unwanted_keyword_category_add))
            },
            placeholder = {
                Text(stringResource(Res.string.settings_meta_unwanted_keywords_add_hint))
            },
            trailingIcon = if (searching) {
                {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = tokens.colors.textMuted,
                    )
                }
            } else {
                null
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tokens.colors.borderFocus.copy(alpha = tokens.opacity.strong),
                unfocusedBorderColor = tokens.colors.borderDefault.copy(alpha = tokens.opacity.medium),
                focusedContainerColor = tokens.colors.surface,
                unfocusedContainerColor = tokens.colors.surface,
                disabledContainerColor = tokens.colors.surface,
            ),
        )
        TextButton(
            enabled = draft.isNotBlank(),
            onClick = { add(draft) },
        ) {
            Text(stringResource(Res.string.settings_meta_unwanted_keywords_add_action))
        }
    }

    if (searching || suggestions.isNotEmpty()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 200.dp)
                .bringIntoViewRequester(suggestionsRequester),
            shape = RoundedCornerShape(8.dp),
            color = tokens.colors.surface,
            border = BorderStroke(tokens.borders.thin, tokens.colors.borderStrong),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(suggestionsScrollState)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (searching && suggestions.isEmpty()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = tokens.colors.textMuted,
                        )
                        Text(
                            text = stringResource(Res.string.settings_meta_unwanted_keywords_searching),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textMuted,
                        )
                    }
                }
                if (suggestions.isNotEmpty()) {
                    Text(
                        text = stringResource(Res.string.settings_meta_unwanted_keywords_suggestions),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.colors.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                    suggestions.forEach { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { add(suggestion) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = tokens.colors.textMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnwantedKeywordChip(
    keyword: String,
    onRemove: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val removeDescription = stringResource(
        Res.string.settings_meta_unwanted_keywords_remove,
        keyword,
    )
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tokens.colors.overlaySelected,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(
            tokens.borders.thin,
            tokens.colors.borderStrong,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = keyword,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRemove)
                    .semantics { contentDescription = removeDescription },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = tokens.colors.textMuted,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun UnwantedKeywordCategoryEditorDialog(
    initial: UnwantedKeywordCategory?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, kind: UnwantedKeywordCategoryKind) -> Unit,
) {
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var kind by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.kind ?: UnwantedKeywordCategoryKind.INAPPROPRIATE)
    }
    val duplicate = name.isNotBlank() &&
        !MetaScreenSettingsRepository.isUnwantedKeywordCategoryNameAvailable(
            name,
            kind,
            excludingId = initial?.id,
        )
    val trimmedName = name.trim()

    DialogSurface(
        onDismissRequest = onDismiss,
        title = stringResource(
            if (initial == null) {
                Res.string.settings_meta_unwanted_keyword_category_create
            } else {
                Res.string.settings_meta_unwanted_keyword_category_edit_title
            },
        ),
    ) {
        UnwantedKeywordCategoryForm(
            name = name,
            onNameChange = { name = it },
            kind = kind,
            onKindChange = { kind = it },
            isDuplicateName = duplicate,
        )
        DialogButtons {
            DialogButton(
                text = stringResource(Res.string.action_cancel),
                onClick = onDismiss,
            )
            DialogButton(
                text = stringResource(Res.string.action_save),
                style = DialogButtonStyle.Primary,
                enabled = trimmedName.isNotEmpty() && !duplicate,
                onClick = { onConfirm(trimmedName, kind) },
            )
        }
    }
}

@Composable
private fun UnwantedKeywordCategoryDeleteDialog(
    category: UnwantedKeywordCategory,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val displayName = category.name.ifBlank {
        stringResource(Res.string.settings_meta_unwanted_keyword_categories_general)
    }
    DialogSurface(
        onDismissRequest = onDismiss,
        title = stringResource(
            Res.string.settings_meta_unwanted_keyword_category_delete_title,
            displayName,
        ),
        message = stringResource(
            Res.string.settings_meta_unwanted_keyword_category_delete_message,
            category.keywords.size,
        ),
    ) {
        DialogButtons {
            DialogButton(
                text = stringResource(Res.string.action_cancel),
                onClick = onDismiss,
            )
            DialogButton(
                text = stringResource(Res.string.action_delete),
                style = DialogButtonStyle.Destructive,
                onClick = onConfirm,
            )
        }
    }
}

