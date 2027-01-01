package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.Author
import com.makd.afinity.data.models.audiobookshelf.imageUrl
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.admin.components.adminGroupShape
import com.makd.afinity.ui.components.AfinitySearchField
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsItem
import com.makd.afinity.ui.components.UserAvatar

private val RowPictureSize = 48.dp

@Composable
fun AbsAuthorsScreen(
    onBackClick: () -> Unit,
    onOpenAuthor: (authorId: String) -> Unit,
    viewModel: AbsAuthorsViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    AdminScaffold(
        title = stringResource(R.string.abs_filter_authors),
        onBackClick = onBackClick,
        modifier = modifier,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.authors,
            failed = state.failed,
            onRetry = viewModel::load,
            contentPadding = contentPadding,
        ) { authors ->
            Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
                AfinitySearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.abs_authors_search),
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                )
                AuthorList(
                    authors = authors,
                    query = query.trim(),
                    imageBase = viewModel.imageBase,
                    onOpen = onOpenAuthor,
                )
            }
        }
    }
}

@Composable
private fun AuthorList(
    authors: List<Author>,
    query: String,
    imageBase: String,
    onOpen: (authorId: String) -> Unit,
) {
    val shown =
        remember(authors, query) {
            if (query.isEmpty()) authors
            else authors.filter { it.name.contains(query, ignoreCase = true) }
        }
    if (shown.isEmpty()) {
        FullScreenEmpty(
            message =
                if (authors.isEmpty()) stringResource(R.string.abs_authors_empty)
                else stringResource(R.string.search_no_results_body_fmt, query),
        )
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        itemsIndexed(items = shown, key = { _, author -> author.id }) { index, author ->
            Surface(
                shape = adminGroupShape(isFirst = index == 0, isLast = index == shown.lastIndex),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    if (index > 0) SettingsDivider(startPadding = 16.dp)
                    SettingsItem(
                        title = author.name,
                        subtitle = bookCountText(author.numBooks ?: 0),
                        onClick = { onOpen(author.id) },
                        leading = { AuthorPicture(author, imageBase, RowPictureSize) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun bookCountText(count: Int): String =
    stringResource(R.string.abs_people_books_fmt, count)

@Composable
internal fun AuthorPicture(author: Author, imageBase: String, size: Dp) {
    val width = with(LocalDensity.current) { size.roundToPx() }
    UserAvatar(
        imageUrl = author.imageUrl(imageBase, width).takeIf { imageBase.isNotEmpty() },
        name = author.name,
        size = size,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}
