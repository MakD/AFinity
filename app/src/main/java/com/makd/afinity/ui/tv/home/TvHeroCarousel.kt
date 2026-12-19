package com.makd.afinity.ui.tv.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.HeroIndicator
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.HeroBackdrop
import com.makd.afinity.ui.components.HeroCarouselAutoScrollAndPrefetch
import com.makd.afinity.ui.components.HeroMetadata
import com.makd.afinity.ui.components.HeroPagerIndicator
import com.makd.afinity.ui.components.HeroSplitOverlap
import com.makd.afinity.ui.components.HeroTextColors
import com.makd.afinity.ui.components.HeroTextTone
import com.makd.afinity.ui.components.LIGHT_BACKGROUND_LUMINANCE
import com.makd.afinity.ui.components.afinityTopAppBarHeight
import com.makd.afinity.ui.components.heroButtonColors
import com.makd.afinity.ui.components.heroButtonScale
import com.makd.afinity.ui.components.heroFullBleedHeight
import com.makd.afinity.ui.components.heroGenres
import com.makd.afinity.ui.components.heroLogoUrl
import com.makd.afinity.ui.components.windowHeightDp
import com.makd.afinity.ui.components.windowWidthDp
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.utils.bottomOverlap
import kotlin.math.abs
import kotlinx.coroutines.launch

private const val PAGE_MILLIS = 400
private const val DETAILS_WIDTH_FRACTION = 0.4f
private const val LOGO_HEIGHT_FRACTION = 0.25f
private val MaxLogoHeight = 140.dp
private val ButtonSize = 36.dp
private val ButtonIconSize = 24.dp
private val PageHintSize = 20.dp

@Composable internal fun tvHeroLayoutHeight(): Dp = tvHeroHeight() - HeroSplitOverlap

@Composable
private fun tvHeroHeight(): Dp = heroFullBleedHeight(windowHeightDp(), isLandscape = true)

