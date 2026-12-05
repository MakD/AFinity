package com.makd.afinity.ui.audiobookshelf.rewind

import android.text.format.DateFormat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsYearGenre
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.rewind.BigText
import com.makd.afinity.ui.rewind.CoverFan
import com.makd.afinity.ui.rewind.CoverStack
import com.makd.afinity.ui.rewind.CoverTile
import com.makd.afinity.ui.rewind.CoverWall
import com.makd.afinity.ui.rewind.FinishedBadge
import com.makd.afinity.ui.rewind.FlexGap
import com.makd.afinity.ui.rewind.Headline
import com.makd.afinity.ui.rewind.HeroSlot
import com.makd.afinity.ui.rewind.InfoPill
import com.makd.afinity.ui.rewind.Kicker
import com.makd.afinity.ui.rewind.LANDSCAPE_TEXT_SCALE
import com.makd.afinity.ui.rewind.LandscapeBottomPadding
import com.makd.afinity.ui.rewind.LandscapeChromeSpace
import com.makd.afinity.ui.rewind.LandscapeSidePadding
import com.makd.afinity.ui.rewind.LocalRewindTwoPane
import com.makd.afinity.ui.rewind.MixColumn
import com.makd.afinity.ui.rewind.MonthBars
import com.makd.afinity.ui.rewind.PageSidePadding
import com.makd.afinity.ui.rewind.PageTopGap
import com.makd.afinity.ui.rewind.RankedList
import com.makd.afinity.ui.rewind.RewindChromeSpace
import com.makd.afinity.ui.rewind.RewindLinkRow
import com.makd.afinity.ui.rewind.RewindLockup
import com.makd.afinity.ui.rewind.RewindMaxWidth
import com.makd.afinity.ui.rewind.RewindPage
import com.makd.afinity.ui.rewind.RhythmStat
import com.makd.afinity.ui.rewind.ShareRing
import com.makd.afinity.ui.rewind.StatChip
import com.makd.afinity.ui.rewind.WaveHeights
import com.makd.afinity.ui.rewind.WeekGrid
import com.makd.afinity.ui.rewind.heightCappedSize
import com.makd.afinity.ui.rewind.isRewindLandscape
import com.makd.afinity.ui.rewind.rememberEntrance
import java.text.NumberFormat
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

private object RewindColors {
    val Intro = Color(0xFF1B1530)
    val IntroAccent = Color(0xFFD0BCFF)
    val OnIntroAccent = Color(0xFF21005D)
    val Hours = Color(0xFF4F378B)
    val HoursAccent = Color(0xFFEADDFF)
    val Mix = Color(0xFF141218)
    val Books = Color(0xFFD0BCFF)
    val Podcasts = Color(0xFFEFB8C8)
    val OnPodcasts = Color(0xFF492532)
    val Author = Color(0xFF5B2333)
    val AuthorAccent = Color(0xFFFFB1C1)
    val AuthorName = Color(0xFFFFD9E0)
    val Narrator = Color(0xFF17423E)
    val NarratorAccent = Color(0xFF8DF0E0)
    val NarratorName = Color(0xFFC9FFF6)
    val Month = Color(0xFF7A3D10)
    val MonthAccent = Color(0xFFFFDCC2)
    val OnMonthAccent = Color(0xFF5C2400)
    val Longest = Color(0xFF1C2C52)
    val LongestAccent = Color(0xFFB2C5FF)
    val OnLongestAccent = Color(0xFF002A78)
    val Genres = Color(0xFF33224F)
    val GenresAccent = Color(0xFFE8C6FF)
    val OnGenresAccent = Color(0xFF2E004E)
    val GenresStackBorder = Color(0xFF3E2D5C)
    val Rhythm = Color(0xFF1E3B2C)
    val RhythmAccent = Color(0xFFB7F0C8)
    val Finale = Color(0xFF141218)
}

private val WallTile = 120.dp

internal fun RewindCard.accent(): Color =
    when (this) {
        RewindCard.INTRO,
        RewindCard.FINALE -> RewindColors.IntroAccent
        RewindCard.HOURS -> RewindColors.HoursAccent
        RewindCard.MIX -> RewindColors.Books
        RewindCard.AUTHOR -> RewindColors.AuthorAccent
        RewindCard.NARRATOR -> RewindColors.NarratorAccent
        RewindCard.MONTH -> RewindColors.MonthAccent
        RewindCard.RHYTHM -> RewindColors.RhythmAccent
        RewindCard.LONGEST -> RewindColors.LongestAccent
        RewindCard.GENRES -> RewindColors.GenresAccent
    }

