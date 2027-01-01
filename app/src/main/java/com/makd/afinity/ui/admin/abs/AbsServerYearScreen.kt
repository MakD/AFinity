package com.makd.afinity.ui.admin.abs

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsServerYear
import com.makd.afinity.ui.admin.components.AdminDropdownField
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminContentBottomPadding
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.util.formatFileSize

private const val SECONDS_PER_HOUR = 3_600.0

private data class YearRow(val name: String, val seconds: Double)

@Composable
fun AbsServerYearScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsServerYearViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    AdminScaffold(
        title = stringResource(R.string.abs_year_title),
        onBackClick = onBackClick,
        modifier = modifier,
    ) { contentPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            AdminDropdownField(
                label = stringResource(R.string.admin_field_year),
                valueLabel = state.year.toString(),
                entries = state.years.map { it.toString() to it },
                isSelected = { it == state.year },
                onSelect = viewModel::show,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp),
            )
            AdminLoadContent(
                data = state.stats,
                failed = state.failed,
                onRetry = viewModel::load,
                contentPadding = PaddingValues(),
            ) { stats ->
                YearStats(stats)
            }
        }
    }
}

@Composable
private fun YearStats(stats: AbsServerYear) {
    val context = LocalContext.current
    Column(
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = 16.dp,
                    bottom = adminContentBottomPadding(hasFloatingButton = false),
                ),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        AbsStatTiles(
            tiles = yearTiles(stats, context),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        TopList(R.string.abs_year_top_authors, stats.topAuthors.map { YearRow(it.name, it.time) })
        TopList(
            R.string.abs_year_top_narrators,
            stats.topNarrators.map { YearRow(it.name, it.time) },
        )
        TopList(R.string.abs_year_top_genres, stats.topGenres.map { YearRow(it.genre, it.time) })
        SettingsGroup(title = stringResource(R.string.abs_year_library_title)) {
            SettingsItem(
                title = stringResource(R.string.abs_people_books_fmt, stats.books),
                subtitle =
                    listOf(
                            hoursText(stats.totalSeconds),
                            formatFileSize(context, stats.totalBytes.toLong()),
                        )
                        .joinToString(" • "),
            )
        }
    }
}

@Composable
private fun yearTiles(stats: AbsServerYear, context: Context): List<AbsStat> =
    listOf(
        AbsStat(
            R.drawable.ic_headphones,
            hoursText(stats.listenedSeconds),
            R.string.abs_session_listened,
        ),
        AbsStat(
            R.drawable.ic_history,
            stats.listeningSessions.toString(),
            R.string.abs_sessions_title,
        ),
        AbsStat(
            R.drawable.ic_book_audio,
            stats.booksAdded.toString(),
            R.string.abs_year_books_added,
        ),
        AbsStat(R.drawable.ic_user, stats.authorsAdded.toString(), R.string.abs_year_authors_added),
        AbsStat(
            R.drawable.ic_clock,
            hoursText(stats.addedSeconds),
            R.string.abs_year_added_length,
        ),
        AbsStat(
            R.drawable.ic_database,
            formatFileSize(context, stats.addedBytes.toLong()),
            R.string.abs_year_added_size,
        ),
    )

@Composable
private fun TopList(@StringRes titleRes: Int, rows: List<YearRow>) {
    SettingsGroup(title = stringResource(titleRes)) {
        if (rows.isEmpty()) {
            SettingsItem(title = stringResource(R.string.abs_year_nothing))
        }
        rows.forEachIndexed { index, row ->
            if (index > 0) SettingsDivider(startPadding = 16.dp)
            SettingsItem(
                title = row.name,
                trailing = {
                    Text(
                        text = hoursText(row.seconds),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    }
}

@Composable
private fun hoursText(seconds: Double): String =
    stringResource(R.string.duration_hours_fmt, seconds / SECONDS_PER_HOUR)
