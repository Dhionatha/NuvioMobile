package com.nuvio.app.features.details.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import com.nuvio.app.features.details.MaxUnwantedKeywordCategoryDepth
import com.nuvio.app.features.details.MaxUnwantedKeywordNodes
import com.nuvio.app.features.details.MaxUnwantedKeywords
import com.nuvio.app.features.details.UnwantedKeywordCategory
import com.nuvio.app.features.details.UnwantedKeywordCategoryKind
import com.nuvio.app.features.details.flattenUnwantedKeywordCategories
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
import nuvio.composeapp.generated.resources.details_keywords_add_to_current_category
import nuvio.composeapp.generated.resources.details_keywords_added
import nuvio.composeapp.generated.resources.details_keywords_empty
import nuvio.composeapp.generated.resources.details_keywords_hold_to_add
import nuvio.composeapp.generated.resources.details_keywords_loading
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_empty_group
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_general
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_create
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_create_failed
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_subcategory_create
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_subcategory_inside
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_keywords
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
    val isCategoryNameAvailable: (
        name: String,
        kind: UnwantedKeywordCategoryKind,
        parentId: String?,
    ) -> Boolean,
    val onAddKeyword: (categoryId: String, keyword: String) -> Boolean,
    val onCreateCategory: (
        name: String,
        kind: UnwantedKeywordCategoryKind,
        parentId: String?,
    ) -> String?,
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
    data class CreateCategory(val keyword: String, val parentId: String? = null) : KeywordSheetMode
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
    // The picker replaces the keyword list while the long-press finger is still down. Disabling
    // the sheet drag until that gesture ends keeps the layout change from dismissing the sheet.
    var sheetGesturesEnabled by remember { mutableStateOf(true) }
    val confirmSheetValueChange = remember {
        { value: SheetValue ->
            // The up event can arrive before the disabled gestures reach the sheet, so veto
            // hiding while the long-press gesture is still in progress.
            value != SheetValue.Hidden || sheetGesturesEnabled
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = confirmSheetValueChange,
    )
    val coroutineScope = rememberCoroutineScope()
    val tokens = MaterialTheme.nuvio
    var displayedKeywords by remember(keywords) { mutableStateOf(keywords) }
    var loading by remember(keywords) {
        mutableStateOf(keywords.isEmpty() && onLoadKeywords != null)
    }
    var mode by remember { mutableStateOf<KeywordSheetMode>(KeywordSheetMode.Keywords) }
    var pickerKind by rememberSaveable {
        mutableStateOf(UnwantedKeywordCategoryKind.INAPPROPRIATE)
    }
    // Folder the picker is currently inside; null means the root level of the selected tab.
    var pickerParentId by rememberSaveable { mutableStateOf<String?>(null) }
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
        } else {
            sheetGesturesEnabled = true
        }
    }
    LaunchedEffect(pickerKind) {
        // Switching tabs should reveal the first category of the selected indicator,
        // starting again from that tab's root level.
        pickerParentId = null
        pickerScrollState.scrollTo(0)
    }
    LaunchedEffect(pickerParentId) {
        pickerScrollState.scrollTo(0)
    }

    /** Back from the picker: leave the current folder, or the picker itself at the root level. */
    fun backFromPicker() {
        val currentParentId = pickerParentId
        if (currentParentId == null) {
            mode = KeywordSheetMode.Keywords
            return
        }
        pickerParentId = unwantedActions?.categories
            ?.let { flattenUnwantedKeywordCategories(it) }
            ?.firstOrNull { it.id == currentParentId }
            ?.parentId
    }

    PlatformBackHandler(enabled = mode != KeywordSheetMode.Keywords) {
        when (val current = mode) {
            is KeywordSheetMode.PickCategory -> backFromPicker()
            is KeywordSheetMode.CreateCategory -> mode = KeywordSheetMode.PickCategory(current.keyword)
            KeywordSheetMode.Keywords -> Unit
        }
    }
    val dismiss: () -> Unit = {
        coroutineScope.launch {
            dismissNuvioBottomSheet(sheetState = sheetState, onDismiss = onDismiss)
        }
    }

    fun openKeywordPicker(keyword: String, fromPointerPress: Boolean) {
        val actions = unwantedActions ?: return
        when {
            normalizeUnwantedKeyword(keyword) in actions.configuredKeywords ->
                NuvioToastController.show(duplicateMessage)
            actions.configuredKeywords.size >= MaxUnwantedKeywords ->
                NuvioToastController.show(limitMessage)
            else -> {
                if (fromPointerPress) {
                    sheetGesturesEnabled = false
                }
                pickerParentId = null
                mode = KeywordSheetMode.PickCategory(keyword)
            }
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
        gesturesEnabled = sheetGesturesEnabled,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            if (!sheetGesturesEnabled && event.changes.none { it.pressed }) {
                                sheetGesturesEnabled = true
                            }
                        }
                    }
                }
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
                is KeywordSheetMode.PickCategory -> KeywordSheetCategoryPickerContent(
                    keyword = current.keyword,
                    categories = unwantedActions?.categories.orEmpty(),
                    selectedKind = pickerKind,
                    onKindSelected = { pickerKind = it },
                    currentParentId = pickerParentId,
                    onOpenCategory = { pickerParentId = it },
                    onBack = ::backFromPicker,
                    onSelect = { category -> addKeywordToCategory(category, current.keyword) },
                    onCreateCategory = {
                        mode = KeywordSheetMode.CreateCategory(current.keyword)
                    },
                    onCreateSubcategory = { parentId ->
                        mode = KeywordSheetMode.CreateCategory(current.keyword, parentId)
                    },
                    scrollState = pickerScrollState,
                )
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
                                actions = actions,
                                initialKind = pickerKind,
                                parentId = current.parentId,
                                parentPath = current.parentId?.let { parentId ->
                                    flattenUnwantedKeywordCategories(actions.categories)
                                        .firstOrNull { it.id == parentId }
                                        ?.displayPath
                                },
                                onBack = {
                                    mode = KeywordSheetMode.PickCategory(current.keyword)
                                },
                                onCreated = { newCategoryId ->
                                    // Land inside the new category with the keyword still pending:
                                    // "Add to <folder>" is right there to attach it, and
                                    // "New subcategory" can keep chaining level by level.
                                    pickerParentId = newCategoryId
                                    mode = KeywordSheetMode.PickCategory(current.keyword)
                                },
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
    onKeywordLongPress: (String, Boolean) -> Unit,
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
                        { fromPointerPress -> onKeywordLongPress(keyword, fromPointerPress) }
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
    selectedKind: UnwantedKeywordCategoryKind,
    onKindSelected: (UnwantedKeywordCategoryKind) -> Unit,
    onBack: () -> Unit,
    onSelect: (UnwantedKeywordCategory) -> Unit,
    onCreateCategory: () -> Unit,
    onCreateSubcategory: (parentId: String) -> Unit,
    currentParentId: String?,
    onOpenCategory: (categoryId: String) -> Unit,
    scrollState: ScrollState,
) {
    val tokens = MaterialTheme.nuvio
    val allFlatNodes = remember(categories) { flattenUnwantedKeywordCategories(categories) }
    val totalNodeCount = allFlatNodes.size
    val canCreateCategory = categories.size < MaxUnwantedKeywordCategories &&
        totalNodeCount < MaxUnwantedKeywordNodes
    // A parent that no longer exists (edited while the sheet was open) falls back to the root level.
    val currentNode = allFlatNodes.firstOrNull { it.id == currentParentId }
    val levelNodes = allFlatNodes.filter {
        it.parentId == currentNode?.id && it.rootKind == selectedKind
    }
    val generalLabel = stringResource(
        Res.string.settings_meta_unwanted_keyword_categories_general,
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        KeywordSheetHeader(
            title = stringResource(Res.string.details_keywords_add_to_category, keyword),
            onBack = onBack,
        )
        if (currentNode != null) {
            Text(
                text = currentNode.displayPath.ifBlank { generalLabel },
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
                modifier = Modifier.padding(start = 40.dp, top = 2.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        UnwantedKeywordCategoryTabs(
            selectedKind = selectedKind,
            onKindSelected = onKindSelected,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(scrollState)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (currentNode == null && levelNodes.isEmpty()) {
                Text(
                    text = stringResource(
                        Res.string.settings_meta_unwanted_keyword_categories_empty_group,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                )
            } else {
                if (currentNode != null) {
                    CategoryPickerRow(
                        title = stringResource(
                            Res.string.details_keywords_add_to_current_category,
                            currentNode.displayPath.ifBlank { generalLabel },
                        ),
                        subtitle = stringResource(
                            Res.string.settings_meta_unwanted_keyword_category_keywords,
                            currentNode.category.keywords.size,
                        ),
                        onClick = { onSelect(currentNode.category) },
                    )
                }
                levelNodes.forEach { node ->
                    // Every category is a folder: tapping it opens its level, where "Add to …"
                    // places the keyword and "New subcategory" can create beneath it — including
                    // when the category is currently a leaf.
                    CategoryPickerRow(
                        title = node.name.ifBlank { generalLabel },
                        subtitle = stringResource(
                            Res.string.settings_meta_unwanted_keyword_category_keywords,
                            node.category.keywords.size,
                        ),
                        showChevron = true,
                        onClick = { onOpenCategory(node.id) },
                    )
                }
            }
            if (currentNode == null) {
                if (canCreateCategory) {
                    CategoryPickerRow(
                        title = stringResource(
                            Res.string.settings_meta_unwanted_keyword_category_create,
                        ),
                        subtitle = null,
                        onClick = onCreateCategory,
                    )
                }
            } else if (
                currentNode.depth < MaxUnwantedKeywordCategoryDepth &&
                totalNodeCount < MaxUnwantedKeywordNodes
            ) {
                CategoryPickerRow(
                    title = stringResource(
                        Res.string.settings_meta_unwanted_keyword_subcategory_create,
                    ),
                    subtitle = null,
                    onClick = { onCreateSubcategory(currentNode.id) },
                )
            }
        }
    }
}

@Composable
private fun CategoryPickerRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    showChevron: Boolean = false,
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
            modifier = Modifier.padding(
                start = 12.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = 10.dp,
            ),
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
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textMuted,
                    )
                }
            }
            Icon(
                imageVector = if (showChevron) {
                    Icons.Rounded.ChevronRight
                } else {
                    Icons.Rounded.Add
                },
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun KeywordSheetCreateCategoryContent(
    actions: UnwantedKeywordSheetActions,
    initialKind: UnwantedKeywordCategoryKind,
    parentId: String? = null,
    parentPath: String? = null,
    onBack: () -> Unit,
    onCreated: (newCategoryId: String) -> Unit,
) {
    var name by rememberSaveable(parentId) { mutableStateOf("") }
    var kind by rememberSaveable(parentId) { mutableStateOf(initialKind) }
    val trimmedName = name.trim()
    val duplicate = trimmedName.isNotEmpty() &&
        !actions.isCategoryNameAvailable(trimmedName, kind, parentId)
    val createFailedMessage = stringResource(
        Res.string.settings_meta_unwanted_keyword_category_create_failed,
    )

    KeywordSheetHeader(
        title = stringResource(
            if (parentId == null) {
                Res.string.settings_meta_unwanted_keyword_category_create
            } else {
                Res.string.settings_meta_unwanted_keyword_subcategory_create
            },
        ),
        onBack = onBack,
    )
    if (parentId != null && !parentPath.isNullOrBlank()) {
        Text(
            text = stringResource(
                Res.string.settings_meta_unwanted_keyword_subcategory_inside,
                parentPath,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.nuvio.colors.textMuted,
        )
    }
    UnwantedKeywordCategoryForm(
        name = name,
        onNameChange = { name = it },
        kind = kind,
        onKindChange = { kind = it },
        isDuplicateName = duplicate,
        showKind = parentId == null,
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
                val newCategoryId = actions.onCreateCategory(
                    trimmedName,
                    kind,
                    parentId,
                )
                if (newCategoryId != null) {
                    onCreated(newCategoryId)
                } else {
                    // A rejection (node cap, stale parent, name race) must not look like a dead
                    // button: say what happened and keep the form open so the input is not lost.
                    NuvioToastController.show(createFailedMessage)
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
    onLongClick: ((fromPointerPress: Boolean) -> Unit)?,
) {
    val tokens = MaterialTheme.nuvio
    val addLabel = stringResource(
        Res.string.details_keywords_add_to_category_action,
        keyword,
    )
    val addedDescription = stringResource(Res.string.details_keywords_added)
    val chipContent: @Composable () -> Unit = {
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
    if (onLongClick == null) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = tokens.colors.overlaySelected,
            contentColor = tokens.colors.textPrimary,
            border = BorderStroke(tokens.borders.thin, tokens.colors.borderStrong),
            content = chipContent,
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                else -> Unit
            }
        }
    }
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                role = Role.Button,
                onLongClickLabel = addLabel,
                onLongClick = {
                    // Accessibility services invoke the action directly, without a pointer press;
                    // only real presses need the sheet gesture guard.
                    onLongClick(pressed)
                },
                onClick = {},
            )
            .semantics { contentDescription = addLabel },
        shape = RoundedCornerShape(8.dp),
        color = tokens.colors.overlaySelected,
        contentColor = tokens.colors.textPrimary,
        border = BorderStroke(tokens.borders.thin, tokens.colors.borderStrong),
        content = chipContent,
    )
}
