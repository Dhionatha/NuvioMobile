package com.nuvio.app.features.details

/**
 * What a matching keyword category does to the Parents Guide content indicator.
 *
 * [INAPPROPRIATE] wins over [POSSIBLE] when more than one category matches, so a confirmed match
 * is never hidden by a softer one.
 */
enum class UnwantedKeywordCategoryKind(val storageId: String) {
    INAPPROPRIATE("inappropriate"),
    POSSIBLE("possible"),
    ;

    /** Indicator state written when a keyword from this category matches a title. */
    val indicator: ParentsGuideCompatibility
        get() = when (this) {
            INAPPROPRIATE -> ParentsGuideCompatibility.IDENTIFIED
            POSSIBLE -> ParentsGuideCompatibility.POSSIBLE
        }

    /** Lower values are stronger and take precedence when several categories match. */
    val matchPriority: Int
        get() = when (this) {
            INAPPROPRIATE -> 0
            POSSIBLE -> 1
        }

    companion object {
        /** Returns the matching kind, or `null` for a blank or unknown value. */
        fun parse(raw: String?): UnwantedKeywordCategoryKind? =
            entries.firstOrNull { it.storageId == raw?.trim()?.lowercase() }

        fun fromStorageId(raw: String?): UnwantedKeywordCategoryKind = parse(raw) ?: INAPPROPRIATE
    }
}

/**
 * A named group of unwanted keywords with the indicator state its matches should produce.
 *
 * [name] keeps the spelling the user typed. The migrated default category has a blank name and is
 * rendered with a localized "General" label by the UI.
 */
data class UnwantedKeywordCategory(
    val id: String,
    val name: String = "",
    val kind: UnwantedKeywordCategoryKind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
    val keywords: List<String> = emptyList(),
    /**
     * Nested subcategories. A node may hold keywords of its own and children at the same time;
     * children always inherit [kind] from the root (normalization enforces this).
     */
    val children: List<UnwantedKeywordCategory> = emptyList(),
) {
    /** Normalized form of this node's own keywords only. */
    val normalizedKeywords: List<String>
        get() = keywords
            .map(::normalizeUnwantedKeyword)
            .filter { it.isNotEmpty() }
            .distinct()

    /** Own keywords followed by every descendant's, in depth-first order. */
    val allKeywords: List<String>
        get() = keywords + children.flatMap { it.allKeywords }

    /** Normalized form of [allKeywords]. */
    val allNormalizedKeywords: List<String>
        get() = allKeywords
            .map(::normalizeUnwantedKeyword)
            .filter { it.isNotEmpty() }
            .distinct()

    /** Height of this subtree: a leaf is 1, each nesting level adds one. */
    val subtreeHeight: Int
        get() = 1 + (children.maxOfOrNull { it.subtreeHeight } ?: 0)

    companion object {
        const val DefaultId = "default"

        /** Category created when a flat keyword list is migrated. */
        fun default(keywords: List<String> = emptyList()): UnwantedKeywordCategory =
            UnwantedKeywordCategory(
                id = DefaultId,
                name = "",
                kind = UnwantedKeywordCategoryKind.INAPPROPRIATE,
                keywords = normalizeUnwantedKeywordList(keywords),
            )
    }
}

/**
 * User-configured keyword filter for the Parents Guide content indicator.
 *
 * Keywords are grouped into categories; each category chooses whether a match stores
 * [ParentsGuideCompatibility.IDENTIFIED] or [ParentsGuideCompatibility.POSSIBLE]. Matching and
 * fingerprinting always work on the normalized form, so changing only the case or punctuation of
 * an entry does not invalidate the checks already recorded for it. Category names are display-only
 * and deliberately excluded from the fingerprint: renaming a category does not change what matches.
 */
