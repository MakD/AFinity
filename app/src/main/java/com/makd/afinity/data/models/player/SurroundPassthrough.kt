package com.makd.afinity.data.models.player

import androidx.annotation.StringRes
import com.makd.afinity.R

enum class SurroundPassthrough(val value: String, @param:StringRes val labelRes: Int) {
    AUTO("auto", R.string.pref_surround_passthrough_auto),
    OFF("off", R.string.pref_surround_passthrough_off);

    companion object {
        val default = AUTO

        fun fromValue(value: String): SurroundPassthrough {
            return entries.find { it.value == value } ?: default
        }
    }
}
