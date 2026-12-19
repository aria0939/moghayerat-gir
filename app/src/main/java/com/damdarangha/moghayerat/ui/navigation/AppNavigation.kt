package com.damdarangha.moghayerat.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.damdarangha.moghayerat.ui.components.BottomNavBar
import com.damdarangha.moghayerat.ui.motion.LocalMotionSettings
import com.damdarangha.moghayerat.ui.motion.backwardEnterTransition
import com.damdarangha.moghayerat.ui.motion.backwardExitTransition
import com.damdarangha.moghayerat.ui.motion.forwardEnterTransition
import com.damdarangha.moghayerat.ui.motion.forwardExitTransition
import com.damdarangha.moghayerat.ui.motion.reducedEnterTransition
import com.damdarangha.moghayerat.ui.motion.reducedExitTransition
import com.damdarangha.moghayerat.ui.screen.backup.BackupScreen
import com.damdarangha.moghayerat.ui.screen.history.HistoryScreen
import com.damdarangha.moghayerat.ui.screen.home.HomeScreen
import com.damdarangha.moghayerat.ui.screen.productlist.ProductListScreen
import com.damdarangha.moghayerat.ui.screen.productmanagement.ProductManagementScreen
import com.damdarangha.moghayerat.ui.screen.reports.ReportsScreen
import com.damdarangha.moghayerat.ui.screen.settings.SettingsScreen
import com.damdarangha.moghayerat.ui.screen.stat.StatEntryScreen
import com.damdarangha.moghayerat.ui.screen.welcome.WelcomeScreen
import com.damdarangha.moghayerat.ui.screen.workflowmanagement.WorkflowManagementScreen
import kotlinx.coroutines.launch

object Routes {
    const val WELCOME = "welcome"
    const val HOME = "home"
    const val PRODUCT_LIST = "product_list/{workflowId}"
    const val STAT_ENTRY = "stat_entry/{productId}/{isoDate}/{stage}"
    const val REPORTS = "reports"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val PRODUCT_MANAGEMENT = "product_management"
    const val WORKFLOW_MANAGEMENT = "workflow_management"
    const val BACKUP = "backup"
    const val ANALYTICS = "analytics"
    const val AUDIT = "audit"
    const val WAREHOUSES = "warehouses"

    fun productList(workflowId: Long) = "product_list/$workflowId"
    fun statEntry(productId: Long, isoDate: String, stage: String = "FULL") = "stat_entry/$productId/$isoDate/$stage"
}

@Composable
private fun rememberNavTransitionConfig(): NavTransitionConfig {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduced = LocalMotionSettings.current.reducedMotion
    return NavTransitionConfig(isRtl = isRtl, reducedMotion = reduced)
}

private data class NavTransitionConfig(
    val isRtl: Boolean,
    val reducedMotion: Boolean
)

private fun AnimatedContentTransitionScope<*>.defaultEnter(cfg: NavTransitionConfig): EnterTransition {
    return if (cfg.reducedMotion) reducedEnterTransition() else forwardEnterTransition(cfg.isRtl)
}

private fun AnimatedContentTransitionScope<*>.defaultExit(cfg: NavTransitionConfig): ExitTransition {
    return if (cfg.reducedMotion) reducedExitTransition() else forwardExitTransition(cfg.isRtl)
}

private fun AnimatedContentTransitionScope<*>.defaultPopEnter(cfg: NavTransitionConfig): EnterTransition {
    return if (cfg.reducedMotion) reducedEnterTransition() else backwardEnterTransition(cfg.isRtl)
}

