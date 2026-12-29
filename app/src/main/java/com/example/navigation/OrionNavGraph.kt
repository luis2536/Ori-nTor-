package com.example.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.Session
import com.example.ui.screens.AITerminalScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.CommandCenterScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MinerClientScreen
import com.example.ui.screens.SocialScreen
import com.example.ui.screens.TermsScreen
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextSecondary

@Composable
fun OrionNavGraph() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val session by Session.state.collectAsState()

    val showBottomBar = currentRoute in listOf("admin", "command", "miner", "terminal", "social", "dashboard")

    Scaffold(
        containerColor = DarkBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = SurfaceElevated,
                    contentColor = NeonGreen,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    val itemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = DarkBackground,
                        selectedTextColor = NeonGreen,
                        indicatorColor = NeonGreen,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )

                    if (session.isAdmin) {
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin") },
                            label = { Text("Maestro") },
                            selected = currentRoute == "admin",
                            onClick = {
                                navController.navigate("admin") {
                                    popUpTo("admin") { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            colors = itemColors
                        )
                    }

                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Dashboard, contentDescription = "Mando Rust y Agentes") },
                        label = { Text("Mando") },
                        selected = currentRoute == "command",
                        onClick = {
                            navController.navigate("command") {
                                popUpTo(if (session.isAdmin) "admin" else "miner") { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        colors = itemColors
                    )

                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Memory, contentDescription = "Mi Nodo") },
                        label = { Text(if (session.isAdmin) "Nodo" else "Mi Nodo") },
                        selected = currentRoute == "miner" || currentRoute == "dashboard",
                        onClick = {
                            navController.navigate("miner") {
                                popUpTo(if (session.isAdmin) "admin" else "miner") { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        colors = itemColors
                    )

                    if (session.isAdmin) {
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.Terminal, contentDescription = "Asistente IA") },
                            label = { Text("IA / Logs") },
                            selected = currentRoute == "terminal",
                            onClick = {
                                navController.navigate("terminal") {
                                    popUpTo("admin")
                                    launchSingleTop = true
                                }
                            },
                            colors = itemColors
                        )
                    }

                    NavigationBarItem(
                        icon = { Icon(Icons.Default.People, contentDescription = "Comunidad") },
                        label = { Text("Social") },
                        selected = currentRoute == "social",
                        onClick = {
                            navController.navigate("social") {
                                popUpTo(if (session.isAdmin) "admin" else "miner")
                                launchSingleTop = true
                            }
                        },
                        colors = itemColors
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = "login"
            ) {
                composable("login") { LoginScreen(navController) }
                composable("terms") { TermsScreen(navController) }
                composable("command") { CommandCenterScreen() }
                composable("miner") {
                    MinerClientScreen(
                        onLogout = {
                            Session.logout()
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
                composable("dashboard") { DashboardScreen() }
                composable("social") { SocialScreen() }
                composable("terminal") { AITerminalScreen() }
                composable("admin") {
                    AdminPanelScreen(
                        onLogout = {
                            Session.logout()
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
            }
        }
    }
}
