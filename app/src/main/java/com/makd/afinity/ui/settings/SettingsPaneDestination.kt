package com.makd.afinity.ui.settings

import kotlinx.serialization.Serializable

@Serializable
sealed interface SettingsPaneDestination {
    @Serializable data object Appearance : SettingsPaneDestination

    @Serializable data object Player : SettingsPaneDestination

    @Serializable data object Downloads : SettingsPaneDestination

    @Serializable data object StorageSettings : SettingsPaneDestination

    @Serializable data object ServerManagement : SettingsPaneDestination

    @Serializable data object Backup : SettingsPaneDestination

    @Serializable data object Licenses : SettingsPaneDestination

    @Serializable data object Logs : SettingsPaneDestination

    @Serializable data object SessionSwitcher : SettingsPaneDestination

    @Serializable data object Language : SettingsPaneDestination

    @Serializable data object QuickConnect : SettingsPaneDestination

    @Serializable data object Changelog : SettingsPaneDestination

    @Serializable data object Lockdown : SettingsPaneDestination

    @Serializable data object ServicesHub : SettingsPaneDestination

    @Serializable data object HomeButton : SettingsPaneDestination
}
