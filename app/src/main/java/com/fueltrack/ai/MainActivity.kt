package com.fueltrack.ai

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fueltrack.ai.ui.Bg
import com.fueltrack.ai.ui.DayScreen
import com.fueltrack.ai.ui.FuelTrackTheme
import com.fueltrack.ai.ui.Green
import com.fueltrack.ai.ui.HistoryScreen
import com.fueltrack.ai.ui.OnGreen
import com.fueltrack.ai.ui.ScanScreen
import com.fueltrack.ai.ui.SettingsScreen
import com.fueltrack.ai.ui.Surface1
import com.fueltrack.ai.ui.Surface2
import com.fueltrack.ai.ui.TextDim
import com.fueltrack.ai.ui.TextHi
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent { FuelTrackTheme { FuelTrackApp(vm) } }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshToday() // picks up the new day if the app stayed open past midnight
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("today", "Today", Icons.Default.Home),
    Tab("history", "History", Icons.Default.DateRange),
    Tab("settings", "Settings", Icons.Default.Settings)
)

private fun NavHostController.goToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun FuelTrackApp(vm: AppViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val today by vm.today.collectAsState()
    val showTabs = tabs.any { it.route == route }

    Scaffold(
        containerColor = Bg,
        contentColor = TextHi,
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(data, containerColor = Surface2, contentColor = TextHi, actionColor = Green)
            }
        },
        bottomBar = {
            if (showTabs) {
                NavigationBar(containerColor = Surface1, contentColor = TextHi) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = { if (route != t.route) nav.goToTab(t.route) },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = OnGreen, selectedTextColor = Green,
                                indicatorColor = Green,
                                unselectedIconColor = TextDim, unselectedTextColor = TextDim
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (route == "today") {
                ExtendedFloatingActionButton(
                    onClick = { nav.navigate("scan") },
                    containerColor = Green, contentColor = OnGreen
                ) { Text("📷  Scan food", fontWeight = FontWeight.ExtraBold) }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "today",
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) }
        ) {
            composable("today") {
                DayScreen(vm, today, isToday = true, snackbar = snackbar, onBack = null)
            }
            composable("history") {
                HistoryScreen(vm) { day -> nav.navigate("day/$day") }
            }
            composable("day/{day}", arguments = listOf(navArgument("day") { type = NavType.LongType })) { entry ->
                val d = entry.arguments?.getLong("day") ?: today
                DayScreen(vm, d, isToday = d == today, snackbar = snackbar, onBack = { nav.popBackStack() })
            }
            composable("settings") { SettingsScreen(vm) }
            composable(
                "scan",
                enterTransition = { slideInVertically(tween(320)) { it / 8 } + fadeIn(tween(320)) },
                exitTransition = { fadeOut(tween(150)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { slideOutVertically(tween(260)) { it / 8 } + fadeOut(tween(260)) }
            ) {
                ScanScreen(
                    app = vm,
                    onClose = { nav.popBackStack() },
                    onOpenSettings = {
                        nav.popBackStack()
                        nav.goToTab("settings")
                    },
                    onSaved = { msg -> scope.launch { snackbar.showSnackbar(msg) } }
                )
            }
        }
    }
}
