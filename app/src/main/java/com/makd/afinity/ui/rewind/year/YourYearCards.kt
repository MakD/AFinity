package com.makd.afinity.ui.rewind.year

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.ui.components.formatRuntimeSeconds
import com.makd.afinity.ui.rewind.BigText
import com.makd.afinity.ui.rewind.CoverTile
import com.makd.afinity.ui.rewind.CoverWall
import com.makd.afinity.ui.rewind.FlexGap
import com.makd.afinity.ui.rewind.Headline
import com.makd.afinity.ui.rewind.HeroSlot
import com.makd.afinity.ui.rewind.Kicker
import com.makd.afinity.ui.rewind.LandscapeBottomPadding
import com.makd.afinity.ui.rewind.LandscapeChromeSpace
import com.makd.afinity.ui.rewind.LandscapeSidePadding
import com.makd.afinity.ui.rewind.LocalRewindTwoPane
import com.makd.afinity.ui.rewind.PageSidePadding
import com.makd.afinity.ui.rewind.PageTopGap
import com.makd.afinity.ui.rewind.RewindChromeSpace
import com.makd.afinity.ui.rewind.RewindLinkRow
import com.makd.afinity.ui.rewind.RewindLockup
import com.makd.afinity.ui.rewind.RewindMaxWidth
import com.makd.afinity.ui.rewind.RewindPage
import com.makd.afinity.ui.rewind.ShareRing
import com.makd.afinity.ui.rewind.StatChip
import com.makd.afinity.ui.rewind.heightCappedSize
import com.makd.afinity.ui.rewind.isRewindLandscape
import com.makd.afinity.ui.rewind.rememberEntrance
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

internal object YearColors {
    val Intro = Color(0xFF1B1530)
    val IntroAccent = Color(0xFFD0BCFF)
    val OnIntroAccent = Color(0xFF21005D)
    val Hours = Color(0xFF1E3B2C)
    val HoursAccent = Color(0xFFB7F0C8)
    val OnHoursAccent = Color(0xFF00391E)
    val Shows = Color(0xFF7A3D10)
    val ShowsAccent = Color(0xFFFFDCC2)
    val OnShowsAccent = Color(0xFF5C2400)
    val ShowsName = Color(0xFFFFE9DA)
    val Movies = Color(0xFF1C2C52)
    val MoviesAccent = Color(0xFFB2C5FF)
    val OnMoviesAccent = Color(0xFF002A78)
    val Decades = Color(0xFF2E3A12)
    val DecadesAccent = Color(0xFFD6EE9A)
    val Face = Color(0xFF3B1F45)
    val FaceAccent = Color(0xFFF0B8FF)
    val FaceName = Color(0xFFFCE3FF)
    val Artist = Color(0xFF17423E)
    val ArtistAccent = Color(0xFF8DF0E0)
    val OnArtistAccent = Color(0xFF00382F)
    val ArtistName = Color(0xFFC9FFF6)
    val Songs = Color(0xFF5B2333)
    val SongsAccent = Color(0xFFFFB1C1)
    val SongsName = Color(0xFFFFD9E0)
    val OnSongsAccent = Color(0xFF5B1129)
    val Genres = Color(0xFF33224F)
    val GenresAccent = Color(0xFFE8C6FF)
    val OnGenresAccent = Color(0xFF2E004E)
    val GenresStackBorder = Color(0xFF3E2D5C)
    val Forgotten = Color(0xFF141218)
    val ForgottenAccent = Color(0xFFEFB8C8)
    val OnForgottenAccent = Color(0xFF492532)
    val Requests = Color(0xFF3D2A0A)
    val RequestsAccent = Color(0xFFFFD98C)
    val Audiobooks = Color(0xFF4F378B)
    val AudiobooksAccent = Color(0xFFEADDFF)
    val Dark = Color(0xFF141218)
}

private val YearWallTile = 120.dp
private val MinPreviewHeight = 300.dp
private val FinaleControlsReserve = 180.dp
private const val MS_PER_HOUR = 3_600_000L

