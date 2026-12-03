package com.example.model

enum class SortOption(val displayName: String) {
    DATE_DESC("Newest First"),
    DATE_ASC("Oldest First"),
    NAME_ASC("Name (A to Z)"),
    NAME_DESC("Name (Z to A)"),
    SIZE_DESC("Largest File"),
    SIZE_ASC("Smallest File"),
    RECENT_DESC("Recently Opened")
}

enum class ReadingMode(val displayName: String) {
    NORMAL("Standard"),
    DARK_INVERT("Night Mode (Dark)"),
    SEPIA("Sepia (Warm)"),
    HIGH_CONTRAST("High Contrast")
}

enum class PageViewMode(val displayName: String) {
    CONTINUOUS_VERTICAL("Continuous Scroll"),
    SINGLE_PAGE("Single Page")
}