private fun AnimatedContentTransitionScope<*>.defaultPopExit(cfg: NavTransitionConfig): ExitTransition {
    return if (cfg.reducedMotion) reducedExitTransition() else backwardExitTransition(cfg.isRtl)
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val cfg = rememberNavTransitionConfig()
    val tabRoutes = setOf(Routes.HOME, Routes.REPORTS, Routes.PRODUCT_MANAGEMENT, Routes.SETTINGS)
    fun navigateTab(route: String) {
        if (navController.currentDestination?.route == route) return
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.WELCOME,
        enterTransition = { if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) EnterTransition.None else defaultEnter(cfg) },
        exitTransition = { if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) ExitTransition.None else defaultExit(cfg) },
        popEnterTransition = { if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) EnterTransition.None else defaultPopEnter(cfg) },
        popExitTransition = { if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) ExitTransition.None else defaultPopExit(cfg) }
    ) {

        composable(Routes.WELCOME) {
            WelcomeScreen(
                onEnterApp = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.WELCOME) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            ScaffoldWithBottomNav(
                currentRoute = Routes.HOME,
                onNavigate = { route -> navigateTab(route) }
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    HomeScreen(
                        onWorkflowClick = { workflow: com.damdarangha.moghayerat.domain.model.Workflow ->
                            navController.navigate(Routes.productList(workflow.id))
                        },
                        onReportsClick = { navController.navigate(Routes.REPORTS) },
                        onHistoryClick = { navController.navigate(Routes.HISTORY) },
                        onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                        onWorkflowManagementClick = { navController.navigate(Routes.WORKFLOW_MANAGEMENT) },
                        onBackupClick = { navController.navigate(Routes.BACKUP) },
                        onAnalyticsClick = { navController.navigate(Routes.ANALYTICS) },
                        onAuditClick = { navController.navigate(Routes.AUDIT) },
                        onWarehousesClick = { navController.navigate(Routes.WAREHOUSES) }
                    )
                }
            }
        }

        composable(
            route = Routes.PRODUCT_LIST,
            arguments = listOf(navArgument("workflowId") { type = NavType.LongType })
        ) { backStackEntry ->
            val workflowId = backStackEntry.arguments?.getLong("workflowId") ?: 0L
            val app = com.damdarangha.moghayerat.MoghayeratApplication.instance
            val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
            val navigating = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

            ProductListScreen(
                workflowId = workflowId,
                onProductClick = { product, stage ->
                    // استفاده از coroutine به‌جای runBlocking (رفع لگ main thread)
                    if (!navigating.value) {
                        navigating.value = true
                        coroutineScope.launch {
                            try {
                                val activeDate = app.dailyStatRepository.getActiveDateForProduct(product.id)
                                if (navController.currentDestination?.route == Routes.PRODUCT_LIST) {
                                    navController.navigate(Routes.statEntry(product.id, activeDate, stage)) { launchSingleTop = true }
                                }
                            } finally { navigating.value = false }
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.STAT_ENTRY,
            arguments = listOf(
                navArgument("productId") { type = NavType.LongType },
                navArgument("isoDate") { type = NavType.StringType },
                navArgument("stage") { type = NavType.StringType; defaultValue = "FULL" }
            )
            // از همان transitionهای پیش‌فرض NavHost استفاده می‌کند (slide افقی)
            // container transform حذف شد چون scale انیمیشن سنگین‌تر است و حس لگی می‌داد
        ) { backStackEntry ->
            val productId = backStackEntry.arguments?.getLong("productId") ?: 0L
            val isoDate = backStackEntry.arguments?.getString("isoDate") ?: ""
            val stage = backStackEntry.arguments?.getString("stage") ?: "FULL"
            StatEntryScreen(
                productId = productId,
                isoDate = isoDate,
                stage = stage,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.REPORTS) {
            ScaffoldWithBottomNav(
                currentRoute = Routes.REPORTS,
                onNavigate = { route -> navigateTab(route) }
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    ReportsScreen(onBack = { navController.popBackStack() }, onAnalyticsClick = { navController.navigate(Routes.ANALYTICS) })
                }
            }
        }

        composable(Routes.HISTORY) {
            HistoryScreen(
                onStatClick = { statId, productId, isoDate ->
                    navController.navigate(Routes.statEntry(productId, isoDate, "FULL"))
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            ScaffoldWithBottomNav(
                currentRoute = Routes.SETTINGS,
                onNavigate = { route -> navigateTab(route) }
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    SettingsScreen(onBack = { navController.popBackStack() })
                }
            }
        }

        composable(Routes.PRODUCT_MANAGEMENT) {
            ScaffoldWithBottomNav(
                currentRoute = Routes.PRODUCT_MANAGEMENT,
                onNavigate = { route -> navigateTab(route) }
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    ProductManagementScreen(onBack = { navController.popBackStack() })
                }
            }
        }

        composable(Routes.WORKFLOW_MANAGEMENT) {
            WorkflowManagementScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.ANALYTICS) {
            com.damdarangha.moghayerat.ui.screen.analytics.AnalyticsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.WAREHOUSES) {
            com.damdarangha.moghayerat.ui.screen.warehouse.WarehouseScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.AUDIT) {
            com.damdarangha.moghayerat.ui.screen.analytics.AuditScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.BACKUP) {
            BackupScreen(onBack = { navController.popBackStack() })
        }
    }
}

@Composable
private fun ScaffoldWithBottomNav(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit
) {
    Scaffold(
        bottomBar = {
            BottomNavBar(
                currentRoute = currentRoute,
                onNavigate = onNavigate
            )
        }
    ) { padding ->
        content(padding)
    }
}
