package com.makd.afinity.navigation

import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import com.makd.afinity.R
import com.makd.afinity.data.models.common.CollectionType
import com.makd.afinity.data.models.media.AfinityCollection

enum class Destination(
    val key: NavKey,
    @param:StringRes val titleRes: Int,
    val selectedIconRes: Int,
    val unselectedIconRes: Int,
) {
    HOME(
        key = HomeKey,
        titleRes = R.string.nav_home,
        selectedIconRes = R.drawable.ic_home_filled,
        unselectedIconRes = R.drawable.ic_home,
    ),
    LIBRARIES(
        key = LibrariesKey,
        titleRes = R.string.libraries_title,
        selectedIconRes = R.drawable.ic_folder_filled,
        unselectedIconRes = R.drawable.ic_folder,
    ),
    LIVE_TV(
        key = LiveTvKey,
        titleRes = R.string.livetv_title,
        selectedIconRes = R.drawable.ic_live_tv_filled_nav,
        unselectedIconRes = R.drawable.ic_live_tv_nav,
    ),
    FAVORITES(
        key = FavoritesKey,
        titleRes = R.string.favorites_title,
        selectedIconRes = R.drawable.ic_favorite_filled,
        unselectedIconRes = R.drawable.ic_favorite,
    ),
    WATCHLIST(
        key = WatchlistKey,
        titleRes = R.string.watchlist_title,
        selectedIconRes = R.drawable.ic_bookmarks_filled,
        unselectedIconRes = R.drawable.ic_bookmarks,
    ),
    REQUESTS(
        key = RequestsKey,
        titleRes = R.string.requests_title,
        selectedIconRes = R.drawable.ic_plus_filled,
        unselectedIconRes = R.drawable.ic_plus,
    ),
    AUDIOBOOKS(
        key = AudiobookshelfLibrariesKey,
        titleRes = R.string.nav_audiobooks,
        selectedIconRes = R.drawable.ic_books_filled,
        unselectedIconRes = R.drawable.ic_books,
    );

    companion object {
        const val AUDIOBOOK_SOURCE_JELLYFIN = "jellyfin"

        fun libraryKey(library: AfinityCollection): NavKey =
            if (library.type == CollectionType.Music) {
                MusicLibraryKey(libraryId = library.id.toString(), libraryName = library.name)
            } else {
                LibraryContentKey(libraryId = library.id.toString(), libraryName = library.name)
            }
    }
}