data class UnwantedKeywordsSettings(
    val enabled: Boolean = false,
    val categories: List<UnwantedKeywordCategory> = emptyList(),
    val checkMdbList: Boolean = false,
) {
    /** Flattened keyword list (own keywords of every node), for callers that only need spellings. */
    val keywords: List<String>
        get() = categories.flatMap { it.allKeywords }

    val normalizedKeywords: List<String>
        get() = categories
            .flatMap { it.allNormalizedKeywords }
            .distinct()

    val fingerprint: String
        get() = buildString {
            append(if (enabled) "on" else "off")
            append("|mdblist=")
            append(if (checkMdbList) "on" else "off")
            append("|keywords=")
            append(normalizedKeywords.sorted().joinToString(KeywordFingerprintSeparator))
            append("|categories=")
            categories.allUnwantedKeywordNodes().sortedBy { it.id }.forEach { category ->
                append(category.id)
                append(':')
                append(category.kind.storageId)
                append('=')
                append(category.normalizedKeywords.sorted().joinToString(KeywordFingerprintSeparator))
                append(';')
            }
        }

    companion object {
        val Default = UnwantedKeywordsSettings()
    }
}

/** A configured keyword that matched the provider keywords of one title. */
data class UnwantedKeywordMatch(
    val keyword: String,
    val categoryId: String,
    val categoryName: String,
    val kind: UnwantedKeywordCategoryKind,
)

/**
 * Where the user's unwanted-keyword list is stored.
 *
 * The scope itself is device-wide, like the Parents Guide indicator scope, while the two keyword
 * payloads are independent: switching scopes never copies or deletes the other list.
 */
enum class UnwantedKeywordsScope(val storageId: String) {
    /** One shared list for every profile on the device. */
    GLOBAL("global"),

    /** Each profile keeps its own list. */
    PROFILE("profile"),
    ;

    companion object {
        val Default = PROFILE

        /** Returns the matching scope, or `null` for a blank or unknown value. */
        fun parse(raw: String?): UnwantedKeywordsScope? =
            entries.firstOrNull { it.storageId == raw?.trim()?.lowercase() }

        fun fromStorageId(raw: String?): UnwantedKeywordsScope = parse(raw) ?: Default

        fun persist(scope: UnwantedKeywordsScope): String = scope.storageId
    }
}

private const val KeywordFingerprintSeparator = "\u001F"
internal const val MaxUnwantedKeywords = 200
internal const val MaxUnwantedKeywordLength = 80
internal const val MaxUnwantedKeywordCategories = 20
internal const val MaxUnwantedKeywordNodes = 100
internal const val MaxUnwantedKeywordCategoryDepth = 4
internal const val MaxUnwantedKeywordCategoryNameLength = 40

/**
 * Normalizes a keyword (or a keyword from a provider) for full-phrase matching.
 *
 * Letters and digits are lowercased and kept; every other character becomes a word separator.
 * This makes `Sci-Fi`, `sci fi` and `SCI_FI` equivalent while keeping `nonviolence` distinct from
 * `violence`.
 */
internal fun normalizeUnwantedKeyword(value: String): String {
    val builder = StringBuilder(value.length)
    var pendingSeparator = false
    value.forEach { char ->
        if (char.isLetterOrDigit()) {
            if (pendingSeparator && builder.isNotEmpty()) builder.append(' ')
            builder.append(char.lowercaseChar())
            pendingSeparator = false
        } else {
            pendingSeparator = true
        }
    }
    return builder.toString()
}

/** Trims, collapses whitespace and bounds a keyword entry while keeping the user's spelling. */
internal fun normalizeUnwantedKeywordEntry(value: String): String =
    value.trim()
        .replace(Regex("\\s+"), " ")
        .take(MaxUnwantedKeywordLength)

/**
 * Cleans a user-supplied keyword list: trims, collapses whitespace, drops blanks and removes
 * duplicates while preserving the first spelling and order. The result is bounded so a synced
 * settings payload cannot grow without limit.
 */
internal fun normalizeUnwantedKeywordList(values: List<String>): List<String> {
    val seen = mutableSetOf<String>()
    val result = mutableListOf<String>()
    values.forEach { raw ->
        val display = normalizeUnwantedKeywordEntry(raw)
        val normalized = normalizeUnwantedKeyword(display)
        if (normalized.isEmpty()) return@forEach
        if (seen.add(normalized)) result += display
        if (result.size >= MaxUnwantedKeywords) return result
    }
    return result
}

/** Trims, collapses whitespace and bounds a category name while keeping the user's spelling. */
internal fun normalizeUnwantedKeywordCategoryName(value: String): String =
    value.trim()
        .replace(Regex("\\s+"), " ")
        .take(MaxUnwantedKeywordCategoryNameLength)

