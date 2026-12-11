package com.nuvio.app.features.details.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.dismissNuvioBottomSheet
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.features.details.MaxUnwantedKeywordCategories
import com.nuvio.app.features.details.MaxUnwantedKeywords
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.UnwantedKeywordCategory
import com.nuvio.app.features.details.UnwantedKeywordCategoryKind
import com.nuvio.app.features.details.normalizeUnwantedKeyword
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_back
import nuvio.composeapp.generated.resources.action_cancel
import nuvio.composeapp.generated.resources.action_save
import nuvio.composeapp.generated.resources.details_keyword_filter_check
import nuvio.composeapp.generated.resources.details_keyword_filter_checking
import nuvio.composeapp.generated.resources.details_keyword_filter_show_keywords
import nuvio.composeapp.generated.resources.details_keywords
import nuvio.composeapp.generated.resources.details_keywords_add_to_category
import nuvio.composeapp.generated.resources.details_keywords_add_to_category_action
import nuvio.composeapp.generated.resources.details_keywords_added
import nuvio.composeapp.generated.resources.details_keywords_empty
import nuvio.composeapp.generated.resources.details_keywords_hold_to_add
import nuvio.composeapp.generated.resources.details_keywords_loading
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_general
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_create
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_inappropriate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_kind_possible
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_duplicate
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keywords_limit
import org.jetbrains.compose.resources.stringResource

/**
 * Actions that let the keyword sheet add title keywords to the user's unwanted keyword list.
 *
 * [configuredKeywords] holds normalized keywords so already-configured entries can be marked in
 * the sheet without duplicating the normalization rules here.
 */
data class UnwantedKeywordSheetActions(
    val categories: List<UnwantedKeywordCategory>,
    val configuredKeywords: Set<String>,
    val isCategoryNameAvailable: (String, UnwantedKeywordCategoryKind) -> Boolean,
    val onAddKeyword: (categoryId: String, keyword: String) -> Boolean,
    val onCreateCategoryWithKeyword: (
        name: String,
        kind: UnwantedKeywordCategoryKind,
        keyword: String,
    ) -> Boolean,
)

/**
 * Compact icon-only action that asks the keyword filter to check the current title manually.
 *
 * The automatic check runs silently in the background; this chip is the explicit path that also
 * consults MDBList when the user enabled it in settings. It sits next to the Parents Guide badge
 * so it stays visually aligned with the guide action. Holding the chip reveals the title's
 * keywords, which makes it easy to review what the title is about without leaving the details
 * screen.
 */
@Composable
internal fun KeywordFilterCheckChip(
    keywords: List<String>,
    inProgress: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLoadKeywords: (suspend () -> List<String>)? = null,
    unwantedActions: UnwantedKeywordSheetActions? = null,
) {
    val tokens = MaterialTheme.nuvio
    var showKeywords by remember { mutableStateOf(false) }
    var loadedKeywords by remember(keywords) { mutableStateOf(keywords) }
    val accessibleName = stringResource(
        if (inProgress) {
            Res.string.details_keyword_filter_checking
        } else {
            Res.string.details_keyword_filter_check
        },
    )
    val showKeywordsLabel = stringResource(Res.string.details_keyword_filter_show_keywords)
    Row(
        modifier = modifier
            .clip(MetaBadgeShape)
            .background(tokens.colors.textPrimary.copy(alpha = tokens.opacity.hover))
            .combinedClickable(
                enabled = !inProgress,
                role = Role.Button,
                onClickLabel = accessibleName,
                onLongClickLabel = showKeywordsLabel,
                onLongClick = { showKeywords = true },
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) { contentDescription = accessibleName }
            .padding(MetaBadgePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Tag,
            contentDescription = null,
            tint = tokens.colors.textMuted,
            modifier = Modifier.size(14.dp),
        )
        if (inProgress) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = tokens.colors.textMuted,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(14.dp),
            )
        }
    }

    if (showKeywords) {
        KeywordFilterKeywordsSheet(
            keywords = loadedKeywords,
            onLoadKeywords = onLoadKeywords.takeIf { loadedKeywords.isEmpty() },
            onLoaded = { loadedKeywords = it },
            unwantedActions = unwantedActions,
            onDismiss = { showKeywords = false },
        )
    }
}

