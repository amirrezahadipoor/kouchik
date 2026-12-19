package ir.kuchik.app.nav

import android.net.Uri
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import ir.kuchik.design.NavSharedScope
import ir.kuchik.feature.home.HomeScreen
import ir.kuchik.feature.image.ImageScreen
import ir.kuchik.feature.queue.QueueScreen
import ir.kuchik.feature.pro.DashboardScreen
import ir.kuchik.feature.pro.PresetScreen
import ir.kuchik.feature.pro.ToolsScreen
import ir.kuchik.feature.queue.ResultScreen
import ir.kuchik.feature.settings.SettingsScreen
import ir.kuchik.feature.video.VideoScreen

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNav(
    navController: NavHostController = rememberNavController(),
    startDestination: Any = HomeRoute,
    sharedUris: List<Uri> = emptyList(),
    onSharedConsumed: () -> Unit = {},
) {
    SharedTransitionLayout {
        val shared = this
        NavHost(navController = navController, startDestination = startDestination) {
            composable<HomeRoute> {
                val animated = this
                NavSharedScope(shared, animated) {
                    HomeScreen(
                        onOpenResult = { ids -> navController.navigate(ResultRoute(ids)) },
                        onOpenImage = { uri -> navController.navigate(ImageRoute(uri)) },
                        onOpenVideo = { uri -> navController.navigate(VideoRoute(uri)) },
                        onOpenTools = { navController.navigate(ToolsRoute) },
                        onOpenPresets = { navController.navigate(PresetsRoute) },
                        onOpenDashboard = { navController.navigate(DashboardRoute) },
                        onOpenQueue = { navController.navigate(QueueRoute) },
                        onOpenSettings = { navController.navigate(SettingsRoute) },
                        sharedUris = sharedUris,
                        onSharedConsumed = onSharedConsumed,
                    )
                }
            }
            composable<ImageRoute> { entry ->
                val route = entry.toRoute<ImageRoute>()
                ImageScreen(
                    uri = route.uri.orEmpty(),
                    onBack = { navController.popBackStack() },
                    onDone = { ids ->
                        navController.navigate(ResultRoute(ids)) {
                            popUpTo(HomeRoute) { inclusive = false }
                        }
                    },
                )
            }
            composable<VideoRoute> { entry ->
                val route = entry.toRoute<VideoRoute>()
                VideoScreen(
                    uri = route.uri.orEmpty(),
                    onBack = { navController.popBackStack() },
                    onDone = { ids ->
                        navController.navigate(ResultRoute(ids)) {
                            popUpTo(HomeRoute) { inclusive = false }
                        }
                    },
                )
            }
            composable<DashboardRoute> {
                DashboardScreen(onBack = { navController.popBackStack() })
            }
            composable<ToolsRoute> {
                ToolsScreen(onBack = { navController.popBackStack() })
            }
            composable<PresetsRoute> {
                PresetScreen(onBack = { navController.popBackStack() })
            }
            composable<QueueRoute> {
                val animated = this
                NavSharedScope(shared, animated) {
                    QueueScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSettings = { navController.navigate(SettingsRoute) },
                    )
                }
            }
            composable<SettingsRoute> {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            composable<ResultRoute> { entry ->
                val animated = this
                val route = entry.toRoute<ResultRoute>()
                NavSharedScope(shared, animated) {
                    ResultScreen(
                        jobIds = route.jobIds,
                        onDone = { navController.popBackStack(HomeRoute, inclusive = false) },
                    )
                }
            }
        }
    }
}
