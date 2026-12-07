package com.nuvio.app.features.details.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.ui.nuvioHorizontalScrollBleed
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaExternalRating
import com.nuvio.app.features.details.ParentsGuideCompatibility
import com.nuvio.app.features.details.ParentsGuideIndicatorPlacement
import com.nuvio.app.features.details.UnwantedKeywordsCheckPlacement
import com.nuvio.app.features.details.formatRuntimeForDisplay
import com.nuvio.app.features.details.formatMetaReleaseLineForDetails
import com.nuvio.app.features.details.imdbParentsGuideUrl
import com.nuvio.app.features.details.imdbTitleId
import com.nuvio.app.features.details.imdbTitleUrl
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_AUDIENCE
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_IMDB
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_LETTERBOXD
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_METACRITIC
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_MAL
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TMDB
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TOMATOES
import com.nuvio.app.features.mdblist.MdbListMetadataService.PROVIDER_TRAKT
import com.nuvio.app.features.mdblist.RottenTomatoesStatus
import com.nuvio.app.features.mdblist.orderRatingsForDisplay
import com.nuvio.app.features.mdblist.rottenTomatoesStatus
import nuvio.composeapp.generated.resources.*
import nuvio.composeapp.generated.resources.rating_audience_score
import nuvio.composeapp.generated.resources.rating_imdb
import nuvio.composeapp.generated.resources.rating_letterboxd
import nuvio.composeapp.generated.resources.rating_metacritic
import nuvio.composeapp.generated.resources.rating_rotten_tomatoes
import nuvio.composeapp.generated.resources.rating_tmdb_small
import nuvio.composeapp.generated.resources.rating_trakt
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.runBlocking
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
fun DetailMetaInfo(
    meta: MetaDetails,
    modifier: Modifier = Modifier,
    horizontalScrollPadding: Dp = 0.dp,
    showOverallRatings: Boolean = true,
    showParentsGuide: Boolean = true,
    isMdbListActive: Boolean = false,
    ratingOrder: List<String> = emptyList(),
    onOpenExternalUrl: ((String) -> Unit)? = null,
    parentsGuideIndicator: ParentsGuideCompatibility? = null,
    parentsGuideIndicatorPlacement: ParentsGuideIndicatorPlacement = ParentsGuideIndicatorPlacement.ON_BUTTON,
    unwantedKeywordsCheckPlacement: UnwantedKeywordsCheckPlacement = UnwantedKeywordsCheckPlacement.Default,
    keywordCheckInProgress: Boolean = false,
    onCheckKeywords: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val releaseLine = formatMetaReleaseLineForDetails(meta)
        val runtimeText = formatRuntimeForDisplay(meta.runtime)
        val ageBadge = meta.ageRating?.trim()?.takeIf { it.isNotBlank() }
        val imdbRatingClick = rememberImdbRatingClick(meta = meta, onOpenExternalUrl = onOpenExternalUrl)
        val parentsGuideClick = rememberImdbParentsGuideClick(
            meta = meta,
            onOpenExternalUrl = onOpenExternalUrl,
            enabled = showParentsGuide,
        )
        val titleImdbId = remember(meta) { meta.imdbTitleId() }
        var showIndicatorPicker by remember(titleImdbId) { mutableStateOf(false) }
        val linkedRatings = rememberLinkedExternalRatings(meta)
        val validImdbRating = meta.imdbRating
            ?.takeIf { showOverallRatings && !isMdbListActive }
            ?.toDoubleOrNull()
            ?.takeIf { it > 0.0 }
            ?.let(::formatOneDecimal)
        val ratingMedia = remember(meta) { meta.ratingReference() }
        val ratingState by rememberRatingState(ratingMedia)
        val hasMetaRow = releaseLine != null ||
            runtimeText != null ||
            ageBadge != null ||
            parentsGuideClick != null ||
            validImdbRating != null ||
            ratingState.isAvailable
        if (hasMetaRow) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                releaseLine?.let { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                    )
                }
                runtimeText?.let { rt ->
                    Text(
                        text = rt,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                    )
                }
                ageBadge?.let { badge ->
                    DetailHeroMetaBadge(text = badge)
                }
                parentsGuideClick?.let { click ->
                    val indicatorOnButton =
                        parentsGuideIndicatorPlacement == ParentsGuideIndicatorPlacement.ON_BUTTON
                    val keywordCheckFromPicker = onCheckKeywords.takeIf {
                        unwantedKeywordsCheckPlacement == UnwantedKeywordsCheckPlacement.INDICATOR_PICKER
                    }
                    ImdbParentsGuideBadge(
                        label = stringResource(Res.string.details_parents_guide_button),
                        contentDescription = stringResource(Res.string.details_parents_guide),
                        onClick = click,
                        indicator = if (indicatorOnButton) parentsGuideIndicator else null,
                        onLongClick = if (indicatorOnButton && titleImdbId != null) {
                            { showIndicatorPicker = true }
                        } else {
                            null
                        },
                    )
                    if (unwantedKeywordsCheckPlacement == UnwantedKeywordsCheckPlacement.BESIDE_GUIDE &&
                        onCheckKeywords != null
                    ) {
                        KeywordFilterCheckChip(
                            inProgress = keywordCheckInProgress,
                            onClick = onCheckKeywords,
                        )
                    }
                    if (!indicatorOnButton) {
                        ParentsGuideIndicatorButton(
                            imdbId = titleImdbId,
                            indicator = parentsGuideIndicator,
                            onCheckKeywords = keywordCheckFromPicker,
                            checkInProgress = keywordCheckInProgress,
                        )
                    }
                }
                if (showIndicatorPicker) {
                    ParentsGuideIndicatorPicker(
                        imdbId = titleImdbId,
                        indicator = parentsGuideIndicator,
                        onDismiss = { showIndicatorPicker = false },
                        onCheckKeywords = onCheckKeywords.takeIf {
                            unwantedKeywordsCheckPlacement == UnwantedKeywordsCheckPlacement.INDICATOR_PICKER
                        },
                        checkInProgress = keywordCheckInProgress,
                    )
                }
                if (validImdbRating != null) {
                    val imdbTextStyle = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.ratingPageClickable(imdbRatingClick),
                    ) {
                        ImdbRatingSourceLabel(storeTextStyle = imdbTextStyle)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = validImdbRating,
                            style = imdbTextStyle,
                            color = ImdbYellow,
                        )
                    }
                }
                if (ratingState.isAvailable) {
                    DetailRating(
                        media = ratingMedia,
                        title = meta.name,
                        state = ratingState,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isMdbListActive && meta.externalRatings.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            DetailRatingsRow(
                ratings = linkedRatings,
                horizontalScrollPadding = horizontalScrollPadding,
                onRatingUrlClick = onOpenExternalUrl,
                ratingOrder = ratingOrder,
            )
        }

        if (meta.director.isNotEmpty()) {
            MetaLabelValueRow(
                label = stringResource(Res.string.details_director),
                value = meta.director.joinToString(", "),
            )
        }

        if (meta.writer.isNotEmpty()) {
            MetaLabelValueRow(
                label = stringResource(Res.string.details_writer),
                value = meta.writer.joinToString(", "),
            )
        }

        if (!meta.description.isNullOrBlank()) {
            ExpandableDescription(
                text = meta.description,
                collapsedMaxLines = 3,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            )
        }
    }
}