internal fun YearCard.accent(): Color =
    when (this) {
        YearCard.INTRO,
        YearCard.ACROSS,
        YearCard.FINALE -> YearColors.IntroAccent
        YearCard.HOURS,
        YearCard.FINISHED -> YearColors.HoursAccent
        YearCard.TOP_SHOW -> YearColors.ShowsAccent
        YearCard.MOVIES -> YearColors.MoviesAccent
        YearCard.DECADES -> YearColors.DecadesAccent
        YearCard.FACE -> YearColors.FaceAccent
        YearCard.ARTIST -> YearColors.ArtistAccent
        YearCard.SONGS -> YearColors.SongsAccent
        YearCard.GENRES -> YearColors.GenresAccent
        YearCard.FORGOTTEN -> YearColors.ForgottenAccent
        YearCard.REQUESTS -> YearColors.RequestsAccent
        YearCard.AUDIOBOOKS -> YearColors.AudiobooksAccent
    }

@Composable
internal fun YearCardContent(
    card: YearCard,
    year: YourYear,
    onStart: () -> Unit,
    onWatchAgain: () -> Unit,
    shareCovers: Map<String, ImageBitmap>?,
    onShare: (GraphicsLayer) -> Unit,
    onSave: (GraphicsLayer) -> Unit,
    onOpenAudiobooks: (() -> Unit)?,
    onPlayForgotten: (() -> Unit)?,
) {
    when (card) {
        YearCard.INTRO -> IntroCard(year, onStart)
        YearCard.HOURS -> HoursCard(year)
        YearCard.TOP_SHOW -> TopShowCard(year)
        YearCard.FINISHED -> FinishedCard(year)
        YearCard.MOVIES -> MoviesCard(year)
        YearCard.DECADES -> DecadesCard(year)
        YearCard.FACE -> FaceCard(year)
        YearCard.ARTIST -> ArtistCard(year)
        YearCard.SONGS -> SongsCard(year)
        YearCard.GENRES -> GenresCard(year)
        YearCard.FORGOTTEN -> ForgottenCard(year, onPlayForgotten)
        YearCard.REQUESTS -> RequestsCard(year)
        YearCard.AUDIOBOOKS -> AudiobooksCard(year, onOpenAudiobooks)
        YearCard.ACROSS -> AcrossCard(year)
        YearCard.FINALE -> FinaleCard(year, shareCovers, onWatchAgain, onShare, onSave)
    }
}

internal fun hoursOf(ms: Long): Int = (ms / MS_PER_HOUR).toInt()

internal fun formatDayMonth(epochMs: Long): String {
    val locale = Locale.getDefault()
    val pattern = DateFormat.getBestDateTimePattern(locale, "dMMMM")
    val date = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    return DateTimeFormatter.ofPattern(pattern, locale).format(date)
}

@Composable
internal fun YearPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.22f))
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = Color.White.copy(alpha = 0.65f),
        )
        Spacer(modifier = Modifier.height(14.dp))
        content()
    }
}

internal data class RankedRow(
    val name: String,
    val value: String,
    val imageUrl: String?,
)

