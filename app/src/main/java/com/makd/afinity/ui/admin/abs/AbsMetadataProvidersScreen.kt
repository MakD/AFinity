package com.makd.afinity.ui.admin.abs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.data.models.audiobookshelf.AbsMetadataProvider
import com.makd.afinity.ui.admin.components.AdminLoadContent
import com.makd.afinity.ui.admin.components.AdminNote
import com.makd.afinity.ui.admin.components.AdminRemoveButton
import com.makd.afinity.ui.admin.components.AdminScaffold
import com.makd.afinity.ui.components.SettingsDivider
import com.makd.afinity.ui.components.SettingsGroup
import com.makd.afinity.ui.components.SettingsItem

private const val COMMUNITY_PROVIDERS_URL =
    "https://www.audiobookshelf.org/docs/documentation/community/community-providers"

@Composable
fun AbsMetadataProvidersScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AbsMetadataProvidersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel, resources) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(
                message.serverText ?: resources.getString(message.textRes),
            )
        }
    }

    if (state.isAddOpen) {
        AddAbsMetadataProviderDialog(
            working = state.isBusy,
            error = state.addError,
            onConfirm = viewModel::add,
            onDismiss = viewModel::closeAdd,
        )
    }
    state.providers
        ?.firstOrNull { it.id == openId }
        ?.let { provider ->
            AbsMetadataProviderDetailsDialog(provider = provider, onDismiss = { openId = null })
        }
    state.providers
        ?.firstOrNull { it.id == removeId }
        ?.let { provider ->
            RemoveAbsMetadataProviderDialog(
                provider = provider,
                libraryNames = state.librariesUsing(provider),
                onConfirm = {
                    viewModel.remove(provider)
                    removeId = null
                },
                onDismiss = { removeId = null },
            )
        }

    AdminScaffold(
        title = stringResource(R.string.abs_providers_title),
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) { contentPadding ->
        AdminLoadContent(
            data = state.providers,
            failed = state.failed,
            onRetry = viewModel::retry,
            contentPadding = contentPadding,
        ) { providers ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(contentPadding),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item(key = "note") {
                    AdminNote(text = stringResource(R.string.abs_providers_note))
                }
                item(key = "providers") {
                    ProviderList(
                        providers = providers,
                        enabled = !state.isBusy,
                        onOpen = { openId = it.id },
                        onRemove = { removeId = it.id },
                        onAdd = viewModel::openAdd,
                    )
                }
                item(key = "community") { CommunityProviders() }
            }
        }
    }
}

@Composable
private fun ProviderList(
    providers: List<AbsMetadataProvider>,
    enabled: Boolean,
    onOpen: (AbsMetadataProvider) -> Unit,
    onRemove: (AbsMetadataProvider) -> Unit,
    onAdd: () -> Unit,
) {
    SettingsGroup {
        if (providers.isEmpty()) {
            Text(
                text = stringResource(R.string.abs_providers_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            SettingsDivider()
        }
        providers.forEach { provider ->
            key(provider.id) {
                SettingsItem(
                    icon = painterResource(id = R.drawable.ic_database),
                    title = provider.name,
                    subtitle = provider.address,
                    onClick = { onOpen(provider) },
                    trailing = {
                        AdminRemoveButton(
                            contentDescription =
                                stringResource(R.string.cd_abs_providers_remove_fmt, provider.name),
                            onClick = { onRemove(provider) },
                            enabled = enabled,
                        )
                    },
                )
                SettingsDivider()
            }
        }
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_add),
            title = stringResource(R.string.abs_providers_add),
            onClick = onAdd,
            enabled = enabled,
        )
    }
}

@Composable
private fun CommunityProviders() {
    val uriHandler = LocalUriHandler.current

    SettingsGroup {
        SettingsItem(
            icon = painterResource(id = R.drawable.ic_world),
            title = stringResource(R.string.abs_providers_community),
            subtitle = stringResource(R.string.abs_providers_community_summary),
            onClick = { runCatching { uriHandler.openUri(COMMUNITY_PROVIDERS_URL) } },
        )
    }
}
