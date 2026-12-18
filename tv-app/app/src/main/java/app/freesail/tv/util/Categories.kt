package app.freesail.tv.util

import androidx.annotation.StringRes
import app.freesail.tv.R

/**
 * The categories shown as chips on Browse and Search. Which tags belong to a
 * category is decided by the server (search_apps, migration
 * 20261217007000_search.sql); [key] is the name it knows the category by.
 */
enum class Category(val key: String, @StringRes val label: Int) {
    Video("video", R.string.cat_video),
    Music("music", R.string.cat_music),
    Games("games", R.string.cat_games),
    LiveTv("live_tv", R.string.cat_live),
    Browsers("browsers", R.string.cat_browsers),
    Network("network", R.string.cat_network),
    Launchers("launchers", R.string.cat_launchers),
    Tools("tools", R.string.cat_tools),
    Kids("kids", R.string.cat_kids),
}

/** How Browse orders apps; [key] is search_apps' p_sort. */
enum class BrowseSort(val key: String, @StringRes val label: Int) {
    Popular("popular", R.string.sort_popular),
    New("new", R.string.sort_new),
    Updated("updated", R.string.sort_updated),
    Name("name", R.string.sort_name),
}
