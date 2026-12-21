package com.makd.afinity.ui.tv.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.manager.UnreachableReason
import com.makd.afinity.ui.components.AfinityTopAppBarViewModel
import com.makd.afinity.ui.components.FullScreenEmpty
import com.makd.afinity.ui.utils.takeFocusOnTv

@Composable
internal fun TvServerUnreachable(
    reason: UnreachableReason?,
    onManageServersClick: () -> Unit,
    modifier: Modifier = Modifier,
    connectionViewModel: AfinityTopAppBarViewModel = hiltViewModel(),
) {
    val isRetrying by connectionViewModel.isRetrying.collectAsStateWithLifecycle()
    val noRoute = reason == UnreachableReason.NO_ROUTE

    FullScreenEmpty(
        icon = painterResource(R.drawable.ic_server_off),
        title =
            stringResource(
                if (noRoute) R.string.offline_no_route_title else R.string.tv_unreachable_title,
            ),
        message =
            stringResource(
                if (noRoute) R.string.offline_no_route_message else R.string.tv_unreachable_message,
            ),
        actionText =
            stringResource(
                if (isRetrying) R.string.connection_retrying else R.string.connection_retry,
            ),
        onActionClick = connectionViewModel::reconnect,
        secondaryActionText = stringResource(R.string.offline_no_route_action),
        onSecondaryActionClick = onManageServersClick,
        modifier = modifier.takeFocusOnTv(enabled = true),
    )
}