@Composable
internal fun RewindCardContent(
    card: RewindCard,
    rewind: AbsRewind,
    onStart: () -> Unit,
    onWatchAgain: () -> Unit,
    shareCovers: Map<String, ImageBitmap>?,
    onShare: (GraphicsLayer) -> Unit,
    onSave: (GraphicsLayer) -> Unit,
    yourYearServerName: String? = null,
    onOpenYourYear: (() -> Unit)? = null,
) {
    when (card) {
        RewindCard.INTRO -> IntroCard(rewind, onStart)
        RewindCard.HOURS -> HoursCard(rewind)
        RewindCard.MIX -> MixCard(rewind)
        RewindCard.AUTHOR -> AuthorCard(rewind)
        RewindCard.NARRATOR -> NarratorCard(rewind)
        RewindCard.MONTH -> MonthCard(rewind)
        RewindCard.RHYTHM -> RhythmCard(rewind)
        RewindCard.LONGEST -> LongestCard(rewind)
        RewindCard.GENRES -> GenresCard(rewind)
        RewindCard.FINALE ->
            FinaleCard(
                rewind,
                shareCovers,
                onWatchAgain,
                onShare,
                onSave,
                yourYearServerName,
                onOpenYourYear,
            )
    }
}

private val MinPreviewHeight = 300.dp
private val FinaleControlsReserve = 180.dp
private val LinkRowReserve = 80.dp
private val MonthBarsLabelReserve = 48.dp
private val MaxWaveHeight = 140.dp