@Composable
internal fun DetailRatingsRow(
    ratings: List<MetaExternalRating>,
    modifier: Modifier = Modifier,
    horizontalScrollPadding: Dp = 0.dp,
    onRatingUrlClick: ((String) -> Unit)? = null,
    ratingOrder: List<String> = emptyList(),
) {
    RatingsRow(
        ratings = ratings,
        onRatingUrlClick = onRatingUrlClick,
        order = ratingOrder,
        modifier = modifier
            .nuvioHorizontalScrollBleed(horizontalScrollPadding)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalScrollPadding),
    )
}

@Composable
internal fun RatingsRow(
    ratings: List<MetaExternalRating>,
    modifier: Modifier = Modifier,
    maxItems: Int = Int.MAX_VALUE,
    onRatingUrlClick: ((String) -> Unit)? = null,
    order: List<String> = emptyList(),
) {
    val orderedRatings = remember(ratings, order, maxItems) {
        orderRatingsForDisplay(
            ratings = ratings,
            order = order,
            maxItems = maxItems,
        ).mapNotNull { rating ->
            ratingVisualsBySource[rating.source]?.let { visuals -> visuals to rating }
        }
    }

    if (orderedRatings.isEmpty()) return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        orderedRatings.forEach { (visuals, rating) ->
            val ratingTextStyle = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
            )
            val ratingClick = rating.url?.let { url ->
                onRatingUrlClick?.let { click -> { click(url) } }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.ratingPageClickable(ratingClick),
            ) {
                if (visuals.source == PROVIDER_IMDB && !AppFeaturePolicy.imdbRatingLogoEnabled) {
                    ImdbRatingSourceLabel(storeTextStyle = ratingTextStyle)
                } else {
                    val logoHeight = when (rating.rottenTomatoesStatus) {
                        RottenTomatoesStatus.CERTIFIED_FRESH, RottenTomatoesStatus.VERIFIED_HOT -> 24.dp
                        else -> 16.dp
                    }
                    Image(
                        painter = painterResource(visuals.logoFor(rating)),
                        contentDescription = visuals.displayName,
                        modifier = Modifier.size(width = maxOf(visuals.logoWidth, logoHeight), height = logoHeight),
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = visuals.format(rating.value),
                    style = ratingTextStyle,
                    color = visuals.valueColor,
                )
            }
        }
    }
}

