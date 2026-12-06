package com.hazelwick.demo.ui.nav

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.hazelwick.demo.AppContainer
import com.hazelwick.demo.model.Role
import com.hazelwick.demo.model.Session
import com.hazelwick.demo.ui.components.DemoSettingsSheet
import com.hazelwick.demo.ui.screens.CardScreen
import com.hazelwick.demo.ui.screens.CustomerTab
import com.hazelwick.demo.ui.screens.OwnerScreen
import com.hazelwick.demo.ui.screens.RewardsScreen
import com.hazelwick.demo.ui.screens.SignInScreen
import com.hazelwick.demo.ui.screens.SpecialDetailScreen
import com.hazelwick.demo.ui.screens.TillScreen
import com.hazelwick.demo.ui.screens.WelcomeScreen
import com.hazelwick.demo.ui.theme.Brand
import com.hazelwick.demo.viewmodel.AppViewModel
import com.hazelwick.demo.viewmodel.CardViewModel
import com.hazelwick.demo.viewmodel.OwnerViewModel
import com.hazelwick.demo.viewmodel.RewardsViewModel
import com.hazelwick.demo.viewmodel.SignInViewModel
import com.hazelwick.demo.viewmodel.SpecialViewModel
import com.hazelwick.demo.viewmodel.TillViewModel

object Routes {
    const val WELCOME = "welcome"
    const val SIGNIN = "signin?next={next}"
    const val CARD = "card"
    const val REWARDS = "rewards"
    const val SPECIAL = "special/{id}"
    const val TILL = "till"
    const val OWNER = "owner/numbers"

    fun signIn(next: String? = null) = if (next == null) "signin" else "signin?next=${Uri.encode(next)}"
    fun special(id: String) = "special/$id"

    fun home(session: Session?): String = when (session?.roleEnum) {
        Role.Customer -> CARD
        Role.Staff -> TILL
        Role.Owner -> OWNER
        null -> WELCOME
    }
}

@Composable
private inline fun <reified T : ViewModel> screenViewModel(key: String? = null, crossinline create: () -> T): T =
    viewModel(key = key, factory = viewModelFactory { initializer { create() } })

