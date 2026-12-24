package com.makd.afinity.ui.settings.servers.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.jellyseerr.Permissions
import com.makd.afinity.data.models.jellyseerr.hasPermission
import com.makd.afinity.data.models.jellyseerr.isAdmin
import com.makd.afinity.ui.settings.servers.JellyseerrStats
import com.makd.afinity.ui.settings.servers.ServerWithUserCount
import com.makd.afinity.ui.settings.servers.components.DetailRow
import com.makd.afinity.ui.settings.servers.components.LoadingState
import com.makd.afinity.ui.settings.servers.components.SectionHeader
import com.makd.afinity.ui.settings.servers.components.StatChip
import com.makd.afinity.ui.theme.isDarkSurface
import com.makd.afinity.ui.utils.quietScrollStopOnTv

@Composable
internal fun JellyseerrTabContent(
    serverWithCount: ServerWithUserCount,
    jellyseerrStats: JellyseerrStats?,
    statsLoading: Boolean,
) {
    if (statsLoading) {
        LoadingState()
    } else if (jellyseerrStats != null) {
        jellyseerrStats.user?.let { user ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(stringResource(R.string.section_user_profile_header))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier =
                        Modifier.fillMaxWidth().quietScrollStopOnTv(RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DetailRow(
                            label = stringResource(R.string.label_name),
                            value =
                                user.displayName
                                    ?: user.username
                                    ?: stringResource(R.string.user_unknown),
                        )
                        DetailRow(
                            label = stringResource(R.string.label_role),
                            value =
                                if (user.isAdmin()) stringResource(R.string.role_admin)
                                else stringResource(R.string.role_user),
                            valueColor =
                                if (user.isAdmin()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                        )

                        val reqPerm = stringResource(R.string.permission_request)
                        val autoPerm = stringResource(R.string.permission_auto_approve)
                        val fourKPerm = stringResource(R.string.meta_res_4k)
                        val managePerm = stringResource(R.string.permission_manage)

                        val permissions = buildList {
                            if (user.hasPermission(Permissions.REQUEST)) add(reqPerm)
                            if (user.hasPermission(Permissions.AUTO_APPROVE)) add(autoPerm)
                            if (user.hasPermission(Permissions.REQUEST_4K)) add(fourKPerm)
                            if (user.hasPermission(Permissions.MANAGE_REQUESTS)) add(managePerm)
                        }
                        if (permissions.isNotEmpty()) {
                            DetailRow(
                                label = stringResource(R.string.label_permissions),
                                value = permissions.joinToString(", "),
                            )
                        }
                        DetailRow(
                            label = stringResource(R.string.label_movie_quota),
                            value =
                                if (user.movieQuotaLimit != null && user.movieQuotaLimit > 0)
                                    pluralStringResource(
                                        R.plurals.quota_days_fmt,
                                        user.movieQuotaDays ?: 7,
                                        user.movieQuotaLimit,
                                        user.movieQuotaDays ?: 7,
                                    )
                                else stringResource(R.string.label_unlimited),
                        )
                        DetailRow(
                            label = stringResource(R.string.label_tv_quota),
                            value =
                                if (user.tvQuotaLimit != null && user.tvQuotaLimit > 0)
                                    pluralStringResource(
                                        R.plurals.quota_days_fmt,
                                        user.tvQuotaDays ?: 7,
                                        user.tvQuotaLimit,
                                        user.tvQuotaDays ?: 7,
                                    )
                                else stringResource(R.string.label_unlimited),
                        )
                    }
                }
            }
        }

        val isDark = isDarkSurface()
        val pendingColor = if (isDark) Color(0xFFF59E0B) else Color(0xFFB45309)
        val approvedColor = if (isDark) Color(0xFF10B981) else Color(0xFF047857)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.section_request_stats))
            StatChip(
                label = stringResource(R.string.stat_total),
                value = jellyseerrStats.totalRequests.toString(),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatChip(
                    label = stringResource(R.string.stat_pending),
                    value = jellyseerrStats.pendingRequests.toString(),
                    modifier = Modifier.weight(1f),
                    valueColor = pendingColor,
                )
                StatChip(
                    label = stringResource(R.string.stat_approved),
                    value = jellyseerrStats.approvedRequests.toString(),
                    modifier = Modifier.weight(1f),
                    valueColor = approvedColor,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatChip(
                    label = stringResource(R.string.stat_available),
                    value = jellyseerrStats.availableRequests.toString(),
                    modifier = Modifier.weight(1f),
                )
                StatChip(
                    label = stringResource(R.string.status_declined),
                    value = jellyseerrStats.declinedRequests.toString(),
                    modifier = Modifier.weight(1f),
                    valueColor = MaterialTheme.colorScheme.error,
                )
            }
            if (jellyseerrStats.failedRequests > 0) {
                StatChip(
                    label = stringResource(R.string.status_failed),
                    value = jellyseerrStats.failedRequests.toString(),
                    modifier = Modifier.fillMaxWidth(),
                    valueColor = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