/**
 * Cleans a category tree and enforces every limit in one place: root count, total node count,
 * nesting depth, unique ids anywhere in the tree, unique normalized keywords across the whole
 * tree and the global keyword cap. Children always inherit their root's kind. The first spelling
 * and order win; nodes past a limit drop out with their subtree.
 */
internal fun normalizeUnwantedKeywordCategories(
    categories: List<UnwantedKeywordCategory>,
): List<UnwantedKeywordCategory> {
    val seenIds = mutableSetOf<String>()
    val seenKeywords = mutableSetOf<String>()
    var totalKeywords = 0
    var totalNodes = 0

    fun normalizeNode(
        category: UnwantedKeywordCategory,
        parentKind: UnwantedKeywordCategoryKind?,
        depth: Int,
    ): UnwantedKeywordCategory? {
        if (depth > MaxUnwantedKeywordCategoryDepth) return null
        if (totalNodes >= MaxUnwantedKeywordNodes) return null
        val id = category.id.trim()
        if (id.isEmpty() || !seenIds.add(id)) return null
        totalNodes += 1
        val kind = parentKind ?: category.kind
        val keywords = mutableListOf<String>()
        category.keywords.forEach { raw ->
            if (totalKeywords >= MaxUnwantedKeywords) return@forEach
            val display = normalizeUnwantedKeywordEntry(raw)
            val normalized = normalizeUnwantedKeyword(display)
            if (normalized.isEmpty()) return@forEach
            if (seenKeywords.add(normalized)) {
                keywords += display
                totalKeywords += 1
            }
        }
        val children = category.children.mapNotNull { child ->
            normalizeNode(child, kind, depth + 1)
        }
        return UnwantedKeywordCategory(
            id = id,
            name = normalizeUnwantedKeywordCategoryName(category.name),
            kind = kind,
            keywords = keywords,
            children = children,
        )
    }

    val result = mutableListOf<UnwantedKeywordCategory>()
    categories.forEach { category ->
        if (result.size >= MaxUnwantedKeywordCategories) return@forEach
        normalizeNode(category, parentKind = null, depth = 1)?.let { result += it }
    }
    return result
}

/** Every node of the tree in depth-first order (a node before its children). */
internal fun List<UnwantedKeywordCategory>.allUnwantedKeywordNodes(): List<UnwantedKeywordCategory> =
    flatMap { category -> listOf(category) + category.children.allUnwantedKeywordNodes() }

/** Total number of nodes (roots plus every descendant) in the tree. */
internal fun countUnwantedKeywordNodes(
    categories: List<UnwantedKeywordCategory>,
): Int = categories.allUnwantedKeywordNodes().size

/** Finds a node by id anywhere in the tree, or `null` when it is not there. */
internal fun findUnwantedKeywordCategory(
    categories: List<UnwantedKeywordCategory>,
    categoryId: String,
): UnwantedKeywordCategory? = categories.allUnwantedKeywordNodes().firstOrNull { it.id == categoryId }

/** The id of the parent of [categoryId], or `null` for a root (or a missing node). */
internal fun findUnwantedKeywordCategoryParentId(
    categories: List<UnwantedKeywordCategory>,
    categoryId: String,
): String? = flattenUnwantedKeywordCategories(categories)
    .firstOrNull { it.id == categoryId }
    ?.parentId

/** 1-based depth of a node (roots are 1), or `null` when the node is missing. */
internal fun findUnwantedKeywordCategoryDepth(
    categories: List<UnwantedKeywordCategory>,
    categoryId: String,
): Int? = flattenUnwantedKeywordCategories(categories)
    .firstOrNull { it.id == categoryId }
    ?.depth

/** Ids of a node and every descendant. */
internal fun unwantedKeywordSubtreeIds(category: UnwantedKeywordCategory): Set<String> =
    listOf(category).allUnwantedKeywordNodes().map { it.id }.toSet()

/**
 * A node flattened with its place in the tree: [parentId] (`null` for roots), 1-based [depth],
 * the root it belongs to and the names from the root down to this node.
 */
internal data class FlatUnwantedKeywordCategory(
    val category: UnwantedKeywordCategory,
    val parentId: String?,
    val depth: Int,
    val rootId: String,
    val rootKind: UnwantedKeywordCategoryKind,
    val pathNames: List<String>,
    val order: Int,
) {
    val id: String get() = category.id
    val name: String get() = category.name

    /** Root-to-node names joined for display; blank segments (the migrated default) are skipped. */
    val displayPath: String
        get() = pathNames.filter { it.isNotBlank() }.joinToString(" › ")
}