@Composable
internal fun RankedTextList(
    title: String,
    rows: List<RankedRow>,
    firstRank: Int?,
    accent: Color,
    poster: Boolean = false,
    round: Boolean = false,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.22f))
                .padding(vertical = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp),
        )
        rows.forEachIndexed { position, row ->
            if (position > 0) {
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.padding(start = 64.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (firstRank != null) {
                    Text(
                        text = (firstRank + position).toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = accent,
                        modifier = Modifier.widthIn(min = 28.dp),
                    )
                }
                CoverTile(
                    url = row.imageUrl,
                    index = position + 1,
                    corner = if (round) 18.dp else 8.dp,
                    modifier =
                        if (poster) Modifier.width(26.dp).aspectRatio(2f / 3f)
                        else Modifier.size(36.dp),
                )
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = row.value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun IntroCard(year: YourYear, onStart: () -> Unit) {
    val recap = year.recap
    val hours = hoursOf(recap.jellyfinMs)
    val counts =
        listOfNotNull(
                recap.episodes
                    .takeIf { it > 0 }
                    ?.let { pluralStringResource(R.plurals.year_intro_episodes, it, it) },
                recap.movies
                    .takeIf { it > 0 }
                    ?.let { pluralStringResource(R.plurals.year_intro_movies, it, it) },
                recap.songs
                    .takeIf { it > 0 }
                    ?.let { pluralStringResource(R.plurals.year_intro_songs, it, it) },
            )
            .joinToString(", ")
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(YearColors.Intro)) {
        val pageHeight = maxHeight
        val landscape = isRewindLandscape(maxWidth, maxHeight)
        val wallWidth = (if (landscape) maxWidth * 0.55f else maxWidth) + YearWallTile * 2
        val wallHeight = if (landscape) maxHeight else maxHeight * 0.66f
        Box(
            modifier =
                Modifier.fillMaxWidth(if (landscape) 0.55f else 1f)
                    .height(wallHeight)
                    .clipToBounds(),
        ) {
            CoverWall(
                urls = year.wall.map { it.url },
                columns = ceil(wallWidth / YearWallTile).toInt().coerceAtLeast(5),
                rows = ceil((wallHeight + YearWallTile * 2) / YearWallTile).toInt(),
                modifier =
                    Modifier.align(Alignment.TopCenter)
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .requiredWidth(wallWidth)
                        .offset(y = -YearWallTile / 3)
                        .graphicsLayer { rotationZ = -14f },
            )
            Box(
                modifier =
                    Modifier.matchParentSize()
                        .background(
                            if (landscape) {
                                Brush.horizontalGradient(
                                    0f to YearColors.Intro.copy(alpha = 0.1f),
                                    0.6f to YearColors.Intro.copy(alpha = 0.45f),
                                    1f to YearColors.Intro,
                                )
                            } else {
                                Brush.verticalGradient(
                                    0f to YearColors.Intro.copy(alpha = 0.1f),
                                    0.6f to YearColors.Intro.copy(alpha = 0.45f),
                                    1f to YearColors.Intro,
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
            Kicker(
                year.serverName.uppercase(LocalLocale.current.platformLocale),
                YearColors.IntroAccent,
            )
            Text(
                text = stringResource(R.string.rewind_intro_title_fmt, recap.year),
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
                color = YearColors.IntroAccent,
            )
            if (counts.isNotEmpty()) {
                Text(
                    text =
                        stringResource(
                            R.string.year_intro_body_fmt,
                            pluralStringResource(R.plurals.rewind_hours_count, hours, hours),
                            counts,
                        ),
                    style = MaterialTheme.typography.bodyLarge,
                    fontSize = if (landscape) 15.sp else 18.sp,
                    lineHeight = if (landscape) 21.sp else 26.sp,
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.padding(top = if (landscape) 10.dp else 18.dp),
                )
            }
            recap.memorySince?.let { since ->
                Box(modifier = Modifier.padding(top = if (landscape) 10.dp else 16.dp)) {
                    StatChip(
                        stringResource(R.string.year_estimated_since_fmt, formatDayMonth(since)),
                    )
                }
            }
            Button(
                onClick = onStart,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = YearColors.IntroAccent,
                        contentColor = YearColors.OnIntroAccent,
                    ),
                modifier =
                    Modifier.padding(top = if (landscape) 14.dp else 28.dp).heightIn(min = 56.dp),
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
private fun HoursCard(year: YourYear) {
    val recap = year.recap
    val hours = hoursOf(recap.jellyfinMs)
    val totalSeconds = recap.jellyfinMs / 1000
    val days = (totalSeconds / 86_400).toInt()
    val dayHours = ((totalSeconds % 86_400) / 3600).toInt()
    val titles = recap.episodes + recap.movies + recap.songs
    val entrance by rememberEntrance()
    Box(modifier = Modifier.fillMaxSize().background(YearColors.Hours).clipToBounds()) {
        Box(
            modifier =
                Modifier.align(Alignment.TopEnd)
                    .offset(x = 120.dp, y = 140.dp)
                    .size(420.dp)
                    .border(56.dp, YearColors.HoursAccent.copy(alpha = 0.16f), CircleShape),
        )
        val since = recap.memorySince
        RewindPage(
            background = Color.Transparent,
            lead = { space ->
                Kicker(stringResource(R.string.year_hours_kicker), YearColors.HoursAccent)
                Text(
                    text = stringResource(R.string.year_hours_lead),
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
                    color = YearColors.HoursAccent,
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
                    StatChip(pluralStringResource(R.plurals.year_titles, titles, titles))
                }
            },
            detail =
                if (since == null) null
                else {
                    {
                        YearPanel(title = stringResource(R.string.year_hours_source_title)) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.year_hours_source_body_fmt,
                                        year.serverName,
                                        formatDayMonth(since),
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                },
        )
    }
}

@Composable
private fun RequestsCard(year: YourYear) {
    val requests = year.recap.requests ?: return
    val share = if (requests.total > 0) requests.arrived.toFloat() / requests.total else 0f
    RewindPage(
        background = YearColors.Requests,
        gap = null,
        lead = { space ->
            Kicker(stringResource(R.string.year_requests_kicker), YearColors.RequestsAccent)
            Headline(
                pluralStringResource(R.plurals.year_requests_title, requests.total, requests.total),
                fontSize = 44.sp,
            )
            FlexGap(20.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ShareRing(
                    share = share,
                    accent = YearColors.RequestsAccent,
                    modifier = Modifier.size(110.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    BigText(
                        text = requests.arrived.toString(),
                        color = YearColors.RequestsAccent,
                        maxFontSize = heightCappedSize(space.height, 0.15f, 96.sp),
                    )
                    Text(
                        text = stringResource(R.string.year_requests_arrived_fmt, year.serverName),
                        style = MaterialTheme.typography.titleLarge,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        },
        detail = {
            FlowRow(
                modifier = Modifier.padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (requests.onTheWay > 0) {
                    StatChip(
                        pluralStringResource(
                            R.plurals.year_requests_on_way,
                            requests.onTheWay,
                            requests.onTheWay,
                        ),
                    )
                }
                requests.fastestMs?.let {
                    StatChip(
                        stringResource(
                            R.string.year_requests_fastest_fmt,
                            formatRuntimeSeconds(it / 1000.0),
                        ),
                    )
                }
            }
            if (requests.arrivedItemIds.isNotEmpty()) {
                FlexGap(24.dp)
                YearPanel(title = stringResource(R.string.year_requests_first)) {
                    PosterRow(ids = requests.arrivedItemIds, images = year.images)
                }
            }
        },
    )
}

@Composable
internal fun PosterRow(ids: List<String>, images: YearImages, count: Int = 5) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { slot ->
            val id = ids.getOrNull(slot)
            if (id != null) {
                CoverTile(
                    url = images.item(id),
                    index = slot,
                    corner = 8.dp,
                    modifier = Modifier.weight(1f).aspectRatio(2f / 3f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AudiobooksCard(year: YourYear, onOpenAudiobooks: (() -> Unit)?) {
    val books = year.recap.audiobooks ?: return
    val hours = hoursOf(books.bookMs + books.podcastMs)
    val covers = books.coverIds.mapNotNull { year.images.abs(it) }
    val entrance by rememberEntrance()
    Box(modifier = Modifier.fillMaxSize().background(YearColors.Audiobooks).clipToBounds()) {
        Box(
            modifier =
                Modifier.align(Alignment.TopEnd)
                    .offset(x = 120.dp, y = 140.dp)
                    .size(420.dp)
                    .border(56.dp, YearColors.AudiobooksAccent.copy(alpha = 0.16f), CircleShape),
        )
        RewindPage(
            background = Color.Transparent,
            lead = { space ->
                Kicker(stringResource(R.string.year_audiobooks_kicker), YearColors.AudiobooksAccent)
                Text(
                    text = stringResource(R.string.year_audiobooks_lead),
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
                    color = YearColors.AudiobooksAccent,
                    maxFontSize = heightCappedSize(space.height, 0.22f, 150.sp),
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
                    StatChip(
                        stringResource(
                            R.string.rewind_card_books_fmt,
                            books.booksListened,
                            books.booksFinished,
                        ),
                    )
                    books.topAuthor?.let {
                        StatChip(stringResource(R.string.year_audiobooks_mostly_fmt, it))
                    }
                }
            },
            detail =
                if (covers.isEmpty() && onOpenAudiobooks == null) null
                else {
                    {
                        if (covers.isNotEmpty()) {
                            YearPanel(
                                title =
                                    stringResource(
                                        R.string.year_audiobooks_covers_fmt,
                                        year.recap.year,
                                    ),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        if (onOpenAudiobooks != null) {
                            if (covers.isNotEmpty()) FlexGap(24.dp)
                            RewindLinkRow(
                                title =
                                    stringResource(
                                        R.string.rewind_link_title_fmt,
                                        stringResource(R.string.service_name_audiobookshelf),
                                    ),
                                subtitle = stringResource(R.string.year_link_audiobooks_sub),
                                thumbnails = covers,
                                onClick = onOpenAudiobooks,
                            )
                        }
                    }
                },
        )
    }
}

private data class SourcePart(
    val label: String,
    val ms: Long,
    val color: Color,
    val onColor: Color,
    @DrawableRes val icon: Int,
    val estimate: Boolean,
)

@Composable
private fun AcrossCard(year: YourYear) {
    val recap = year.recap
    val books = recap.audiobooks
    val parts =
        listOf(
                SourcePart(
                    stringResource(R.string.year_part_movies),
                    recap.movieMs,
                    YearColors.MoviesAccent,
                    YearColors.OnMoviesAccent,
                    R.drawable.ic_movie,
                    true,
                ),
                SourcePart(
                    stringResource(R.string.year_part_shows),
                    recap.showMs,
                    YearColors.ShowsAccent,
                    YearColors.OnShowsAccent,
                    R.drawable.ic_device_tv,
                    true,
                ),
                SourcePart(
                    stringResource(R.string.year_part_music),
                    recap.musicMs,
                    YearColors.ArtistAccent,
                    YearColors.OnArtistAccent,
                    R.drawable.ic_tabler_music,
                    true,
                ),
                SourcePart(
                    stringResource(R.string.rewind_mix_audiobooks),
                    books?.bookMs ?: 0L,
                    YearColors.IntroAccent,
                    YearColors.OnIntroAccent,
                    R.drawable.ic_book_audio,
                    false,
                ),
                SourcePart(
                    stringResource(R.string.rewind_mix_podcasts),
                    books?.podcastMs ?: 0L,
                    YearColors.ForgottenAccent,
                    YearColors.OnForgottenAccent,
                    R.drawable.ic_apple_podcast,
                    false,
                ),
            )
            .filter { it.ms > 0L }
    val total = parts.sumOf { it.ms }.coerceAtLeast(1L)
    val largest = parts.maxOfOrNull { it.ms }?.coerceAtLeast(1L) ?: 1L
    val totalHours = hoursOf(total)
    val grow by rememberEntrance(delayMillis = 250L)
    RewindPage(
        background = YearColors.Dark,
        lead = {
            Kicker(stringResource(R.string.year_across_kicker), YearColors.IntroAccent)
            Headline(
                stringResource(
                    R.string.year_across_title_fmt,
                    pluralStringResource(R.plurals.rewind_hours_count, totalHours, totalHours),
                ),
                fontSize = 40.sp,
            )
            Text(
                text = stringResource(R.string.year_across_note),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 14.dp),
            )
        },
        detail = { space ->
            HeroSlot(portraitHeight = (space.height * 0.4f).coerceIn(150.dp, 300.dp)) { barsHeight
                ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(barsHeight),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    parts.forEach { part ->
                        val fraction = (part.ms.toFloat() / largest * grow).coerceIn(0.18f, 1f)
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.rewind_percent_fmt,
                                        (part.ms * 100 / total).toInt(),
                                    ),
                                style = MaterialTheme.typography.titleLarge,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = part.color,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .fillMaxHeight(fraction)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            if (part.estimate) part.color.copy(alpha = 0.3f)
                                            else part.color,
                                        ),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Icon(
                                    painter = painterResource(part.icon),
                                    contentDescription = null,
                                    tint = if (part.estimate) part.color else part.onColor,
                                    modifier = Modifier.padding(top = 12.dp).size(24.dp),
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.padding(top = 10.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                parts.forEach { part ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = part.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text =
                                stringResource(R.string.rewind_hours_compact_fmt, hoursOf(part.ms)),
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun FinaleCard(
    year: YourYear,
    covers: Map<String, ImageBitmap>?,
    onWatchAgain: () -> Unit,
    onShare: (GraphicsLayer) -> Unit,
    onSave: (GraphicsLayer) -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val ready = covers != null
    val finaleTitle: @Composable () -> Unit = {
        Text(
            text = stringResource(R.string.rewind_finale_title_fmt, year.recap.year),
            style = MaterialTheme.typography.headlineSmall,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
        )
    }
    RewindPage(
        background = YearColors.Dark,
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
                            .background(YearColors.Intro),
                ) {
                    if (covers != null) {
                        YearShareImagePreview(width = previewWidth, year = year, covers = covers)
                        YearShareImageRecorder(layer = layer, year = year, covers = covers)
                    } else {
                        Box(
                            modifier = Modifier.size(previewWidth, previewWidth * (16f / 9f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = YearColors.IntroAccent)
                        }
                    }
                }
            }
            if (twoPane || space.height >= MinPreviewHeight + FinaleControlsReserve) {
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
                            containerColor = YearColors.IntroAccent,
                            contentColor = YearColors.OnIntroAccent,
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
        },
    )
}

private const val FINALE_LEAD_WEIGHT = 0.35f
