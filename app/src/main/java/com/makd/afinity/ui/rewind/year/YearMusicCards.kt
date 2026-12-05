package com.makd.afinity.ui.rewind.year

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R
import com.makd.afinity.data.history.recap.RecapGenre
import com.makd.afinity.data.history.recap.RecapSong
import com.makd.afinity.ui.rewind.BigText
import com.makd.afinity.ui.rewind.CoverFan
import com.makd.afinity.ui.rewind.CoverTile
import com.makd.afinity.ui.rewind.FlexGap
import com.makd.afinity.ui.rewind.Headline
import com.makd.afinity.ui.rewind.HeroSlot
import com.makd.afinity.ui.rewind.Kicker
import com.makd.afinity.ui.rewind.RewindPage
import com.makd.afinity.ui.rewind.WaveHeights
import com.makd.afinity.ui.rewind.heightCappedSize
import kotlin.math.PI
import kotlin.math.sin

private val MaxWaveHeight = 140.dp

private fun YourYear.songCover(song: RecapSong): String =
    images.item(song.albumId ?: song.itemId, if (song.albumId == null) song.imageTag else null)

@Composable
private fun songByline(song: RecapSong): String {
    val plays = pluralStringResource(R.plurals.year_plays_ever, song.plays, song.plays)
    return song.artist?.let { stringResource(R.string.year_song_by_fmt, it, plays) } ?: plays
}

@Composable
internal fun ArtistCard(year: YourYear) {
    val artist = year.recap.topArtist ?: return
    val pulse = rememberInfiniteTransition(label = "artist")
    val phase by
        pulse.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "artistPhase",
        )
    RewindPage(
        background = YearColors.Artist,
        lead = { space ->
            Kicker(stringResource(R.string.year_artist_kicker), YearColors.ArtistAccent)
            Headline(stringResource(R.string.year_artist_title), fontSize = 32.sp)
            BigText(
                text = artist.name,
                color = YearColors.ArtistName,
                maxFontSize = heightCappedSize(space.height, 0.1f, 54.sp),
                maxLines = 2,
                modifier = Modifier.padding(top = 28.dp),
            )
            Text(
                text =
                    stringResource(
                        R.string.year_artist_plays_fmt,
                        pluralStringResource(R.plurals.year_plays, artist.plays, artist.plays),
                        pluralStringResource(
                            R.plurals.year_intro_songs,
                            artist.songs,
                            artist.songs,
                        ),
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
                                    .background(YearColors.ArtistAccent.copy(alpha = 0.85f)),
                        )
                    }
                }
            }
        },
        detail =
            if (artist.albumIds.isEmpty()) null
            else {
                {
                    YearPanel(title = stringResource(R.string.year_artist_albums)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(4) { slot ->
                                val id = artist.albumIds.getOrNull(slot)
                                if (id != null) {
                                    CoverTile(
                                        url = year.images.item(id),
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
internal fun SongsCard(year: YourYear) {
    val songs = year.recap.topSongs
    val top = songs.firstOrNull() ?: return
    val others = songs.drop(1)
    RewindPage(
        background = YearColors.Songs,
        gap = 28.dp,
        lead = { space ->
            Kicker(stringResource(R.string.year_songs_kicker), YearColors.SongsAccent)
            Headline(stringResource(R.string.year_songs_title), fontSize = 44.sp)
            HeroSlot(
                portraitHeight = (space.height * 0.25f).coerceIn(110.dp, 220.dp),
                reserve = 40.dp,
            ) { height ->
                val artSize = height.coerceAtMost(space.width * 0.8f)
                Box(modifier = Modifier.padding(top = 24.dp).size(artSize)) {
                    CoverTile(
                        url = year.songCover(top),
                        index = 4,
                        corner = 18.dp,
                        modifier = Modifier.fillMaxSize().shadow(18.dp, RoundedCornerShape(18.dp)),
                    )
                    Box(
                        modifier =
                            Modifier.align(Alignment.BottomStart)
                                .offset((-14).dp, 14.dp)
                                .size(56.dp)
                                .graphicsLayer { rotationZ = -6f }
                                .clip(CircleShape)
                                .background(YearColors.SongsAccent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "1",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            color = YearColors.OnSongsAccent,
                        )
                    }
                }
            }
            BigText(
                text = top.name,
                color = YearColors.SongsName,
                maxFontSize = 30.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
            )
            Text(
                text = songByline(top),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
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
                                            R.plurals.year_plays,
                                            it.plays,
                                            it.plays,
                                        ),
                                    imageUrl = year.songCover(it),
                                )
                            },
                        firstRank = 2,
                        accent = YearColors.SongsAccent,
                    )
                }
            },
    )
}

@Composable
internal fun GenresCard(year: YourYear) {
    val genres = year.recap.topGenres
    RewindPage(
        background = YearColors.Genres,
        gap = null,
        lead = {
            Kicker(stringResource(R.string.year_genres_kicker), YearColors.GenresAccent)
            Headline(stringResource(R.string.year_genres_title), fontSize = 46.sp)
            genres.firstOrNull()?.let { GenreBlock(year, 0, it, Modifier.padding(top = 36.dp)) }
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
                            GenreBlock(year, index + 1, genre, Modifier)
                        }
                    }
                }
            },
    )
}

