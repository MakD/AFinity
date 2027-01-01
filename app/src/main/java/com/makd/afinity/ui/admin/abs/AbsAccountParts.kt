package com.makd.afinity.ui.admin.abs

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsAccountType
import com.makd.afinity.data.models.audiobookshelf.AbsRequestException
import com.makd.afinity.data.models.audiobookshelf.AbsUnconfirmedException

@get:StringRes
internal val AbsAccountType.labelRes: Int
    get() =
        when (this) {
            AbsAccountType.USER -> R.string.role_user
            AbsAccountType.GUEST -> R.string.abs_role_guest
            AbsAccountType.ADMIN -> R.string.role_admin
        }

internal fun Throwable.absServerMessage(): String? = (this as? AbsRequestException)?.serverMessage

data class AbsCommandError(@param:StringRes val textRes: Int, val serverText: String? = null)

internal fun Throwable.toCommandError(@StringRes otherwise: Int): AbsCommandError =
    if (this is AbsUnconfirmedException) AbsCommandError(R.string.abs_feeds_no_answer)
    else AbsCommandError(otherwise, absServerMessage())

@Composable
internal fun AbsCommandError.text(): String {
    val message = stringResource(textRes)
    return if (serverText == null) message
    else stringResource(R.string.abs_providers_error_detail_fmt, message, serverText)
}
