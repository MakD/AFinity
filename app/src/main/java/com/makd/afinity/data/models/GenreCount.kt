package com.makd.afinity.data.models

import kotlinx.serialization.Serializable

@Serializable data class GenreCount(val name: String, val titles: Int = 0)