@Composable
private fun GenreBlock(year: YourYear, position: Int, genre: RecapGenre, modifier: Modifier) {
    val first = position == 0
    val covers = genre.coverIds.map { year.images.item(it) }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    if (first) YearColors.GenresAccent else Color.White.copy(alpha = 0.1f),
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
                color = if (first) YearColors.OnGenresAccent else YearColors.GenresAccent,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = genre.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = if (first) 22.sp else 19.sp,
                    lineHeight = if (first) 26.sp else 24.sp,
                    fontWeight = if (first) FontWeight.ExtraBold else FontWeight.Bold,
                    color = if (first) YearColors.OnGenresAccent else Color.White,
                )
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.year_titles,
                            genre.titles,
                            genre.titles,
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                        if (first) YearColors.OnGenresAccent.copy(alpha = 0.8f)
                        else Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (!first && covers.isNotEmpty()) {
                Box {
                    covers.take(3).forEachIndexed { index, url ->
                        CoverTile(
                            url = url,
                            index = index + 2,
                            corner = 8.dp,
                            modifier =
                                Modifier.padding(start = 26.dp * index)
                                    .size(40.dp)
                                    .border(
                                        2.dp,
                                        YearColors.GenresStackBorder,
                                        RoundedCornerShape(8.dp),
                                    ),
                        )
                    }
                }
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
internal fun ForgottenCard(year: YourYear, onPlay: (() -> Unit)?) {
    val songs = year.recap.forgotten
    RewindPage(
        background = YearColors.Forgotten,
        gap = 16.dp,
        lead = { space ->
            Kicker(stringResource(R.string.year_forgotten_kicker), YearColors.ForgottenAccent)
            Headline(stringResource(R.string.year_forgotten_title), fontSize = 44.sp)
            Text(
                text = stringResource(R.string.year_forgotten_body),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 17.sp,
                lineHeight = 24.sp,
                color = Color.White.copy(alpha = 0.82f),
                modifier = Modifier.padding(top = 12.dp),
            )
            Spacer(modifier = Modifier.height(20.dp))
            HeroSlot(portraitHeight = (space.height * 0.21f).coerceIn(120.dp, 190.dp)) { height ->
                CoverFan(
                    urls = songs.map { year.songCover(it) },
                    height = height,
                    fadedSides = true,
                )
            }
        },
        detail = {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(vertical = 4.dp),
            ) {
                songs.forEachIndexed { position, song ->
                    if (position > 0) {
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.padding(start = 72.dp),
                        )
                    }
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CoverTile(
                            url = year.songCover(song),
                            index = position + 1,
                            corner = 8.dp,
                            modifier = Modifier.size(40.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = songByline(song),
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = formatDayMonth(song.lastPlayedAt),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                }
            }
            if (onPlay != null) {
                Button(
                    onClick = onPlay,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = YearColors.ForgottenAccent,
                            contentColor = YearColors.OnForgottenAccent,
                        ),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 56.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_player_play_filled),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.year_forgotten_play),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
        },
    )
}