@Composable
internal fun rememberImdbRatingClick(
    meta: MetaDetails,
    onOpenExternalUrl: ((String) -> Unit)?,
): (() -> Unit)? {
    val imdbUrl = remember(meta.id, meta.imdbId) { meta.imdbTitleUrl() }
    return remember(imdbUrl, onOpenExternalUrl) {
        if (imdbUrl != null && onOpenExternalUrl != null) {
            { onOpenExternalUrl(imdbUrl) }
        } else {
            null
        }
    }
}

@Composable
internal fun rememberImdbParentsGuideClick(
    meta: MetaDetails,
    onOpenExternalUrl: ((String) -> Unit)?,
    enabled: Boolean = true,
): (() -> Unit)? {
    val parentsGuideUrl = remember(meta.id, meta.imdbId) { meta.imdbParentsGuideUrl() }
    return remember(parentsGuideUrl, onOpenExternalUrl, enabled) {
        when {
            !enabled || parentsGuideUrl == null || onOpenExternalUrl == null -> null
            else -> {
                val url = parentsGuideUrl
                { onOpenExternalUrl(url) }
            }
        }
    }
}

/**
 * Ratings as fetched from MDBList, with the IMDb page url filled in when the payload did not carry
 * one. Keeps the IMDb chip clickable for older cached responses that predate the provider urls.
 */
@Composable
internal fun rememberLinkedExternalRatings(meta: MetaDetails): List<MetaExternalRating> {
    val imdbUrl = remember(meta.id, meta.imdbId) { meta.imdbTitleUrl() }
    return remember(meta.externalRatings, imdbUrl) {
        if (imdbUrl == null) {
            meta.externalRatings
        } else {
            meta.externalRatings.map { rating ->
                if (rating.source == PROVIDER_IMDB && rating.url.isNullOrBlank()) {
                    rating.copy(url = imdbUrl)
                } else {
                    rating
                }
            }
        }
    }
}

internal fun Modifier.ratingPageClickable(onClick: (() -> Unit)?): Modifier =
    if (onClick == null) {
        this
    } else {
        clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick)
    }

