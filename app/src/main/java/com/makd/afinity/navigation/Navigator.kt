package com.makd.afinity.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.makd.afinity.ui.settings.SettingsPaneDestination

class Navigator(private val state: NavigationState) {

    val currentKey: NavKey?
        get() = state.visibleKeys().lastOrNull()

    val visibleKeys: List<NavKey>
        get() = state.visibleKeys()

    val isAuthActive: Boolean
        get() = state.isAuthActive

    fun navigate(key: NavKey) {
        if (!state.isAuthActive && key in state.mainStacks.keys) {
            state.topLevelRoute = key
        } else {
            state.currentBackStack().add(key)
        }
    }

    fun navigateSingleTop(key: NavKey) {
        if (currentKey != key) navigate(key)
    }

    fun goBack() {
        val stack = state.currentBackStack()
        when {
            stack.size > 1 -> stack.removeAt(stack.lastIndex)
            !state.isAuthActive && state.topLevelRoute != HomeKey -> state.topLevelRoute = HomeKey
        }
    }

    fun popIfTop(key: NavKey) {
        if (currentKey == key) goBack()
    }

    fun replaceTop(key: NavKey) {
        val stack = state.currentBackStack()
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
        stack.add(key)
    }

    fun openSettings(section: SettingsPaneDestination? = null) {
        val stack = state.currentBackStack()
        val listIndex = stack.indexOfLast { it is SettingsKey }
        val inSettings =
            listIndex >= 0 && stack.subList(listIndex + 1, stack.size).all { it.isSettingsDetail() }
        if (inSettings) stack.truncateTo(listIndex + 1) else stack.add(SettingsKey)
        if (section != null) stack.add(SettingsSectionKey(section))
    }

    fun closeSettings() {
        val stack = state.currentBackStack()
        val listIndex = stack.indexOfLast { it is SettingsKey }
        if (listIndex > 0) stack.truncateTo(listIndex) else goBack()
    }

    fun truncateCurrent() {
        state.currentBackStack().truncateTo(1)
    }

    fun navigateHome() {
        if (state.isAuthActive) {
            resetToMain(HomeKey)
            return
        }
        state.currentBackStack().truncateTo(1)
        state.homeStack.truncateTo(1)
        state.topLevelRoute = HomeKey
    }

    fun navigateFromHome(key: NavKey) {
        state.homeStack.truncateTo(1)
        state.topLevelRoute = HomeKey
        state.homeStack.add(key)
    }

    fun resetToAuth(key: NavKey) {
        state.mainStacks.values.forEach { stack -> stack.clear() }
        state.authStack.clear()
        state.authStack.add(key)
        state.topLevelRoute = SplashKey
    }

    fun resetToMain(target: NavKey) {
        state.mainStacks.forEach { (root, stack) ->
            if (stack.isEmpty()) stack.add(root) else stack.truncateTo(1)
        }
        state.topLevelRoute = HomeKey
        state.authStack.clear()
        state.authStack.add(SplashKey)
        if (target != HomeKey) navigate(target)
    }
}

fun NavBackStack<NavKey>.truncateTo(size: Int) {
    while (this.size > size) removeAt(lastIndex)
}

fun NavKey.isSettingsDetail(): Boolean =
    this is SettingsSectionKey || this is CustomSectionsKey || this is AddEditServerKey
