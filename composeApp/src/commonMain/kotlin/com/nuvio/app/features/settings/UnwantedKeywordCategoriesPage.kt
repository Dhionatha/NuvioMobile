package com.nuvio.app.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Menu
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
import com.nuvio.app.features.details.FlatUnwantedKeywordCategory
import com.nuvio.app.features.details.MaxUnwantedKeywordCategories
import com.nuvio.app.features.details.MaxUnwantedKeywordCategoryDepth
import com.nuvio.app.features.details.MaxUnwantedKeywordCategoryNameLength
import com.nuvio.app.features.details.MaxUnwantedKeywordNodes
import com.nuvio.app.features.details.MaxUnwantedKeywords
import com.nuvio.app.features.details.MetaScreenSettingsRepository
import com.nuvio.app.features.details.MetaScreenSettingsUiState
import com.nuvio.app.features.details.UnwantedKeywordCategory
import com.nuvio.app.features.details.UnwantedKeywordCategoryKind
import com.nuvio.app.features.details.UnwantedKeywordDragTarget
import com.nuvio.app.features.details.UnwantedKeywordsScope
import com.nuvio.app.features.details.countUnwantedKeywordNodes
import com.nuvio.app.features.details.findUnwantedKeywordCategory
import com.nuvio.app.features.details.findUnwantedKeywordCategoryParentId
import com.nuvio.app.features.details.flattenUnwantedKeywordCategories
import com.nuvio.app.features.details.resolveUnwantedKeywordDragTarget
import com.nuvio.app.features.details.unwantedKeywordSubtreeIds
import com.nuvio.app.features.details.components.UnwantedKeywordCategoryForm
import com.nuvio.app.features.details.components.UnwantedKeywordCategoryTabs
import com.nuvio.app.features.details.components.kindLabelResource
import com.nuvio.app.features.details.filterKeywordSuggestions
import com.nuvio.app.features.details.normalizeUnwantedKeyword
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_cancel
import nuvio.composeapp.generated.resources.action_reorder
import nuvio.composeapp.generated.resources.action_delete
import nuvio.composeapp.generated.resources.action_save
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_add
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_description
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_categories_empty_group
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
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_add_subcategory
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_move_rejected
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_subcategory_create
import nuvio.composeapp.generated.resources.settings_meta_unwanted_keyword_category_name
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
import kotlin.math.roundToInt

private const val KeywordSuggestionMinChars = 2
private const val KeywordSuggestionDebounceMillis = 350L
private val KeywordCategoryIndentStep = 16.dp
private val KeywordCategoryDepthStep = 24.dp

