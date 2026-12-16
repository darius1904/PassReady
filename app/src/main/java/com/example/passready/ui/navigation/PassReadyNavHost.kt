package com.example.passready.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.example.passready.ui.home.HomeRoute
import com.example.passready.ui.overview.PassportOverviewRoute
import com.example.passready.ui.map.MapRoute
import com.example.passready.ui.admin.AdminPanelRoute
import com.example.passready.ui.admin.PolicyEditorRoute
import com.example.passready.ui.profile.AdminLoginRoute
import com.example.passready.ui.profile.ProfileRoute
import com.example.passready.ui.sources.SourcesFormRoute
import com.example.passready.ui.sources.SourcesResultRoute
import com.example.passready.ui.requirements.RequirementsRoute
import com.example.passready.ui.suggestions.ReviewSuggestionsRoute
import com.example.passready.ui.suggestions.SuggestRoute
import kotlinx.serialization.Serializable

// ---------- Tabs (top-level destinations) ----------

/** Graph holding the RapidAPI flow: Home → Overview / Requirements. */
@Serializable data object VisaCheckTab
@Serializable data object SourcesTab
@Serializable data object MapTab
@Serializable data object MoreTab
@Serializable data object ProfileTab

// ---------- Screens inside the Visa check tab ----------

@Serializable
data object Home

/** Every destination for one passport. */
@Serializable
data class PassportOverview(val passportCode: String)

/** Full requirements for one trip. Only the country codes travel between screens. */
@Serializable
data class Requirements(val passportCode: String, val destinationCode: String)

// ---------- Screens inside the Sources tab (data from assets/visa_policies.json) ----------

@Serializable
data object SourcesForm

@Serializable
data class SourcesResult(val passportCode: String, val destinationCode: String)

// ---------- Screens inside the More tab (admin panel) ----------

@Serializable
data object AdminPanel

/** Edit the sources data for one passport + destination. */
@Serializable
data class PolicyEditor(val passportCode: String, val destinationCode: String)

/** The traveller's view of the edited data (same screen as the Sources tab result). */
@Serializable
data class AdminPreview(val passportCode: String, val destinationCode: String)

/** The admin approves or rejects the users' suggestions. */
@Serializable
data object ReviewSuggestions

// ---------- Screens inside the Profile tab ----------

@Serializable
data object ProfileHome

@Serializable
data object AdminLogin

/** Any user can suggest a change to the data. */
@Serializable
data object SuggestChange

@Composable
fun PassReadyApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val selectedTab = TopLevelTab.entries.firstOrNull { tab ->
        backStackEntry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            PassReadyBottomBar(
                selectedTab = selectedTab,
                onTabSelected = { navController.navigateToTab(it) },
            )
        },
    ) { innerPadding ->
        // Let content run under the transparent strip around the raised Map button,
        // so there's no empty band between the screen and the bar.
        val contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            bottom = (innerPadding.calculateBottomPadding() - CenterOverhang).coerceAtLeast(0.dp),
        )
        PassReadyNavHost(
            navController = navController,
            // consumeWindowInsets stops screens from adding the navigation-bar inset a second time.
            modifier = Modifier
                .padding(contentPadding)
                .consumeWindowInsets(innerPadding),
        )
    }
}

/** Switch tabs while keeping each tab's own back stack (e.g. an open Requirements screen). */
private fun NavHostController.navigateToTab(tab: TopLevelTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun PassReadyNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = VisaCheckTab, modifier = modifier) {
        navigation<VisaCheckTab>(startDestination = Home) {
            composable<Home> {
                HomeRoute(
                    onViewRequirements = { passport, destination ->
                        navController.navigate(
                            if (destination == null) PassportOverview(passport)
                            else Requirements(passport, destination)
                        )
                    },
                )
            }
            composable<PassportOverview> {
                PassportOverviewRoute(
                    onBack = { navController.popBackStack() },
                    onDestinationClick = { passport, destination ->
                        navController.navigate(Requirements(passport, destination))
                    },
                )
            }
            composable<Requirements> {
                // The ViewModel reads passportCode / destinationCode from its SavedStateHandle.
                RequirementsRoute(onBack = { navController.popBackStack() })
            }
        }
        navigation<SourcesTab>(startDestination = SourcesForm) {
            composable<SourcesForm> {
                SourcesFormRoute(
                    onGetRequirements = { passport, destination ->
                        navController.navigate(SourcesResult(passport, destination))
                    },
                )
            }
            composable<SourcesResult> {
                // The ViewModel reads passportCode / destinationCode from its SavedStateHandle.
                SourcesResultRoute(onBack = { navController.popBackStack() })
            }
        }
        composable<MapTab> { MapRoute() }
        navigation<MoreTab>(startDestination = AdminPanel) {
            composable<AdminPanel> {
                AdminPanelRoute(
                    onEdit = { passport, destination -> navController.navigate(PolicyEditor(passport, destination)) },
                    onGoToProfile = { navController.navigateToTab(TopLevelTab.Profile) },
                    onReviewSuggestions = { navController.navigate(ReviewSuggestions) },
                )
            }
            composable<ReviewSuggestions> {
                ReviewSuggestionsRoute(
                    onBack = { navController.popBackStack() },
                    onOpenEditor = { passport, destination -> navController.navigate(PolicyEditor(passport, destination)) },
                )
            }
            composable<PolicyEditor> {
                PolicyEditorRoute(
                    onBack = { navController.popBackStack() },
                    onPreview = { passport, destination -> navController.navigate(AdminPreview(passport, destination)) },
                )
            }
            composable<AdminPreview> {
                SourcesResultRoute(onBack = { navController.popBackStack() })
            }
        }
        navigation<ProfileTab>(startDestination = ProfileHome) {
            composable<ProfileHome> {
                ProfileRoute(
                    onAdminLogin = { navController.navigate(AdminLogin) },
                    onOpenAdminPanel = { navController.navigateToTab(TopLevelTab.More) },
                    onSuggestChange = { navController.navigate(SuggestChange) },
                )
            }
            composable<SuggestChange> {
                SuggestRoute(onBack = { navController.popBackStack() })
            }
            composable<AdminLogin> {
                AdminLoginRoute(
                    onBack = { navController.popBackStack() },
                    onLoggedIn = {
                        navController.popBackStack()
                        navController.navigateToTab(TopLevelTab.More)
                    },
                )
            }
        }
    }
}