@Composable
fun AppRoot(container: AppContainer) {
    val app = screenViewModel { AppViewModel(container.repository, container.prefs) }
    val ui by app.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            app.consumeMessage()
        }
    }

    Box(Modifier.fillMaxSize().background(Brand.Cream)) {
        if (ui.ready) {
            // The start destination is decided once, from the stored session.
            val start = remember { Routes.home(ui.session) }
            val nav = rememberNavController()
            val signOut: () -> Unit = {
                app.signOut()
                nav.navigate(Routes.WELCOME) { popUpTo(0) { inclusive = true } }
            }
            val openSettings = { showSettings = true }
            val repo = container.repository

            NavHost(nav, startDestination = start) {
                composable(Routes.WELCOME) {
                    WelcomeScreen(
                        headline = ui.headline,
                        onJoin = { nav.navigate(Routes.signIn()) },
                        onHaveAccount = { nav.navigate(Routes.signIn()) },
                        onSettings = openSettings,
                    )
                }
                composable(
                    Routes.SIGNIN,
                    arguments = listOf(navArgument("next") { type = NavType.StringType; nullable = true; defaultValue = null }),
                ) { entry ->
                    val vm = screenViewModel { SignInViewModel(repo, container.prefs) }
                    val s by vm.state.collectAsStateWithLifecycle()
                    val next = entry.arguments?.getString("next")
                    LaunchedEffect(s.done) {
                        val done = s.done ?: return@LaunchedEffect
                        vm.consumeDone()
                        nav.navigate(Routes.home(done)) { popUpTo(0) { inclusive = true } }
                        // a deep-linked special opens on top of the card so Back still works
                        if (next != null && done.roleEnum == Role.Customer) nav.navigate(next)
                    }
                    SignInScreen(
                        state = s,
                        onBack = { nav.popBackStack() },
                        onToggleCustomer = vm::toggleCustomer,
                        onContinue = { role, id -> vm.continueAs(role, id) },
                        onRetry = vm::loadMembers,
                        onSettings = openSettings,
                    )
                }
                composable(Routes.CARD) {
                    val vm = screenViewModel { CardViewModel(repo) }
                    val s by vm.state.collectAsStateWithLifecycle()
                    LaunchedEffect(ui.dataVersion) { if (ui.dataVersion > 0) vm.refresh() }
                    CardScreen(
                        state = s,
                        onRefresh = vm::refresh,
                        onClaim = vm::claim,
                        onViewCode = vm::viewCode,
                        onOpenSpecial = { nav.navigate(Routes.special(it)) },
                        onDismissSheet = vm::dismissSheet,
                        onSignOut = signOut,
                        onTab = { tab -> nav.switchTab(tab) },
                    )
                }
                composable(Routes.REWARDS) {
                    val vm = screenViewModel { RewardsViewModel(repo) }
                    val s by vm.state.collectAsStateWithLifecycle()
                    LaunchedEffect(ui.dataVersion) { if (ui.dataVersion > 0) vm.refresh() }
                    RewardsScreen(
                        state = s,
                        onRedeem = vm::redeem,
                        onBirthday = vm::claimBirthday,
                        onShowCode = vm::showCode,
                        onDismissSheet = vm::dismissSheet,
                        onSettings = openSettings,
                        onTab = { tab -> nav.switchTab(tab) },
                    )
                }
                composable(
                    Routes.SPECIAL,
                    arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    deepLinks = listOf(navDeepLink { uriPattern = "hazelwick://special/{id}" }),
                ) { entry: NavBackStackEntry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    val isCustomer = ui.session?.roleEnum == Role.Customer
                    val vm = screenViewModel(key = "special-$id-$isCustomer") { SpecialViewModel(repo, id, isCustomer) }
                    val s by vm.state.collectAsStateWithLifecycle()
                    SpecialDetailScreen(
                        state = s,
                        onBack = { if (!nav.popBackStack()) nav.navigate(Routes.WELCOME) { popUpTo(0) { inclusive = true } } },
                        onClaim = vm::claim,
                        onViewCode = vm::viewCode,
                        onJoin = { nav.navigate(Routes.signIn(Routes.special(id))) },
                        onDismissSheet = vm::dismissSheet,
                    )
                }
                composable(Routes.TILL) {
                    val vm = screenViewModel { TillViewModel(repo) }
                    val s by vm.state.collectAsStateWithLifecycle()
                    val isOwner = ui.session?.roleEnum == Role.Owner
                    TillScreen(
                        state = s,
                        staffName = ui.session?.name.orEmpty(),
                        onQuery = vm::onQuery,
                        onLookup = vm::lookup,
                        onQty = vm::setQty,
                        onCredit = { vm.credit() },
                        onUndo = { vm.undo() },
                        onCancel = vm::reset,
                        onMarkRedeemed = vm::markRedeemed,
                        onConfirm = vm::submitConfirm,
                        onDismissConfirm = vm::dismissConfirm,
                        onSignOut = signOut,
                        onSettings = openSettings,
                        onBack = if (isOwner) ({ nav.popBackStack() }) else null,
                    )
                }
                composable(Routes.OWNER) {
                    val vm = screenViewModel { OwnerViewModel(repo) }
                    val s by vm.state.collectAsStateWithLifecycle()
                    LaunchedEffect(ui.dataVersion) { if (ui.dataVersion > 0) vm.refresh() }
                    OwnerScreen(
                        state = s,
                        onOpenTill = { nav.navigate(Routes.TILL) },
                        onSignOut = signOut,
                        onSettings = openSettings,
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showSettings) {
        DemoSettingsSheet(
            useServer = ui.useServer,
            baseUrl = ui.baseUrl,
            onUseServer = app::setUseServer,
            onBaseUrl = app::setBaseUrl,
            onReset = app::resetDemo,
            onDismiss = { showSettings = false },
        )
    }
}

private fun NavController.switchTab(tab: CustomerTab) {
    val route = if (tab == CustomerTab.Card) Routes.CARD else Routes.REWARDS
    navigate(route) {
        popUpTo(Routes.CARD) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