/** Depth-first flattening of the whole forest, keeping parent, depth, root and name path. */
internal fun flattenUnwantedKeywordCategories(
    categories: List<UnwantedKeywordCategory>,
): List<FlatUnwantedKeywordCategory> {
    val result = mutableListOf<FlatUnwantedKeywordCategory>()

    fun visit(
        category: UnwantedKeywordCategory,
        parentId: String?,
        depth: Int,
        rootId: String,
        rootKind: UnwantedKeywordCategoryKind,
        pathNames: List<String>,
    ) {
        val path = pathNames + category.name
        result += FlatUnwantedKeywordCategory(
            category = category,
            parentId = parentId,
            depth = depth,
            rootId = rootId,
            rootKind = rootKind,
            pathNames = path,
            order = result.size,
        )
        category.children.forEach { child ->
            visit(child, category.id, depth + 1, rootId, rootKind, path)
        }
    }

    categories.forEach { root ->
        visit(root, parentId = null, depth = 1, rootId = root.id, rootKind = root.kind, pathNames = emptyList())
    }
    return result
}

/** Where a dragged node would land: sibling [siblingIndex] under [parentId] (`null` = roots). */
internal data class UnwantedKeywordDragTarget(
    val parentId: String?,
    val siblingIndex: Int,
    val depth: Int,
    val slotIndex: Int,
)

/**
 * Resolves a drag of [draggedId] to the closest valid landing spot for the wanted flattened
 * [slotIndex] (position in the list *without* the dragged subtree) and [desiredDepth].
 *
 * Every insertion point of the remaining tree is enumerated and scored by distance to the wanted
 * slot and depth, so the result is always a real `(parent, index)` pair. Points that would break
 * the depth cap or collide with a sibling name are excluded; `null` means there is no legal spot.
 */
internal fun resolveUnwantedKeywordDragTarget(
    flat: List<FlatUnwantedKeywordCategory>,
    draggedId: String,
    slotIndex: Int,
    desiredDepth: Int,
): UnwantedKeywordDragTarget? {
    val draggedIndex = flat.indexOfFirst { it.id == draggedId }
    if (draggedIndex < 0) return null
    val dragged = flat[draggedIndex]
    var subtreeEnd = draggedIndex + 1
    while (subtreeEnd < flat.size && flat[subtreeEnd].depth > dragged.depth) subtreeEnd += 1
    val subtree = flat.subList(draggedIndex, subtreeEnd)
    val remaining = flat.filterIndexed { index, _ -> index < draggedIndex || index >= subtreeEnd }
    val height = (subtree.maxOfOrNull { it.depth } ?: dragged.depth) - dragged.depth + 1
    val maxDepth = MaxUnwantedKeywordCategoryDepth - height + 1
    if (maxDepth < 1) return null
    val wantedDepth = desiredDepth.coerceIn(1, maxDepth)
    val wantedSlot = slotIndex.coerceIn(0, remaining.size)

    // Subtree sizes in the remaining forest, to translate an insertion point to a flat slot.
    val childrenByParent = remaining.groupBy { it.parentId }
    val sizeById = mutableMapOf<String, Int>()
    fun subtreeSize(node: FlatUnwantedKeywordCategory): Int {
        sizeById[node.id]?.let { return it }
        val size = 1 + (childrenByParent[node.id].orEmpty().sumOf(::subtreeSize))
        sizeById[node.id] = size
        return size
    }
    remaining.forEach(::subtreeSize)
    val flatIndexById = remaining.mapIndexed { index, node -> node.id to index }.toMap()
    val roots = childrenByParent[null].orEmpty()
    val draggedName = normalizeUnwantedKeywordCategoryName(dragged.name).lowercase()

    val candidates = mutableListOf<UnwantedKeywordDragTarget>()
    fun consider(parentId: String?, parentDepth: Int, siblingIndex: Int, slot: Int) {
        val depth = parentDepth + 1
        if (depth > maxDepth) return
        val siblings = childrenByParent[parentId].orEmpty()
        if (
            draggedName.isNotEmpty() &&
            siblings.any {
                normalizeUnwantedKeywordCategoryName(it.name).lowercase() == draggedName
            }
        ) {
            return
        }
        candidates += UnwantedKeywordDragTarget(parentId, siblingIndex, depth, slot)
    }

    // Root-level insertion points.
    roots.forEachIndexed { index, root ->
        consider(parentId = null, parentDepth = 0, siblingIndex = index, slot = flatIndexById.getValue(root.id))
    }
    consider(parentId = null, parentDepth = 0, siblingIndex = roots.size, slot = remaining.size)
    // Insertion points under each remaining node.
    remaining.forEach { node ->
        val children = childrenByParent[node.id].orEmpty()
        val nodeFlatIndex = flatIndexById.getValue(node.id)
        var slot = nodeFlatIndex + 1
        children.forEachIndexed { index, _ ->
            consider(parentId = node.id, parentDepth = node.depth, siblingIndex = index, slot = slot)
            slot += sizeById.getValue(children[index].id)
        }
        consider(
            parentId = node.id,
            parentDepth = node.depth,
            siblingIndex = children.size,
            slot = slot,
        )
    }

    return candidates.minWithOrNull(
        compareBy(
            { kotlin.math.abs(it.slotIndex - wantedSlot) },
            { kotlin.math.abs(it.depth - wantedDepth) },
        ),
    )
}