@Composable
internal fun ImdbRatingSourceLabel(storeTextStyle: TextStyle) {
    if (AppFeaturePolicy.imdbRatingLogoEnabled) {
        Image(
            painter = painterResource(Res.drawable.rating_imdb),
            contentDescription = stringResource(Res.string.source_imdb),
            modifier = Modifier.size(width = 30.dp, height = 16.dp),
        )
    } else {
        Text(
            text = stringResource(Res.string.source_imdb),
            style = storeTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
internal fun MetaLabelValueRow(
    label: String,
    value: String,
) {
    Row {
        Text(
            text = "$label:  ",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun DetailHeroMetaBadge(
    text: String,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    secondaryText: String? = null,
) {
    val borderColor = contentColor.copy(alpha = 0.55f)
    Row(
        modifier = Modifier
            .border(BorderStroke(1.dp, borderColor), MetaBadgeShape)
            .padding(MetaBadgePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetaBadgeText(text = text, color = contentColor)
        secondaryText?.let { secondary ->
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(12.dp)
                    .background(borderColor),
            )
            MetaBadgeText(text = secondary, color = contentColor)
        }
    }
}

internal val MetaBadgeShape = RoundedCornerShape(6.dp)
internal val MetaBadgePadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)

@Composable
private fun MetaBadgeText(
    text: String,
    color: Color,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

internal val ImdbYellow = Color(0xFFF5C518)

private data class RatingVisuals(
    val source: String,
    val displayName: String,
    val logo: DrawableResource,
    val logoWidth: androidx.compose.ui.unit.Dp,
    val valueColor: Color,
    val format: (Double) -> String,
)

private fun RatingVisuals.logoFor(rating: MetaExternalRating): DrawableResource =
    when (rating.rottenTomatoesStatus) {
        RottenTomatoesStatus.FRESH -> Res.drawable.rating_rotten_tomatoes
        RottenTomatoesStatus.ROTTEN -> Res.drawable.rating_rotten_tomatoes_rotten
        RottenTomatoesStatus.CERTIFIED_FRESH -> Res.drawable.rating_rotten_tomatoes_certified
        RottenTomatoesStatus.HOT -> Res.drawable.rating_audience_score
        RottenTomatoesStatus.STALE -> Res.drawable.rating_audience_stale
        RottenTomatoesStatus.VERIFIED_HOT -> Res.drawable.rating_audience_verified_hot
        null -> logo
    }

private val ratingVisuals = listOf(
    RatingVisuals(
        source = PROVIDER_IMDB,
        displayName = "IMDb",
        logo = Res.drawable.rating_imdb,
        logoWidth = 30.dp,
        valueColor = Color(0xFFF5C518),
        format = ::formatOneDecimal,
    ),
    RatingVisuals(
        source = PROVIDER_TMDB,
        displayName = "TMDB",
        logo = Res.drawable.rating_tmdb_small,
        logoWidth = 16.dp,
        valueColor = Color(0xFF01B4E4),
        format = ::formatWhole,
    ),
    RatingVisuals(
        source = PROVIDER_TRAKT,
        displayName = "Trakt",
        logo = Res.drawable.rating_trakt,
        logoWidth = 16.dp,
        valueColor = Color(0xFFED1C24),
        format = ::formatWhole,
    ),
    RatingVisuals(
        source = PROVIDER_LETTERBOXD,
        displayName = "Letterboxd",
        logo = Res.drawable.rating_letterboxd,
        logoWidth = 16.dp,
        valueColor = Color(0xFF00E054),
        format = ::formatOneDecimal,
    ),
    RatingVisuals(
        source = PROVIDER_MAL,
        displayName = "MyAnimeList",
        logo = Res.drawable.rating_mal,
        logoWidth = 16.dp,
        valueColor = Color(0xFF2E51A2),
        format = ::formatOneDecimal,
    ),
    RatingVisuals(
        source = PROVIDER_TOMATOES,
        displayName = "Rotten Tomatoes",
        logo = Res.drawable.rating_rotten_tomatoes,
        logoWidth = 16.dp,
        valueColor = Color(0xFFFA320A),
        format = ::formatPercent,
    ),
    RatingVisuals(
        source = PROVIDER_AUDIENCE,
        displayName = runBlocking { getString(Res.string.rating_audience_score) },
        logo = Res.drawable.rating_audience_score,
        logoWidth = 16.dp,
        valueColor = Color(0xFFFA320A),
        format = ::formatPercent,
    ),
    RatingVisuals(
        source = PROVIDER_METACRITIC,
        displayName = "Metacritic",
        logo = Res.drawable.rating_metacritic,
        logoWidth = 16.dp,
        valueColor = Color(0xFFFFCC33),
        format = ::formatWhole,
    ),
)

private val ratingVisualsBySource by lazy {
    ratingVisuals.associateBy { it.source }
}

internal fun formatOneDecimal(value: Double): String {
    val rounded = (value * 10.0).roundToInt()
    val whole = rounded / 10
    val decimal = (rounded % 10).absoluteValue
    return "$whole.$decimal"
}

private fun formatWhole(value: Double): String = value.roundToInt().toString()

private fun formatPercent(value: Double): String = "${value.roundToInt()}%"
