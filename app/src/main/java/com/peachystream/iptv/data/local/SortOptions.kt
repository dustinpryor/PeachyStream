package com.peachystream.iptv.data.local

enum class LiveSortOrder(val key: String, val label: String, val shortLabel: String) {
    CHANNEL_NUMBER("CHANNEL_NUMBER", "Channel Number", "Ch #"),
    NAME_ASC("NAME_ASC", "Name (A–Z)", "A–Z"),
    NAME_DESC("NAME_DESC", "Name (Z–A)", "Z–A"),
    FAVORITES_FIRST("FAVORITES_FIRST", "Favorites First", "Favs"),
    RECENTLY_WATCHED("RECENTLY_WATCHED", "Recently Watched", "Recent");

    companion object {
        fun fromKey(raw: String?): LiveSortOrder {
            return entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: CHANNEL_NUMBER
        }
    }
}

enum class VodSortOrder(val key: String, val label: String, val shortLabel: String) {
    NAME_ASC("NAME_ASC", "Name (A–Z)", "A–Z"),
    NAME_DESC("NAME_DESC", "Name (Z–A)", "Z–A"),
    RELEASE_NEWEST("RELEASE_NEWEST", "Release Date (Newest)", "Newest"),
    RELEASE_OLDEST("RELEASE_OLDEST", "Release Date (Oldest)", "Oldest"),
    RECENTLY_ADDED("RECENTLY_ADDED", "Recently Added", "Added"),
    RATING_DESC("RATING_DESC", "Highest Rated", "Rating"),
    FAVORITES_FIRST("FAVORITES_FIRST", "Favorites First", "Favs");

    companion object {
        fun fromKey(raw: String?): VodSortOrder {
            return entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: NAME_ASC
        }
    }
}