/**
 * Whether two keyword entries are the exact same phrase after normalization.
 *
 * Matching requires full-phrase equality, so `violence` does not match `graphic violence`;
 * the user must configure the exact keyword the provider returns.
 */
internal fun unwantedKeywordPhraseMatches(configured: String, providerKeyword: String): Boolean {
    val needle = normalizeUnwantedKeyword(configured)
    if (needle.isEmpty()) return false
    return normalizeUnwantedKeyword(providerKeyword) == needle
}

/**
 * Returns the strongest configured category and keyword found in [keywords], or `null` when none
 * matches.
 *
 * [UnwantedKeywordCategoryKind.INAPPROPRIATE] wins over [UnwantedKeywordCategoryKind.POSSIBLE];
 * within the same kind the category and keyword order in the settings decide. The configured
 * spelling is returned so it can be shown to the user.
 */
internal fun findMatchingUnwantedKeyword(
    keywords: List<String>,
    categories: List<UnwantedKeywordCategory>,
): UnwantedKeywordMatch? {
    if (keywords.isEmpty() || categories.isEmpty()) return null
    val providerKeywords = keywords
        .map(::normalizeUnwantedKeyword)
        .filter { it.isNotEmpty() }
        .toSet()
    if (providerKeywords.isEmpty()) return null
    return flattenUnwantedKeywordCategories(categories)
        .sortedWith(compareBy({ it.rootKind.matchPriority }, { it.order }))
        .firstNotNullOfOrNull { node ->
            node.category.keywords.firstNotNullOfOrNull { keyword ->
                val normalized = normalizeUnwantedKeyword(keyword)
                if (normalized.isNotEmpty() && normalized in providerKeywords) {
                    UnwantedKeywordMatch(
                        keyword = keyword,
                        categoryId = node.id,
                        categoryName = node.displayPath,
                        kind = node.rootKind,
                    )
                } else {
                    null
                }
            }
        }
}

/**
 * Filters provider keyword suggestions for the settings autocomplete.
 *
 * Suggestions keep the provider's relevance order, are trimmed and whitespace-collapsed and skip
 * keywords the user already configured (compared by their normalized form). Every result from the
 * provider's first page is returned so the user sees all the matches instead of an arbitrary cut.
 */
internal fun filterKeywordSuggestions(
    query: String,
    results: List<String>,
    existing: List<String>,
): List<String> {
    if (query.isBlank()) return emptyList()
    val seen = existing
        .map(::normalizeUnwantedKeyword)
        .filter(String::isNotEmpty)
        .toMutableSet()
    val suggestions = mutableListOf<String>()
    results.forEach { raw ->
        val display = normalizeUnwantedKeywordEntry(raw)
        val normalized = normalizeUnwantedKeyword(display)
        if (normalized.isEmpty()) return@forEach
        if (!seen.add(normalized)) return@forEach
        suggestions += display
    }
    return suggestions
}
