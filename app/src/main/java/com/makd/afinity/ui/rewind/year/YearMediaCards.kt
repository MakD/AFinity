package com.makd.afinity.ui.rewind.year

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.history.recap.RecapTitle
import com.makd.afinity.ui.rewind.BigText
import com.makd.afinity.ui.rewind.CoverFan
import com.makd.afinity.ui.rewind.CoverTile
import com.makd.afinity.ui.rewind.FinishedBadge
import com.makd.afinity.ui.rewind.FlexGap
import com.makd.afinity.ui.rewind.Headline
import com.makd.afinity.ui.rewind.HeroSlot
import com.makd.afinity.ui.rewind.Kicker
import com.makd.afinity.ui.rewind.RewindPage
import com.makd.afinity.ui.rewind.RhythmStat
import com.makd.afinity.ui.rewind.ShareRing
import com.makd.afinity.ui.rewind.StatChip
import com.makd.afinity.ui.rewind.rememberEntrance

@Composable
internal fun TopShowCard(year: YourYear) {
    val recap = year.recap
    val top = recap.topShows.firstOrNull() ?: return
    val share = if (recap.episodes > 0) top.episodes.toFloat() / recap.episodes else 0f
    val fan by rememberEntrance(delayMillis = 200L)
    val others = recap.topShows.drop(1).take(3)
    RewindPage(
        background = YearColors.Shows,
        gap = 28.dp,
        lead = { space ->
            Kicker(stringResource(R.string.year_show_kicker), YearColors.ShowsAccent)
            Headline(stringResource(R.string.year_show_title), fontSize = 36.sp)
            FlexGap(20.dp)
            HeroSlot(
                portraitHeight = (space.height * 0.26f).coerceIn(100.dp, 200.dp),
                reserve = 12.dp,
            ) { posterHeight ->
                Box(
                    modifier = Modifier.fillMaxWidth().height(posterHeight),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    recap.topShows.drop(1).take(2).forEachIndexed { index, show ->
                        val side = if (index == 0) -1f else 1f
                        CoverTile(
                            url = year.images.item(show.seriesId),
                            index = index + 2,
                            corner = 10.dp,
                            modifier =
                                Modifier.height(posterHeight * 0.85f)
                                    .aspectRatio(2f / 3f)
                                    .graphicsLayer {
                                        translationX = side * posterHeight.toPx() * 0.42f * fan
                                        translationY = posterHeight.toPx() * 0.06f * fan
                                        rotationZ = side * 7f * fan
                                        alpha = fan
                                    }
                                    .shadow(12.dp, RoundedCornerShape(10.dp)),
                        )
                    }
                    CoverTile(
                        url = year.images.item(top.seriesId),
                        index = 1,
                        corner = 12.dp,
                        modifier =
                            Modifier.height(posterHeight)
                                .aspectRatio(2f / 3f)
                                .shadow(16.dp, RoundedCornerShape(12.dp)),
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                ShareRing(
                    share = share,
                    accent = YearColors.ShowsAccent,
                    modifier = Modifier.size(88.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    BigText(
                        text = top.name,
                        color = YearColors.ShowsName,
                        maxFontSize = 34.sp,
                        maxLines = 3,
                    )
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.year_episodes_this_year,
                                top.episodes,
                                top.episodes,
                            ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontSize = 17.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        detail =
            if (others.isEmpty()) null
            else {
                {
                    RankedTextList(
                        title = stringResource(R.string.rewind_author_more),
                        rows =
                            others.map {
                                RankedRow(
                                    name = it.name,
                                    value =
                                        pluralStringResource(
                                            R.plurals.year_intro_episodes,
                                            it.episodes,
                                            it.episodes,
                                        ),
                                    imageUrl = year.images.item(it.seriesId),
                                )
                            },
                        firstRank = 2,
                        accent = YearColors.ShowsAccent,
                        poster = true,
                    )
                }
            },
    )
}

private const val FAN_COVERS = 5

@Composable
internal fun FinishedCard(year: YourYear) {
    val finished = year.recap.finished ?: return
    val first = finished.ended.firstOrNull()
    val others = finished.ended.drop(1).take(2)
    RewindPage(
        background = YearColors.Hours,
        gap = null,
        lead = { space ->
            Kicker(stringResource(R.string.year_finished_kicker), YearColors.HoursAccent)
            Headline(
                if (finished.ended.isNotEmpty()) {
                    pluralStringResource(
                        R.plurals.year_finished_title,
                        finished.ended.size,
                        finished.ended.size,
                    )
                } else {
                    stringResource(R.string.year_finished_none_title)
                },
                fontSize = 40.sp,
            )
            if (first != null) {
                FlexGap(24.dp)
                HeroSlot(
                    portraitHeight = (space.height * 0.32f).coerceIn(150.dp, 260.dp),
                    reserve = 16.dp,
                ) { height ->
                    CoverFan(
                        urls =
                            finished.ended.take(FAN_COVERS).map { year.images.item(it.seriesId) },
                        height = height,
                        aspectRatio = 2f / 3f,
                    ) {
                        FinishedBadge(
                            background = YearColors.HoursAccent,
                            contentColor = YearColors.OnHoursAccent,
                            modifier = Modifier.align(Alignment.BottomEnd).offset(26.dp, 14.dp),
                        )
                    }
                }
            }
        },
        detail = {
            if (first != null) {
                if (finished.ended.size > 1) {
                    Text(
                        text = stringResource(R.string.year_finished_longest),
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        color = YearColors.HoursAccent,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Text(
                    text = first.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = if (finished.ended.size > 1) 4.dp else 8.dp),
                )
            }
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (first != null && first.episodes > 0) {
                    StatChip(
                        pluralStringResource(
                            R.plurals.year_intro_episodes,
                            first.episodes,
                            first.episodes,
                        ),
                    )
                }
                if (finished.caughtUp > 0) {
                    StatChip(
                        pluralStringResource(
                            R.plurals.year_caught_up,
                            finished.caughtUp,
                            finished.caughtUp,
                        ),
                    )
                }
            }
            if (others.isNotEmpty()) {
                FlexGap(24.dp)
                RankedTextList(
                    title = stringResource(R.string.year_finished_more),
                    rows =
                        others.map {
                            RankedRow(
                                name = it.name,
                                value =
                                    pluralStringResource(
                                        R.plurals.year_intro_episodes,
                                        it.episodes,
                                        it.episodes,
                                    ),
                                imageUrl = year.images.item(it.seriesId),
                            )
                        },
                    firstRank = null,
                    accent = YearColors.HoursAccent,
                    poster = true,
                )
            }
        },
    )
}

@Composable
internal fun MoviesCard(year: YourYear) {
    val recap = year.recap
    RewindPage(
        background = YearColors.Movies,
        gap = null,
        lead = {
            Kicker(stringResource(R.string.year_movies_kicker), YearColors.MoviesAccent)
            Headline(
                pluralStringResource(R.plurals.year_movies_title, recap.movies, recap.movies),
                fontSize = 46.sp,
            )
            Text(
                text = stringResource(R.string.year_movies_note),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 12.dp),
            )
            recap.topMovies.firstOrNull()?.let {
                MovieRow(year, 0, it, Modifier.padding(top = 28.dp))
            }
        },
        detail =
            if (recap.topMovies.size < 2) null
            else {
                {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        recap.topMovies.drop(1).forEachIndexed { index, movie ->
                            MovieRow(year, index + 1, movie, Modifier)
                        }
                    }
                }
            },
    )
}

@Composable
private fun MovieRow(year: YourYear, position: Int, movie: RecapTitle, modifier: Modifier) {
    val first = position == 0
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    if (first) YearColors.MoviesAccent else Color.White.copy(alpha = 0.1f),
                )
                .padding(
                    horizontal = 20.dp,
                    vertical = if (first) 18.dp else 14.dp,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = (position + 1).toString(),
            style = MaterialTheme.typography.displayMedium,
            fontSize = if (first) 60.sp else 40.sp,
            fontWeight = FontWeight.Black,
            color = if (first) YearColors.OnMoviesAccent else YearColors.MoviesAccent,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = movie.name,
                style = MaterialTheme.typography.titleLarge,
                fontSize = if (first) 22.sp else 19.sp,
                fontWeight = if (first) FontWeight.ExtraBold else FontWeight.Bold,
                color = if (first) YearColors.OnMoviesAccent else Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    pluralStringResource(
                        R.plurals.year_plays_ever,
                        movie.plays,
                        movie.plays,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (first) YearColors.OnMoviesAccent.copy(alpha = 0.8f)
                    else Color.White.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        CoverTile(
            url = year.images.item(movie.itemId, movie.imageTag),
            index = position,
            corner = if (first) 10.dp else 6.dp,
            modifier = Modifier.width(if (first) 66.dp else 34.dp).aspectRatio(2f / 3f),
        )
    }
}

@Composable
internal fun DecadesCard(year: YourYear) {
    val recap = year.recap
    val peak = recap.decades.maxByOrNull { it.count } ?: return
    val highlight = recap.decades.indexOf(peak)
    val grow by rememberEntrance(delayMillis = 250L)
    RewindPage(
        background = YearColors.Decades,
        lead = { space ->
            Kicker(stringResource(R.string.year_decades_kicker), YearColors.DecadesAccent)
            Headline(
                stringResource(
                    R.string.year_decades_title_fmt,
                    stringResource(R.string.year_decade_label_fmt, peak.startYear),
                ),
                fontSize = 44.sp,
            )
            FlexGap(24.dp)
            HeroSlot(portraitHeight = (space.height * 0.34f).coerceIn(110.dp, 250.dp)) { barsHeight
                ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(barsHeight),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    recap.decades.forEachIndexed { index, decade ->
                        val selected = index == highlight
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            if (selected) {
                                Text(
                                    text = decade.count.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black,
                                    color = YearColors.DecadesAccent,
                                    maxLines = 1,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                            }
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .fillMaxHeight(
                                            (decade.count.toFloat() / peak.count * grow).coerceIn(
                                                0.04f,
                                                1f,
                                            ),
                                        )
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 8.dp,
                                                topEnd = 8.dp,
                                                bottomStart = 3.dp,
                                                bottomEnd = 3.dp,
                                            ),
                                        )
                                        .background(
                                            if (selected) YearColors.DecadesAccent
                                            else Color.Black.copy(alpha = 0.24f),
                                        ),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                recap.decades.forEachIndexed { index, decade ->
                    Text(
                        text =
                            stringResource(R.string.year_decade_short_fmt, decade.startYear % 100),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color =
                            if (index == highlight) YearColors.DecadesAccent
                            else Color.White.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        detail = {
            recap.averageYear?.let {
                Text(
                    text = stringResource(R.string.year_decades_average_fmt, it),
                    style = MaterialTheme.typography.bodyLarge,
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                recap.oldest?.let { oldest ->
                    RhythmStat(
                        value = oldest.year?.toString().orEmpty(),
                        label = stringResource(R.string.year_oldest_fmt, oldest.name),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                if (recap.fromThisYear > 0) {
                    RhythmStat(
                        value = recap.fromThisYear.toString(),
                        label = stringResource(R.string.year_from_this_year),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        },
    )
}

@Composable
internal fun FaceCard(year: YourYear) {
    val face = year.recap.face ?: return
    RewindPage(
        background = YearColors.Face,
        gap = null,
        lead = { space ->
            Kicker(stringResource(R.string.year_face_kicker), YearColors.FaceAccent)
            Headline(stringResource(R.string.year_face_title), fontSize = 32.sp)
            HeroSlot(
                portraitHeight = (space.height * 0.2f).coerceIn(88.dp, 176.dp),
                reserve = 40.dp,
            ) { height ->
                val portrait = height.coerceAtMost(space.width * 0.6f)
                Box(
                    modifier =
                        Modifier.padding(top = 24.dp)
                            .size(portrait + 16.dp)
                            .border(4.dp, YearColors.FaceAccent, CircleShape)
                            .padding(8.dp),
                ) {
                    CoverTile(
                        url = year.images.item(face.top.id, face.top.imageTag),
                        index = 3,
                        corner = portrait / 2,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    )
                }
            }
            BigText(
                text = face.top.name,
                color = YearColors.FaceName,
                maxFontSize = 40.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            )
            Text(
                text =
                    pluralStringResource(
                        R.plurals.year_face_count,
                        face.top.titles,
                        face.top.titles,
                    ),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 17.sp,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
            Spacer(modifier = Modifier.height(20.dp))
        },
        detail = {
            PosterRow(ids = face.titleIds, images = year.images, count = 6)
            if (face.others.isNotEmpty()) {
                FlexGap(24.dp)
                RankedTextList(
                    title = stringResource(R.string.year_face_more),
                    rows =
                        face.others.map {
                            RankedRow(
                                name = it.name,
                                value =
                                    pluralStringResource(
                                        R.plurals.year_titles,
                                        it.titles,
                                        it.titles,
                                    ),
                                imageUrl = year.images.item(it.id, it.imageTag),
                            )
                        },
                    firstRank = 2,
                    accent = YearColors.FaceAccent,
                    round = true,
                )
            }
        },
    )
}
