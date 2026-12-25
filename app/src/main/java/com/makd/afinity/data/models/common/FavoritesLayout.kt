package com.makd.afinity.data.models.common

enum class FavoritesLayout(val value: String) {
    ROWS("rows"),
    CHIPS("chips");

    companion object {
        fun fromValue(value: String): FavoritesLayout {
            return entries.find { it.value == value } ?: ROWS
        }
    }
}