private sealed interface KeywordSheetMode {
    data object Keywords : KeywordSheetMode
    data class PickCategory(val keyword: String) : KeywordSheetMode
    data class CreateCategory(val keyword: String) : KeywordSheetMode
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun KeywordFilterKeywordsSheet(
    keywords: List<String>,
    onLoadKeywords: (suspend () -> List<String>)?,
    onLoaded: (List<String>) -> Unit,
    unwantedActions: UnwantedKeywordSheetActions?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val tokens = MaterialTheme.nuvio
    var displayedKeywords by remember(keywords) { mutableStateOf(keywords) }
    var loading by remember(keywords) {
        mutableStateOf(keywords.isEmpty() && onLoadKeywords != null)
    }
    var mode by remember { mutableStateOf<KeywordSheetMode>(KeywordSheetMode.Keywords) }
    val keywordsScrollState = rememberScrollState()
    val pickerScrollState = rememberScrollState()
    val duplicateMessage = stringResource(Res.string.settings_meta_unwanted_keywords_duplicate)
    val limitMessage = stringResource(
        Res.string.settings_meta_unwanted_keywords_limit,
        MaxUnwantedKeywords,
    )
    LaunchedEffect(keywords) {
        val load = onLoadKeywords ?: return@LaunchedEffect
        if (displayedKeywords.isNotEmpty()) return@LaunchedEffect
        loading = true
        val loaded = runCatching { load() }.getOrDefault(emptyList())
        displayedKeywords = loaded
        onLoaded(loaded)
        loading = false
    }
    LaunchedEffect(mode) {
        // The picker panes are shorter than the keyword list; always start them at the top
        // instead of reusing whatever offset the list had.
        if (mode != KeywordSheetMode.Keywords) {
            pickerScrollState.scrollTo(0)
        }
    }
    PlatformBackHandler(enabled = mode != KeywordSheetMode.Keywords) {
        mode = when (val current = mode) {
            is KeywordSheetMode.PickCategory -> KeywordSheetMode.Keywords
            is KeywordSheetMode.CreateCategory -> KeywordSheetMode.PickCategory(current.keyword)
            KeywordSheetMode.Keywords -> KeywordSheetMode.Keywords
        }
    }
    val dismiss: () -> Unit = {
        coroutineScope.launch {
            dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
        }
    }

    fun openKeywordPicker(keyword: String) {
        val actions = unwantedActions ?: return
        when {
            normalizeUnwantedKeyword(keyword) in actions.configuredKeywords ->
                NuvioToastController.show(duplicateMessage)
            actions.configuredKeywords.size >= MaxUnwantedKeywords ->
                NuvioToastController.show(limitMessage)
            else -> mode = KeywordSheetMode.PickCategory(keyword)
        }
    }

    fun addKeywordToCategory(category: UnwantedKeywordCategory, keyword: String) {
        val actions = unwantedActions ?: return
        if (actions.onAddKeyword(category.id, keyword)) {
            mode = KeywordSheetMode.Keywords
        } else if (normalizeUnwantedKeyword(keyword) in actions.configuredKeywords) {
            NuvioToastController.show(duplicateMessage)
        } else {
            NuvioToastController.show(limitMessage)
        }
    }

    NuvioModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = nuvioSafeBottomPadding(20.dp)),
        ) {
            when (val current = mode) {
                KeywordSheetMode.Keywords -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(keywordsScrollState),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KeywordSheetKeywordsContent(
                        keywords = displayedKeywords,
                        loading = loading,
                        unwantedActions = unwantedActions,
                        onKeywordLongPress = ::openKeywordPicker,
                    )
                }
                is KeywordSheetMode.PickCategory -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(pickerScrollState),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KeywordSheetCategoryPickerContent(
                        keyword = current.keyword,
                        categories = unwantedActions?.categories.orEmpty(),
                        canCreateCategory = (unwantedActions?.categories?.size ?: 0) <
                            MaxUnwantedKeywordCategories,
                        onBack = { mode = KeywordSheetMode.Keywords },
                        onSelect = { category -> addKeywordToCategory(category, current.keyword) },
                        onCreateCategory = {
                            mode = KeywordSheetMode.CreateCategory(current.keyword)
                        },
                    )
                }
                is KeywordSheetMode.CreateCategory -> {
                    val actions = unwantedActions
                    if (actions == null) {
                        LaunchedEffect(current.keyword) {
                            mode = KeywordSheetMode.Keywords
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(pickerScrollState),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            KeywordSheetCreateCategoryContent(
                                keyword = current.keyword,
                                actions = actions,
                                onBack = {
                                    mode = KeywordSheetMode.PickCategory(current.keyword)
                                },
                                onCreated = { mode = KeywordSheetMode.Keywords },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordSheetKeywordsContent(
    keywords: List<String>,
    loading: Boolean,
    unwantedActions: UnwantedKeywordSheetActions?,
    onKeywordLongPress: (String) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    // Provider keywords can contain variants that only differ in punctuation or invisible
    // characters; they normalize to the same filter keyword, so show a single chip for them.
    val uniqueKeywords = remember(keywords) {
        keywords.distinctBy { normalizeUnwantedKeyword(it) }
    }
    Text(
        text = stringResource(Res.string.details_keywords),
        style = MaterialTheme.typography.titleMedium,
        color = tokens.colors.textPrimary,
    )
    if (unwantedActions != null) {
        Text(
            text = stringResource(Res.string.details_keywords_hold_to_add),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textMuted,
        )
    }
    if (loading) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = tokens.colors.textMuted,
            )
            Text(
                text = stringResource(Res.string.details_keywords_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textMuted,
            )
        }
    } else if (uniqueKeywords.isEmpty()) {
        Text(
            text = stringResource(Res.string.details_keywords_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textMuted,
        )
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            uniqueKeywords.forEach { keyword ->
                val added = unwantedActions != null &&
                    normalizeUnwantedKeyword(keyword) in unwantedActions.configuredKeywords
                KeywordPreviewChip(
                    keyword = keyword,
                    added = added,
                    onLongClick = if (unwantedActions != null) {
                        { onKeywordLongPress(keyword) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun KeywordSheetHeader(
    title: String,
    onBack: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(Res.string.action_back),
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = tokens.colors.textPrimary,
        )
    }
}

@Composable
private fun KeywordSheetCategoryPickerContent(
    keyword: String,
    categories: List<UnwantedKeywordCategory>,
    canCreateCategory: Boolean,
    onBack: () -> Unit,
    onSelect: (UnwantedKeywordCategory) -> Unit,
    onCreateCategory: () -> Unit,
) {
    KeywordSheetHeader(
        title = stringResource(Res.string.details_keywords_add_to_category, keyword),
        onBack = onBack,
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        categories.forEach { category ->
            val displayName = category.name.ifBlank {
                stringResource(Res.string.settings_meta_unwanted_keyword_categories_general)
            }
            val kindLabel = stringResource(
                when (category.kind) {
                    UnwantedKeywordCategoryKind.INAPPROPRIATE ->
                        Res.string.settings_meta_unwanted_keyword_category_kind_inappropriate
                    UnwantedKeywordCategoryKind.POSSIBLE ->
                        Res.string.settings_meta_unwanted_keyword_category_kind_possible
                },
            )
            CategoryPickerRow(
                title = displayName,
                subtitle = kindLabel,
                onClick = { onSelect(category) },
                indicator = category.kind.indicator,
            )
        }
        if (canCreateCategory) {
            CategoryPickerRow(
                title = stringResource(Res.string.settings_meta_unwanted_keyword_category_create),
                subtitle = null,
                onClick = onCreateCategory,
            )
        }
    }
}

@Composable
private fun CategoryPickerRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    indicator: ParentsGuideCompatibility? = null,
) {
    val tokens = MaterialTheme.nuvio
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = tokens.colors.surface,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(tokens.borders.thin, tokens.colors.borderStrong),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.colors.textPrimary,
                )
                if (subtitle != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (indicator != null) {
                            ParentsGuideCompatibilityIcon(
                                state = indicator,
                                contentDescription = null,
                            )
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textMuted,
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun KeywordSheetCreateCategoryContent(
    keyword: String,
    actions: UnwantedKeywordSheetActions,
    onBack: () -> Unit,
    onCreated: () -> Unit,
) {
    var name by rememberSaveable(keyword) { mutableStateOf("") }
    var kind by rememberSaveable(keyword) {
        mutableStateOf(UnwantedKeywordCategoryKind.INAPPROPRIATE)
    }
    val trimmedName = name.trim()
    val duplicate = trimmedName.isNotEmpty() &&
        !actions.isCategoryNameAvailable(trimmedName, kind)

    KeywordSheetHeader(
        title = stringResource(Res.string.settings_meta_unwanted_keyword_category_create),
        onBack = onBack,
    )
    UnwantedKeywordCategoryForm(
        name = name,
        onNameChange = { name = it },
        kind = kind,
        onKindChange = { kind = it },
        isDuplicateName = duplicate,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(Res.string.action_cancel))
        }
        TextButton(
            enabled = trimmedName.isNotEmpty() && !duplicate,
            onClick = {
                if (actions.onCreateCategoryWithKeyword(trimmedName, kind, keyword)) {
                    onCreated()
                }
            },
        ) {
            Text(stringResource(Res.string.action_save))
        }
    }
}

@Composable
private fun KeywordPreviewChip(
    keyword: String,
    added: Boolean,
    onLongClick: (() -> Unit)?,
) {
    val tokens = MaterialTheme.nuvio
    val addLabel = stringResource(
        Res.string.details_keywords_add_to_category_action,
        keyword,
    )
    val addedDescription = stringResource(Res.string.details_keywords_added)
    Surface(
        modifier = if (onLongClick != null) {
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = addLabel,
                    onLongClick = onLongClick,
                    onClick = {},
                )
                .semantics { contentDescription = addLabel }
        } else {
            Modifier
        },
        shape = RoundedCornerShape(8.dp),
        color = tokens.colors.overlaySelected,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(tokens.borders.thin, tokens.colors.borderStrong),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = keyword,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (added) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = addedDescription,
                    tint = tokens.colors.textMuted,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