/** Vertical span of a category node row in root coordinates, used to resolve drag slots. */
private data class CategoryNodeRowBounds(val top: Float, val bottom: Float)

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
        var creatingCategoryKind by rememberSaveable {
            mutableStateOf<UnwantedKeywordCategoryKind?>(null)
        }
        var editingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
        var deletingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
        var selectedKind by rememberSaveable {
            mutableStateOf(UnwantedKeywordCategoryKind.INAPPROPRIATE)
        }
        var creatingSubcategoryParentId by rememberSaveable { mutableStateOf<String?>(null) }
        var draggedCategoryId by remember { mutableStateOf<String?>(null) }
        var dragOffset by remember { mutableStateOf(Offset.Zero) }
        var dragTarget by remember { mutableStateOf<UnwantedKeywordDragTarget?>(null) }
        val nodeRowBounds = remember { mutableStateMapOf<String, CategoryNodeRowBounds>() }
        val density = LocalDensity.current
        val moveRejectedMessage = stringResource(
            Res.string.settings_meta_unwanted_keyword_category_move_rejected,
        )
        val categories = uiState.unwantedKeywordCategories
        val totalNodeCount = remember(categories) { countUnwantedKeywordNodes(categories) }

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

        Spacer(modifier = Modifier.height(16.dp))
        UnwantedKeywordCategoryTabs(
            selectedKind = selectedKind,
            onKindSelected = { selectedKind = it },
            modifier = Modifier.fillMaxWidth(),
        )

        val kindCategories = categories.filter { it.kind == selectedKind }
        val kindFlatNodes = remember(kindCategories) {
            flattenUnwantedKeywordCategories(kindCategories)
        }
        val kindOrderById = remember(kindFlatNodes) {
            kindFlatNodes.associate { it.id to it.order }
        }
        val kindGroups = remember(kindCategories) {
            kindCategories.map { root -> flattenUnwantedKeywordCategories(listOf(root)) }
        }
        val draggedSubtreeIds = remember(draggedCategoryId, kindFlatNodes) {
            val draggedId = draggedCategoryId
            if (draggedId == null) {
                emptySet()
            } else {
                kindFlatNodes.firstOrNull { it.id == draggedId }
                    ?.let { unwantedKeywordSubtreeIds(it.category) }
                    .orEmpty()
            }
        }
        val draggedStartIndex = kindFlatNodes.indexOfFirst { it.id == draggedCategoryId }

        fun updateDragTarget() {
            val draggedId = draggedCategoryId ?: return
            val draggedTop = nodeRowBounds[draggedId]?.top ?: return
            val subtreeHeight = kindFlatNodes
                .filter { it.id in draggedSubtreeIds }
                .sumOf { node ->
                    val bounds = nodeRowBounds[node.id] ?: return@sumOf 0.0
                    (bounds.bottom - bounds.top).toDouble()
                }
                .toFloat()
            if (subtreeHeight <= 0f) return
            val centerY = draggedTop + dragOffset.y + subtreeHeight / 2f
            val remaining = kindFlatNodes.filter { it.id !in draggedSubtreeIds }
            val foundSlot = remaining.indexOfFirst { node ->
                val bounds = nodeRowBounds[node.id]
                bounds != null && (bounds.top + bounds.bottom) / 2f > centerY
            }
            val slot = if (foundSlot < 0) remaining.size else foundSlot
            val baseDepth = remaining.getOrNull(slot)?.depth
                ?: remaining.lastOrNull()?.depth
                ?: 1
            val depthDelta = (dragOffset.x / with(density) { KeywordCategoryDepthStep.toPx() })
                .roundToInt()
            dragTarget = resolveUnwantedKeywordDragTarget(
                flat = kindFlatNodes,
                draggedId = draggedId,
                slotIndex = slot,
                desiredDepth = baseDepth + depthDelta,
            )
        }

        fun resetDrag() {
            draggedCategoryId = null
            dragOffset = Offset.Zero
            dragTarget = null
        }

        fun commitDrag() {
            val draggedId = draggedCategoryId
            val target = dragTarget
            resetDrag()
            if (draggedId == null || target == null) return
            if (
                !MetaScreenSettingsRepository.moveUnwantedKeywordCategory(
                    draggedId,
                    target.parentId,
                    target.siblingIndex,
                )
            ) {
                NuvioToastController.show(moveRejectedMessage)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        SettingsSection(
            title = stringResource(selectedKind.kindLabelResource),
            isTablet = isTablet,
            subtitle = stringResource(
                Res.string.settings_meta_unwanted_keyword_categories_summary,
                kindCategories.size,
                kindCategories.sumOf { it.allKeywords.size },
            ),
            actions = {
                if (
                    categories.size < MaxUnwantedKeywordCategories &&
                    totalNodeCount < MaxUnwantedKeywordNodes
                ) {
                    NuvioActionLabel(
                        text = stringResource(
                            Res.string.settings_meta_unwanted_keyword_categories_add,
                        ),
                        onClick = { creatingCategoryKind = selectedKind },
                    )
                }
            },
        ) {
            if (kindCategories.isEmpty()) {
                SettingsGroup(isTablet = isTablet) {
                    Text(
                        text = stringResource(
                            Res.string.settings_meta_unwanted_keyword_categories_empty_group,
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
                kindGroups.forEachIndexed { groupIndex, groupNodes ->
                    if (groupIndex > 0) {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    SettingsGroup(isTablet = isTablet) {
                        groupNodes.forEachIndexed { nodeIndex, node ->
                            val isInDraggedSubtree =
                                draggedCategoryId != null && node.id in draggedSubtreeIds
                            val globalOrder = kindOrderById[node.id] ?: node.order
                            val remainingIndex = if (draggedStartIndex < 0) {
                                globalOrder
                            } else if (globalOrder < draggedStartIndex) {
                                globalOrder
                            } else {
                                globalOrder - draggedSubtreeIds.size
                            }
                            val target = dragTarget
                            if (
                                target != null && !isInDraggedSubtree &&
                                remainingIndex == target.slotIndex
                            ) {
                                UnwantedKeywordDragIndicator(
                                    depth = target.depth,
                                    isTablet = isTablet,
                                )
                            }
                            if (nodeIndex > 0) {
                                HorizontalDivider(
                                    thickness = MaterialTheme.nuvio.borders.hairline,
                                    color = MaterialTheme.nuvio.colors.borderSubtle,
                                )
                            }
                            UnwantedKeywordCategoryNodeBlock(
                                isTablet = isTablet,
                                node = node,
                                allKeywords = uiState.unwantedKeywords,
                                isDragged = isInDraggedSubtree,
                                dragOffset = dragOffset,
                                showAddSubcategory = node.depth < MaxUnwantedKeywordCategoryDepth &&
                                    totalNodeCount < MaxUnwantedKeywordNodes,
                                onBoundsChanged = { bounds ->
                                    if (bounds != null) {
                                        nodeRowBounds[node.id] = bounds
                                    } else {
                                        nodeRowBounds.remove(node.id)
                                    }
                                },
                                onEdit = { editingCategoryId = node.id },
                                onDelete = { deletingCategoryId = node.id },
                                onAddSubcategory = { creatingSubcategoryParentId = node.id },
                                onDragStart = {
                                    draggedCategoryId = node.id
                                    dragOffset = Offset.Zero
                                    dragTarget = null
                                    updateDragTarget()
                                },
                                onDrag = { dragAmount ->
                                    dragOffset += dragAmount
                                    updateDragTarget()
                                },
                                onDragEnd = ::commitDrag,
                                onDragCancel = ::resetDrag,
                            )
                        }
                    }
                }
                val target = dragTarget
                if (
                    target != null &&
                    target.slotIndex == kindFlatNodes.size - draggedSubtreeIds.size
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    UnwantedKeywordDragIndicator(depth = target.depth, isTablet = isTablet)
                }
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

        val creatingKind = creatingCategoryKind
        if (creatingKind != null) {
            UnwantedKeywordCategoryEditorDialog(
                initial = null,
                initialKind = creatingKind,
                onDismiss = { creatingCategoryKind = null },
                onConfirm = { name, kind ->
                    if (MetaScreenSettingsRepository.addUnwantedKeywordCategory(name, kind)) {
                        selectedKind = kind
                    }
                    creatingCategoryKind = null
                },
            )
        }

        val creatingSubcategoryParent = creatingSubcategoryParentId?.let { parentId ->
            findUnwantedKeywordCategory(categories, parentId)
        }
        if (creatingSubcategoryParent != null) {
            UnwantedKeywordCategoryEditorDialog(
                initial = null,
                initialKind = creatingSubcategoryParent.kind,
                parentId = creatingSubcategoryParent.id,
                onDismiss = { creatingSubcategoryParentId = null },
                onConfirm = { name, kind ->
                    MetaScreenSettingsRepository.addUnwantedKeywordCategory(
                        name,
                        kind,
                        parentId = creatingSubcategoryParent.id,
                    )
                    creatingSubcategoryParentId = null
                },
            )
        }

        val editing = editingCategoryId?.let { id -> findUnwantedKeywordCategory(categories, id) }
        if (editing != null) {
            val editingParentId = findUnwantedKeywordCategoryParentId(categories, editing.id)
            UnwantedKeywordCategoryEditorDialog(
                initial = editing,
                parentId = editingParentId,
                onDismiss = { editingCategoryId = null },
                onConfirm = { name, kind ->
                    if (
                        MetaScreenSettingsRepository.editUnwantedKeywordCategory(
                            editing.id,
                            name,
                            kind,
                        )
                    ) {
                        selectedKind = if (editingParentId == null) kind else editing.kind
                    }
                    editingCategoryId = null
                },
            )
        }

        val deleting = deletingCategoryId?.let { id -> findUnwantedKeywordCategory(categories, id) }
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

@Composable
private fun UnwantedKeywordDragIndicator(depth: Int, isTablet: Boolean) {
    val tokens = MaterialTheme.nuvio
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = (if (isTablet) 20.dp else 16.dp) + KeywordCategoryIndentStep * (depth - 1),
                end = if (isTablet) 20.dp else 16.dp,
                top = 6.dp,
                bottom = 6.dp,
            )
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(tokens.colors.borderFocus),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnwantedKeywordCategoryNodeBlock(
    isTablet: Boolean,
    node: FlatUnwantedKeywordCategory,
    allKeywords: List<String>,
    isDragged: Boolean,
    dragOffset: Offset,
    showAddSubcategory: Boolean,
    onBoundsChanged: (CategoryNodeRowBounds?) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddSubcategory: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val category = node.category
    val hapticFeedback = LocalHapticFeedback.current
    val reorderDescription = stringResource(Res.string.action_reorder)
    val displayName = category.name.ifBlank {
        stringResource(Res.string.settings_meta_unwanted_keyword_categories_general)
    }
    val baseHorizontalPadding = if (isTablet) 20.dp else 16.dp
    val nodeIndent = KeywordCategoryIndentStep * (node.depth - 1)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                // Rows in the dragged subtree move with the finger; keep their resting bounds.
                if (!isDragged) {
                    val top = coordinates.positionInRoot().y
                    onBoundsChanged(CategoryNodeRowBounds(top, top + coordinates.size.height))
                }
            }
            .then(
                if (isDragged) {
                    Modifier
                        .zIndex(1f)
                        .offset {
                            IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt())
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = baseHorizontalPadding + nodeIndent,
                    end = if (isTablet) 8.dp else 4.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .semantics {
                        contentDescription = reorderDescription
                        role = Role.Button
                    }
                    .pointerInput(node.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDragStart()
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                onDrag(amount)
                            },
                            onDragEnd = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDragEnd()
                            },
                            onDragCancel = onDragCancel,
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = null,
                    tint = tokens.colors.textMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = displayName,
                modifier = Modifier.weight(1f),
                style = if (node.depth == 1) {
                    MaterialTheme.typography.bodyLarge
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = tokens.colors.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showAddSubcategory) {
                NuvioIconActionButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(
                        Res.string.settings_meta_unwanted_keyword_category_add_subcategory,
                    ),
                    tint = tokens.colors.textMuted,
                    onClick = onAddSubcategory,
                )
            }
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = baseHorizontalPadding + nodeIndent,
                    end = baseHorizontalPadding,
                    top = 4.dp,
                    bottom = 14.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(
                    Res.string.settings_meta_unwanted_keyword_category_keywords,
                    category.keywords.size,
                ),
                style = if (node.depth == 1) {
                    MaterialTheme.typography.bodyLarge
                } else {
                    MaterialTheme.typography.bodyMedium
                },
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
    initialKind: UnwantedKeywordCategoryKind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
    parentId: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, kind: UnwantedKeywordCategoryKind) -> Unit,
) {
    var name by rememberSaveable(initial?.id, parentId) { mutableStateOf(initial?.name.orEmpty()) }
    var kind by rememberSaveable(initial?.id, parentId) {
        mutableStateOf(initial?.kind ?: initialKind)
    }
    val duplicate = name.isNotBlank() &&
        !MetaScreenSettingsRepository.isUnwantedKeywordCategoryNameAvailable(
            name,
            kind,
            excludingId = initial?.id,
            parentId = parentId,
        )
    val trimmedName = name.trim()

    DialogSurface(
        onDismissRequest = onDismiss,
        title = stringResource(
            when {
                initial == null && parentId != null ->
                    Res.string.settings_meta_unwanted_keyword_subcategory_create
                initial == null -> Res.string.settings_meta_unwanted_keyword_category_create
                else -> Res.string.settings_meta_unwanted_keyword_category_edit_title
            },
        ),
    ) {
        UnwantedKeywordCategoryForm(
            name = name,
            onNameChange = { name = it },
            kind = kind,
            onKindChange = { kind = it },
            isDuplicateName = duplicate,
            showKind = parentId == null,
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
            category.allKeywords.size,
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