@Composable
internal fun TvHeroCarousel(
    items: List<AfinityItem>,
    onPlayClick: (AfinityItem) -> Unit,
    onPlayTrailerClick: (AfinityItem) -> Unit,
    onMoreInformationClick: (AfinityItem) -> Unit,
    isScrolling: () -> Boolean,
    slideSeconds: Int,
    indicator: HeroIndicator,
    playFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    var hasFocus by remember { mutableStateOf(false) }
    val screenWidth = windowWidthDp()
    val heroHeight = tvHeroHeight()
    val detailsWidth = screenWidth * DETAILS_WIDTH_FRACTION
    val logoHeight = minOf(MaxLogoHeight, heroHeight * LOGO_HEIGHT_FRACTION)

    val middlePage = Int.MAX_VALUE / 2
    val pagerState =
        rememberPagerState(
            initialPage = middlePage - middlePage % items.size,
            pageCount = { Int.MAX_VALUE },
        )
    val currentItem by
        remember(items) { derivedStateOf { items[pagerState.currentPage % items.size] } }

    TvHeroAutoAdvance(
        pagerState = pagerState,
        items = items,
        isScrolling = isScrolling,
        slideSeconds = if (hasFocus) 0 else slideSeconds,
        logoWidth = detailsWidth,
        logoHeight = logoHeight,
    )

    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > LIGHT_BACKGROUND_LUMINANCE

    Box(
        modifier =
            modifier
                .onFocusChanged { hasFocus = it.hasFocus }
                .bottomOverlap(HeroSplitOverlap)
                .fillMaxWidth()
                .height(heroHeight),
    ) {
        HeroBackdrop(
            pagerState = pagerState,
            items = items,
            screenWidthDp = screenWidth,
            height = heroHeight,
            isLandscape = true,
        )
        HeroTextColors(tone = if (isLightTheme) HeroTextTone.DARK else HeroTextTone.LIGHT) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .padding(start = 14.dp, end = CardDimensions.RowGutter)
                        .padding(
                            top = afinityTopAppBarHeight() + 8.dp,
                            bottom = HeroSplitOverlap + 16.dp,
                        ),
                contentAlignment = Alignment.BottomStart,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    HeroDetails(
                        item = currentItem,
                        logoWidth = detailsWidth,
                        logoHeight = logoHeight,
                        modifier =
                            Modifier.weight(1f, fill = false).width(detailsWidth).graphicsLayer {
                                alpha =
                                    1f -
                                        (abs(pagerState.currentPageOffsetFraction) * 2f).coerceIn(
                                            0f,
                                            1f,
                                        )
                            },
                    )
                    HeroControls(
                        item = currentItem,
                        pagerState = pagerState,
                        pageCount = items.size,
                        indicator = indicator,
                        hasFocus = hasFocus,
                        playFocusRequester = playFocusRequester,
                        onPlayClick = onPlayClick,
                        onPlayTrailerClick = onPlayTrailerClick,
                        onMoreInformationClick = onMoreInformationClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun TvHeroAutoAdvance(
    pagerState: PagerState,
    items: List<AfinityItem>,
    isScrolling: () -> Boolean,
    slideSeconds: Int,
    logoWidth: Dp,
    logoHeight: Dp,
) {
    val density = LocalDensity.current
    HeroCarouselAutoScrollAndPrefetch(
        pagerState = pagerState,
        items = items,
        isScrolling = isScrolling(),
        slideSeconds = slideSeconds,
        logoWidthPx = with(density) { logoWidth.toPx().toInt() },
        logoHeightPx = with(density) { logoHeight.toPx().toInt() },
    )
}

@Composable
private fun HeroDetails(
    item: AfinityItem,
    logoWidth: Dp,
    logoHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(max = logoHeight).fillMaxSize(),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (item.images.logo != null) {
                AsyncImage(
                    imageUrl = heroLogoUrl(item),
                    contentDescription = item.name,
                    blurHash = null,
                    targetWidth = logoWidth,
                    targetHeight = logoHeight,
                    modifier = Modifier.fillMaxHeight().wrapContentWidth(Alignment.Start),
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                )
            } else {
                Text(
                    text = item.name,
                    style =
                        MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        HeroMetadata(item)

        val genres = heroGenres(item)
        if (genres.isNotEmpty()) {
            Text(
                text = genres.take(3).joinToString(", "),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun HeroControls(
    item: AfinityItem,
    pagerState: PagerState,
    pageCount: Int,
    indicator: HeroIndicator,
    hasFocus: Boolean,
    playFocusRequester: FocusRequester,
    onPlayClick: (AfinityItem) -> Unit,
    onPlayTrailerClick: (AfinityItem) -> Unit,
    onMoreInformationClick: (AfinityItem) -> Unit,
) {
    val canPage = pageCount > 1
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val scope = rememberCoroutineScope()
    val pageBy: (Int) -> Unit = { delta ->
        scope.launch {
            pagerState.animateScrollToPage(
                page = pagerState.targetPage + delta,
                animationSpec = tween(durationMillis = PAGE_MILLIS),
            )
        }
    }
    val previousKey = if (isLtr) Key.DirectionLeft else Key.DirectionRight
    val nextKey = if (isLtr) Key.DirectionRight else Key.DirectionLeft
    val (buttonContainer, buttonContent) = heroButtonColors()
    val secondaryContainer = buttonContainer.copy(alpha = 0.8f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            HeroButton(
                iconRes = R.drawable.ic_player_play_filled,
                label = stringResource(R.string.hero_btn_watch_now),
                onClick = { onPlayClick(item) },
                containerColor = MaterialTheme.colorScheme.primary,
                iconTint = MaterialTheme.colorScheme.onPrimary,
                modifier =
                    Modifier.onArrowKey(previousKey, enabled = canPage) { pageBy(-1) }
                        .focusRequester(playFocusRequester),
            )
            HeroButton(
                iconRes = R.drawable.ic_video,
                label = stringResource(R.string.hero_btn_play_trailer),
                onClick = { onPlayTrailerClick(item) },
                containerColor = secondaryContainer,
                iconTint = buttonContent,
            )
            HeroButton(
                iconRes = R.drawable.ic_info,
                label = stringResource(R.string.hero_btn_more_info),
                onClick = { onMoreInformationClick(item) },
                containerColor = secondaryContainer,
                iconTint = buttonContent,
                modifier = Modifier.onArrowKey(nextKey, enabled = canPage) { pageBy(1) },
            )
        }

        if (canPage) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PageHint(
                    iconRes =
                        if (isLtr) R.drawable.ic_chevron_left else R.drawable.ic_chevron_right,
                    visible = hasFocus,
                )
                HeroPagerIndicator(
                    pagerState = pagerState,
                    size = pageCount,
                    indicator = indicator,
                )
                PageHint(
                    iconRes =
                        if (isLtr) R.drawable.ic_chevron_right else R.drawable.ic_chevron_left,
                    visible = hasFocus,
                )
            }
        }
    }
}

@Composable
private fun HeroButton(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    containerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    val scale = heroButtonScale(ButtonSize)
    IconButton(
        onClick = onClick,
        modifier = modifier.size(ButtonSize * scale).background(containerColor, CircleShape),
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(ButtonIconSize * scale),
        )
    }
}

@Composable
private fun PageHint(@DrawableRes iconRes: Int, visible: Boolean) {
    val alpha = animateFloatAsState(if (visible) 1f else 0f, label = "heroPageHint")
    Icon(
        painter = painterResource(id = iconRes),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(PageHintSize).graphicsLayer { this.alpha = alpha.value },
    )
}

private fun Modifier.onArrowKey(key: Key, enabled: Boolean, onPress: () -> Unit): Modifier =
    if (!enabled) {
        this
    } else {
        onKeyEvent { event ->
            if (event.key != key) return@onKeyEvent false
            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                onPress()
            }
            true
        }
    }