@Composable
private fun IntroCard(rewind: AbsRewind, onStart: () -> Unit) {
    val hours = (rewind.totalSeconds / 3600).toInt()
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(RewindColors.Intro)) {
        val pageHeight = maxHeight
        val landscape = isRewindLandscape(maxWidth, maxHeight)
        val wallWidth = (if (landscape) maxWidth * 0.55f else maxWidth) + WallTile * 2
        val wallHeight = if (landscape) maxHeight else maxHeight * 0.66f
        Box(
            modifier =
                Modifier.fillMaxWidth(if (landscape) 0.55f else 1f)
                    .height(wallHeight)
                    .clipToBounds(),
        ) {
            CoverWall(
                urls = rewind.wallCoverUrls,
                columns = ceil(wallWidth / WallTile).toInt().coerceAtLeast(5),
                rows = ceil((wallHeight + WallTile * 2) / WallTile).toInt(),
                modifier =
                    Modifier.align(Alignment.TopCenter)
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .requiredWidth(wallWidth)
                        .offset(y = -WallTile / 3)
                        .graphicsLayer { rotationZ = -14f },
            )
            Box(
                modifier =
                    Modifier.matchParentSize()
                        .background(
                            if (landscape) {
                                Brush.horizontalGradient(
                                    0f to RewindColors.Intro.copy(alpha = 0.1f),
                                    0.6f to RewindColors.Intro.copy(alpha = 0.45f),
                                    1f to RewindColors.Intro,
                                )
                            } else {
                                Brush.verticalGradient(
                                    0f to RewindColors.Intro.copy(alpha = 0.1f),
                                    0.6f to RewindColors.Intro.copy(alpha = 0.45f),
                                    1f to RewindColors.Intro,
                                )
                            },
                        ),
            )
        }
        Column(
            modifier =
                if (landscape) {
                    Modifier.align(Alignment.CenterEnd)
                        .fillMaxWidth(0.5f)
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = pageHeight)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(
                            end = LandscapeSidePadding,
                            top = LandscapeChromeSpace,
                            bottom = LandscapeBottomPadding,
                        )
                } else {
                    Modifier.align(Alignment.TopCenter)
                        .widthIn(max = RewindMaxWidth)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = pageHeight)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = PageSidePadding, end = PageSidePadding, bottom = 48.dp)
                },
            verticalArrangement = if (landscape) Arrangement.Center else Arrangement.Top,
        ) {
            val titleSize = if (landscape) 40.sp else 56.sp
            if (!landscape) {
                Spacer(modifier = Modifier.height(RewindChromeSpace + PageTopGap))
                Spacer(modifier = Modifier.weight(1f))
            }
            RewindLockup(modifier = Modifier.padding(bottom = if (landscape) 14.dp else 22.dp))
            Kicker(stringResource(R.string.rewind_intro_kicker), RewindColors.IntroAccent)
            Text(
                text = stringResource(R.string.rewind_intro_title_fmt, rewind.year),
                style = MaterialTheme.typography.displayLarge,
                fontSize = titleSize,
                lineHeight = 0.98.em,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.03).em,
                color = Color.White,
                modifier = Modifier.padding(top = if (landscape) 10.dp else 18.dp),
            )
            Text(
                text = stringResource(R.string.rewind_intro_title_accent),
                style = MaterialTheme.typography.displayLarge,
                fontSize = titleSize,
                lineHeight = 0.98.em,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.03).em,
                color = RewindColors.IntroAccent,
            )
            Text(
                text =
                    listOf(
                            pluralStringResource(R.plurals.rewind_intro_hours, hours, hours),
                            pluralStringResource(
                                R.plurals.rewind_intro_books,
                                rewind.booksListened,
                                rewind.booksListened,
                            ),
                            stringResource(R.string.rewind_intro_tail),
                        )
                        .joinToString(" "),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = if (landscape) 15.sp else 18.sp,
                lineHeight = if (landscape) 21.sp else 26.sp,
                color = Color.White.copy(alpha = 0.82f),
                modifier = Modifier.padding(top = if (landscape) 10.dp else 18.dp),
            )
            Button(
                onClick = onStart,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = RewindColors.IntroAccent,
                        contentColor = RewindColors.OnIntroAccent,
                    ),
                modifier =
                    Modifier.padding(top = if (landscape) 14.dp else 32.dp).heightIn(min = 56.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_player_play_filled),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.rewind_start),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun HoursCard(rewind: AbsRewind) {
    val hours = (rewind.totalSeconds / 3600).toInt()
    val days = (rewind.totalSeconds / 86_400).toInt()
    val dayHours = ((rewind.totalSeconds % 86_400) / 3600).toInt()
    val entrance by rememberEntrance()
    Box(modifier = Modifier.fillMaxSize().background(RewindColors.Hours).clipToBounds()) {
        Box(
            modifier =
                Modifier.align(Alignment.TopEnd)
                    .offset(x = 120.dp, y = 140.dp)
                    .size(420.dp)
                    .border(56.dp, RewindColors.HoursAccent.copy(alpha = 0.16f), CircleShape),
        )
        val rhythm = rewind.rhythm
        RewindPage(
            background = Color.Transparent,
            lead = { space ->
                Kicker(stringResource(R.string.rewind_hours_kicker), RewindColors.HoursAccent)
                Text(
                    text = stringResource(R.string.rewind_hours_lead),
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(top = 18.dp),
                )
                FlexGap(16.dp)
                BigText(
                    text = (hours * entrance).roundToInt().toString(),
                    color = RewindColors.HoursAccent,
                    maxFontSize = heightCappedSize(space.height, 0.26f, 170.sp),
                )
                Text(
                    text = pluralStringResource(R.plurals.rewind_hours_unit, hours),
                    style = MaterialTheme.typography.displaySmall,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(start = 8.dp),
                )
                FlowRow(
                    modifier = Modifier.padding(top = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (days >= 1) {
                        val daysText = pluralStringResource(R.plurals.rewind_days, days, days)
                        val span =
                            if (dayHours > 0) {
                                stringResource(
                                    R.string.rewind_days_hours_pair_fmt,
                                    daysText,
                                    pluralStringResource(
                                        R.plurals.rewind_hours_count,
                                        dayHours,
                                        dayHours,
                                    ),
                                )
                            } else {
                                daysText
                            }
                        StatChip(stringResource(R.string.rewind_nonstop_fmt, span))
                    }
                    StatChip(
                        pluralStringResource(
                            R.plurals.rewind_sessions_short,
                            rewind.sessions,
                            NumberFormat.getIntegerInstance().format(rewind.sessions),
                        ),
                    )
                }
            },
            detail =
                if (rhythm == null) null
                else {
                    { YearChartPanel(rhythm = rhythm, highlight = rewind.month?.month) }
                },
        )
    }
}

@Composable
private fun YearChartPanel(rhythm: RewindRhythm, highlight: Int?) {
    val peak = rhythm.monthSeconds.maxOrNull() ?: 0.0
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.22f))
                .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.rewind_chart_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.rewind_chart_peak_fmt, formatHours(peak)),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
        MonthBars(
            monthSeconds = rhythm.monthSeconds,
            highlight = highlight ?: rhythm.monthSeconds.indexOfMax(),
            barColor = RewindColors.HoursAccent.copy(alpha = 0.35f),
            highlightColor = RewindColors.HoursAccent,
            labelColor = Color.White.copy(alpha = 0.55f),
            barsHeight = 110.dp,
            peakLabel = null,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

private fun List<Double>.indexOfMax(): Int = indices.maxByOrNull { this[it] } ?: 0

@Composable
private fun formatHours(seconds: Double): String =
    pluralStringResource(
        R.plurals.rewind_hours_count,
        (seconds / 3600).roundToInt(),
        (seconds / 3600).roundToInt(),
    )

@Composable
private fun MixCard(rewind: AbsRewind) {
    val total = (rewind.bookSeconds + rewind.podcastSeconds).coerceAtLeast(1.0)
    val booksPct = (rewind.bookSeconds / total * 100).roundToInt()
    val podcastPct = 100 - booksPct
    val booksLead = rewind.bookSeconds >= rewind.podcastSeconds
    val larger = maxOf(rewind.bookSeconds, rewind.podcastSeconds)
    RewindPage(
        background = RewindColors.Mix,
        gap = 32.dp,
        lead = {
            Kicker(stringResource(R.string.rewind_mix_kicker), RewindColors.Books)
            Headline(
                stringResource(
                    if (booksLead) R.string.rewind_mix_title_books
                    else R.string.rewind_mix_title_podcasts,
                ),
                fontSize = 40.sp,
            )
        },
        detail = { space ->
            HeroSlot(portraitHeight = (space.height * 0.55f).coerceIn(140.dp, 420.dp)) {
                columnsHeight ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(columnsHeight),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    MixColumn(
                        percent = booksPct,
                        label = stringResource(R.string.rewind_mix_audiobooks),
                        seconds = rewind.bookSeconds,
                        fraction = (rewind.bookSeconds / larger).toFloat(),
                        color = RewindColors.Books,
                        iconRes = R.drawable.ic_book_audio,
                        iconTint = RewindColors.OnIntroAccent,
                        modifier = Modifier.weight(1f),
                    )
                    MixColumn(
                        percent = podcastPct,
                        label = stringResource(R.string.rewind_mix_podcasts),
                        seconds = rewind.podcastSeconds,
                        fraction = (rewind.podcastSeconds / larger).toFloat(),
                        color = RewindColors.Podcasts,
                        iconRes = R.drawable.ic_apple_podcast,
                        iconTint = RewindColors.OnPodcasts,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    )
}

@Composable
private fun AuthorCard(rewind: AbsRewind) {
    val top = rewind.authors.first()
    val share = (top.time / rewind.totalSeconds).toFloat().coerceIn(0f, 1f)
    val headline =
        when {
            share >= 0.6f -> R.string.rewind_author_most
            share >= 0.45f -> R.string.rewind_author_half
            else -> R.string.rewind_author_some
        }
    val covers = rewind.authorCovers[top.name].orEmpty()
    val others = rewind.authors.drop(1)
    RewindPage(
        background = RewindColors.Author,
        gap = null,
        lead = { space ->
            Kicker(stringResource(R.string.rewind_author_kicker), RewindColors.AuthorAccent)
            Headline(stringResource(headline), fontSize = 36.sp)
            if (covers.isNotEmpty()) {
                FlexGap(20.dp)
                HeroSlot(portraitHeight = (space.height * 0.24f).coerceIn(140.dp, 200.dp)) { height
                    ->
                    CoverFan(urls = covers, height = height)
                }
            }
        },
        detail = { space ->
            Row(
                modifier = Modifier.padding(top = if (covers.isEmpty()) 32.dp else 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ShareRing(
                    share = share,
                    accent = RewindColors.AuthorAccent,
                    modifier =
                        Modifier.size(
                            if (covers.isEmpty()) {
                                (space.height * 0.22f).coerceIn(96.dp, 132.dp)
                            } else {
                                88.dp
                            },
                        ),
                )
                Column(modifier = Modifier.weight(1f)) {
                    BigText(
                        text = top.name,
                        color = RewindColors.AuthorName,
                        maxFontSize = 34.sp,
                        maxLines = 3,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.rewind_author_together_fmt,
                                formatRuntimeSeconds(top.time),
                            ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontSize = 17.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            FlexGap(32.dp)
            if (others.isNotEmpty()) {
                RankedList(
                    title = stringResource(R.string.rewind_author_more),
                    entries = others.map { it.name to it.time },
                    firstRank = 2,
                    accent = RewindColors.AuthorAccent,
                    covers = others.map { rewind.authorCovers[it.name]?.firstOrNull() },
                )
            }
        },
    )
}

@Composable
private fun NarratorCard(rewind: AbsRewind) {
    val narrator = rewind.narrator ?: return
    val covers = rewind.narratorCovers.take(4)
    val pulse = rememberInfiniteTransition(label = "voice")
    val phase by
        pulse.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "voicePhase",
        )
    RewindPage(
        background = RewindColors.Narrator,
        lead = { space ->
            Kicker(stringResource(R.string.rewind_narrator_kicker), RewindColors.NarratorAccent)
            Headline(stringResource(R.string.rewind_narrator_title), fontSize = 32.sp)
            BigText(
                text = narrator.name,
                color = RewindColors.NarratorName,
                maxFontSize = heightCappedSize(space.height, 0.1f, 54.sp),
                maxLines = 2,
                modifier = Modifier.padding(top = 28.dp),
            )
            Text(
                text =
                    stringResource(
                        R.string.rewind_narrator_time_fmt,
                        formatRuntimeSeconds(narrator.time),
                    ),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 17.sp,
                lineHeight = 24.sp,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 8.dp),
            )
            FlexGap(24.dp)
            HeroSlot(portraitHeight = (space.height * 0.14f).coerceIn(64.dp, 110.dp)) { waveHeight
                ->
                Row(
                    modifier =
                        Modifier.fillMaxWidth().height(waveHeight.coerceAtMost(MaxWaveHeight)),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WaveHeights.forEachIndexed { index, height ->
                        val wobble = 0.78f + 0.22f * sin(phase + index * 0.45f)
                        Box(
                            modifier =
                                Modifier.weight(1f)
                                    .fillMaxHeight((height / 140f * wobble).coerceIn(0.06f, 1f))
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(RewindColors.NarratorAccent.copy(alpha = 0.85f)),
                        )
                    }
                }
            }
        },
        detail =
            if (covers.isEmpty()) null
            else {
                {
                    Column(
                        modifier =
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.Black.copy(alpha = 0.22f))
                                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.rewind_narrator_books),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                        Row(
                            modifier = Modifier.padding(top = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            repeat(4) { slot ->
                                val url = covers.getOrNull(slot)
                                if (url != null) {
                                    CoverTile(
                                        url = url,
                                        index = slot,
                                        corner = 10.dp,
                                        modifier = Modifier.weight(1f).aspectRatio(1f),
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            },
    )
}

@Composable
private fun MonthCard(rewind: AbsRewind) {
    val month = rewind.month ?: return
    val locale = Locale.getDefault()
    val monthName =
        java.time.Month.of(month.month + 1).getDisplayName(JavaTextStyle.FULL_STANDALONE, locale)
    val hours = (month.time / 3600).toInt()
    val rhythm = rewind.rhythm
    if (rhythm != null) {
        MonthChartCard(rewind, rhythm, month.month, monthName)
        return
    }
    RewindPage(
        background = RewindColors.Month,
        lead = { space ->
            Kicker(stringResource(R.string.rewind_month_kicker), RewindColors.MonthAccent)
            Headline(stringResource(R.string.rewind_month_title_fmt, monthName), fontSize = 46.sp)
            val columns = if (space.width / 6 < 52.dp) 4 else 6
            Column(
                modifier = Modifier.padding(top = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(12 / columns) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(columns) { column ->
                            val monthIndex = row * columns + column
                            val selected = monthIndex == month.month
                            Box(
                                modifier =
                                    Modifier.weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) RewindColors.MonthAccent
                                            else Color.Black.copy(alpha = 0.2f),
                                        )
                                        .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text =
                                        java.time.Month.of(monthIndex + 1)
                                            .getDisplayName(JavaTextStyle.SHORT_STANDALONE, locale),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color =
                                        if (selected) RewindColors.OnMonthAccent
                                        else Color.White.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }
                }
            }
        },
        detail = { space ->
            Row(verticalAlignment = Alignment.Bottom) {
                BigText(
                    text = hours.toString(),
                    color = RewindColors.MonthAccent,
                    maxFontSize = heightCappedSize(space.height, 0.2f, 120.sp),
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = pluralStringResource(R.plurals.rewind_hours_unit, hours),
                    style = MaterialTheme.typography.displaySmall,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                )
            }
            Text(
                text =
                    stringResource(
                        R.string.rewind_month_daily_fmt,
                        formatRuntimeSeconds(rewind.monthDailySeconds),
                    ),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 18.sp,
                lineHeight = 26.sp,
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.padding(top = 18.dp),
            )
        },
    )
}

@Composable
private fun MonthChartCard(
    rewind: AbsRewind,
    rhythm: RewindRhythm,
    monthIndex: Int,
    monthName: String,
) {
    val locale = Locale.getDefault()
    val total = rhythm.monthSeconds.sum().coerceAtLeast(1.0)
    val share = (rhythm.monthSeconds[monthIndex] / total * 100).roundToInt()
    val runnerUp =
        rhythm.monthSeconds.indices
            .filter { it != monthIndex && rhythm.monthSeconds[it] > 0 }
            .maxByOrNull { rhythm.monthSeconds[it] }
    RewindPage(
        background = RewindColors.Month,
        lead = { space ->
            Kicker(stringResource(R.string.rewind_month_kicker), RewindColors.MonthAccent)
            Headline(stringResource(R.string.rewind_month_title_fmt, monthName), fontSize = 44.sp)
            FlexGap(24.dp)
            HeroSlot(
                portraitHeight = (space.height * 0.36f).coerceIn(110.dp, 260.dp),
                reserve = MonthBarsLabelReserve,
            ) { barsHeight ->
                MonthBars(
                    monthSeconds = rhythm.monthSeconds,
                    highlight = monthIndex,
                    barColor = Color.Black.copy(alpha = 0.24f),
                    highlightColor = RewindColors.MonthAccent,
                    labelColor = Color.White.copy(alpha = 0.6f),
                    barsHeight = barsHeight,
                    peakLabel =
                        stringResource(
                            R.string.rewind_hours_compact_fmt,
                            (rhythm.monthSeconds[monthIndex] / 3600).roundToInt(),
                        ),
                )
            }
        },
        detail = {
            Text(
                text =
                    stringResource(
                        R.string.rewind_month_daily_fmt,
                        formatRuntimeSeconds(rewind.monthDailySeconds),
                    ),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 18.sp,
                lineHeight = 26.sp,
                color = Color.White.copy(alpha = 0.9f),
            )
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(stringResource(R.string.rewind_month_share_fmt, share))
                runnerUp?.let { index ->
                    StatChip(
                        stringResource(
                            R.string.rewind_month_second_fmt,
                            java.time.Month.of(index + 1)
                                .getDisplayName(JavaTextStyle.FULL_STANDALONE, locale),
                            stringResource(
                                R.string.rewind_hours_compact_fmt,
                                (rhythm.monthSeconds[index] / 3600).roundToInt(),
                            ),
                        ),
                    )
                }
            }
        },
    )
}

@Composable
private fun RhythmCard(rewind: AbsRewind) {
    val rhythm = rewind.rhythm ?: return
    val locale = Locale.getDefault()
    val counted by rememberEntrance()
    val daysText =
        pluralStringResource(R.plurals.rewind_rhythm_days, rhythm.activeDays, rhythm.activeDays)
    val title = stringResource(R.string.rewind_rhythm_title_fmt, daysText)
    val highlightStart = title.indexOf(daysText)
    val annotatedTitle = buildAnnotatedString {
        append(title)
        if (highlightStart >= 0) {
            addStyle(
                SpanStyle(color = RewindColors.RhythmAccent),
                highlightStart,
                highlightStart + daysText.length,
            )
        }
    }
    RewindPage(
        background = RewindColors.Rhythm,
        lead = { space ->
            val twoPane = LocalRewindTwoPane.current
            Kicker(stringResource(R.string.rewind_rhythm_kicker), RewindColors.RhythmAccent)
            Text(
                text = annotatedTitle,
                style = MaterialTheme.typography.displaySmall,
                fontSize = if (twoPane) 40.sp * LANDSCAPE_TEXT_SCALE else 40.sp,
                lineHeight = 1.04.em,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.03).em,
                color = Color.White,
                modifier = Modifier.padding(top = if (twoPane) 10.dp else 18.dp),
            )
            if (!twoPane) {
                FlexGap(24.dp)
                WeekGrid(rhythm.weekLevels, RewindColors.RhythmAccent)
            }
            FlexGap(24.dp)
            Row {
                BigText(
                    text = (rhythm.longestStreak * counted).roundToInt().toString(),
                    color = RewindColors.RhythmAccent,
                    maxFontSize = heightCappedSize(space.height, 0.16f, 96.sp),
                    modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                )
                Text(
                    text = pluralStringResource(R.plurals.rewind_streak_unit, rhythm.longestStreak),
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(start = 12.dp).alignByBaseline(),
                )
            }
            Text(
                text = stringResource(R.string.rewind_streak_label),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 4.dp),
            )
        },
        detail = {
            if (LocalRewindTwoPane.current) {
                WeekGrid(rhythm.weekLevels, RewindColors.RhythmAccent)
                Spacer(modifier = Modifier.height(14.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (rhythm.topMonths.isNotEmpty()) {
                    val names =
                        rhythm.topMonths.map {
                            java.time.Month.of(it + 1)
                                .getDisplayName(JavaTextStyle.FULL_STANDALONE, locale)
                        }
                    RhythmStat(
                        value =
                            stringResource(
                                R.string.rewind_percent_fmt,
                                (rhythm.topMonthsShare * 100).roundToInt(),
                            ),
                        label =
                            if (names.size == 2) {
                                stringResource(
                                    R.string.rewind_rhythm_two_months_fmt,
                                    names[0],
                                    names[1],
                                )
                            } else {
                                stringResource(R.string.rewind_rhythm_one_month_fmt, names[0])
                            },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                RhythmStat(
                    value = formatRuntimeSeconds(rhythm.averagePerActiveDay),
                    label = stringResource(R.string.rewind_rhythm_average),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            rhythm.biggestDay?.let { day ->
                val dayText = remember(day) { formatDayMonth(day) }
                RhythmStat(
                    value = formatRuntimeSeconds(rhythm.biggestDaySeconds),
                    label = stringResource(R.string.rewind_rhythm_biggest_fmt, dayText),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            }
        },
    )
}

@Composable
private fun LongestCard(rewind: AbsRewind) {
    val book = rewind.longest ?: return
    val finishedOn = remember(book.finishedAt) { formatFinishedDate(book.finishedAt) }
    RewindPage(
        background = RewindColors.Longest,
        gap = 16.dp,
        lead = { space ->
            Kicker(stringResource(R.string.rewind_longest_kicker), RewindColors.LongestAccent)
            Headline(stringResource(R.string.rewind_longest_title), fontSize = 46.sp)
            FlexGap(32.dp)
            HeroSlot(
                portraitHeight = (space.height * 0.34f).coerceIn(140.dp, 260.dp),
                reserve = 16.dp,
            ) { height ->
                CoverFan(
                    urls = listOfNotNull(rewind.longestCoverUrl) + rewind.finishedCoverUrls,
                    height = height,
                ) {
                    FinishedBadge(
                        background = RewindColors.LongestAccent,
                        contentColor = RewindColors.OnLongestAccent,
                        modifier = Modifier.align(Alignment.BottomEnd).offset(14.dp, 14.dp),
                    )
                }
            }
        },
        detail = {
            book.title?.let { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfoPill(
                    stringResource(
                        R.string.rewind_longest_length_fmt,
                        formatRuntimeSeconds(book.duration),
                    ),
                )
                if (finishedOn != null) {
                    InfoPill(stringResource(R.string.rewind_longest_date_fmt, finishedOn))
                }
            }
        },
    )
}

private fun formatDayMonth(date: LocalDate): String {
    val locale = Locale.getDefault()
    val pattern = DateFormat.getBestDateTimePattern(locale, "dMMMM")
    return DateTimeFormatter.ofPattern(pattern, locale).format(date)
}

private fun formatFinishedDate(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return try {
        val date = Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate()
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, "dMMMM")
        DateTimeFormatter.ofPattern(pattern, locale).format(date)
    } catch (e: DateTimeException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}

@Composable
private fun GenresCard(rewind: AbsRewind) {
    val genres = rewind.genres
    RewindPage(
        background = RewindColors.Genres,
        gap = null,
        lead = {
            Kicker(stringResource(R.string.rewind_genres_kicker), RewindColors.GenresAccent)
            Headline(stringResource(R.string.rewind_genres_title), fontSize = 46.sp)
            genres.firstOrNull()?.let {
                AbsGenreBlock(rewind, 0, it, Modifier.padding(top = 36.dp))
            }
        },
        detail =
            if (genres.size < 2) null
            else {
                {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        genres.drop(1).forEachIndexed { index, genre ->
                            AbsGenreBlock(rewind, index + 1, genre, Modifier)
                        }
                    }
                }
            },
    )
}

@Composable
private fun AbsGenreBlock(
    rewind: AbsRewind,
    position: Int,
    genre: AbsYearGenre,
    modifier: Modifier,
) {
    val first = position == 0
    val covers = rewind.genreCovers[genre.genre].orEmpty()
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    if (first) RewindColors.GenresAccent else Color.White.copy(alpha = 0.1f),
                )
                .padding(horizontal = 22.dp, vertical = if (first) 20.dp else 16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = (position + 1).toString(),
                style = MaterialTheme.typography.displayMedium,
                fontSize = if (first) 60.sp else 46.sp,
                fontWeight = FontWeight.Black,
                color = if (first) RewindColors.OnGenresAccent else RewindColors.GenresAccent,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = genre.genre,
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = if (first) 22.sp else 19.sp,
                    lineHeight = if (first) 26.sp else 24.sp,
                    fontWeight = if (first) FontWeight.ExtraBold else FontWeight.Bold,
                    color = if (first) RewindColors.OnGenresAccent else Color.White,
                )
                Text(
                    text = formatRuntimeSeconds(genre.time),
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                        if (first) RewindColors.OnGenresAccent.copy(alpha = 0.8f)
                        else Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (!first && covers.isNotEmpty()) {
                CoverStack(covers.take(3), RewindColors.GenresStackBorder)
            }
        }
        if (first && covers.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(5) { slot ->
                    val url = covers.getOrNull(slot)
                    if (url != null) {
                        CoverTile(
                            url = url,
                            index = slot,
                            corner = 10.dp,
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FinaleCard(
    rewind: AbsRewind,
    covers: Map<String, ImageBitmap>?,
    onWatchAgain: () -> Unit,
    onShare: (GraphicsLayer) -> Unit,
    onSave: (GraphicsLayer) -> Unit,
    yourYearServerName: String?,
    onOpenYourYear: (() -> Unit)?,
) {
    val layer = rememberGraphicsLayer()
    val ready = covers != null
    val showLink = onOpenYourYear != null && yourYearServerName != null
    val controlsReserve = FinaleControlsReserve + if (showLink) LinkRowReserve else 0.dp
    val finaleTitle: @Composable () -> Unit = {
        Text(
            text = stringResource(R.string.rewind_finale_title_fmt, rewind.year),
            style = MaterialTheme.typography.headlineSmall,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
        )
    }
    RewindPage(
        background = RewindColors.Finale,
        gap = null,
        leadWeight = FINALE_LEAD_WEIGHT,
        lead = { space ->
            val twoPane = LocalRewindTwoPane.current
            if (!twoPane) {
                finaleTitle()
                Spacer(modifier = Modifier.height(16.dp))
            }
            val previewCard: @Composable (Dp) -> Unit = { previewWidth ->
                Box(
                    modifier =
                        Modifier.shadow(18.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(RewindColors.Intro),
                ) {
                    if (covers != null) {
                        RewindShareImagePreview(
                            width = previewWidth,
                            rewind = rewind,
                            covers = covers,
                        )
                        RewindShareImageRecorder(layer = layer, rewind = rewind, covers = covers)
                    } else {
                        Box(
                            modifier =
                                Modifier.width(previewWidth).height(previewWidth * (16f / 9f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = RewindColors.IntroAccent)
                        }
                    }
                }
            }
            if (twoPane || space.height >= MinPreviewHeight + controlsReserve) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = if (twoPane) Alignment.Center else Alignment.TopCenter,
                ) {
                    previewCard(min(maxHeight * (9f / 16f), maxWidth))
                }
            } else {
                Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    previewCard(min(MinPreviewHeight * (9f / 16f), space.width))
                }
            }
        },
        detail = {
            if (LocalRewindTwoPane.current) {
                finaleTitle()
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { onShare(layer) },
                    enabled = ready,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = RewindColors.IntroAccent,
                            contentColor = RewindColors.OnIntroAccent,
                        ),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.rewind_share),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
                Button(
                    onClick = { onSave(layer) },
                    enabled = ready,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.12f),
                            contentColor = Color.White,
                        ),
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_download),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.rewind_save),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            TextButton(
                onClick = onWatchAgain,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                modifier =
                    Modifier.align(Alignment.CenterHorizontally)
                        .padding(top = 6.dp)
                        .heightIn(min = 48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_rotate),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.rewind_watch_again),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (onOpenYourYear != null && yourYearServerName != null) {
                RewindLinkRow(
                    title = stringResource(R.string.rewind_link_title_fmt, yourYearServerName),
                    subtitle = stringResource(R.string.year_link_jellyfin_sub),
                    thumbnails = emptyList(),
                    onClick = onOpenYourYear,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
    )
}

private const val FINALE_LEAD_WEIGHT = 0.35f
