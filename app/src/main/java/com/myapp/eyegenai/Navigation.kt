
package com.myapp.eyegenai

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

// Root navigation graph for the app.
// Keeps AppNavRoot in same package so MainActivity can see it.
@Composable
fun AppNavRoot() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable(route = "home") {
            HomeScreen(onStartScan = { navController.navigate("camera") })
        }

        composable(route = "camera") {
            CameraScreen(onBack = { navController.popBackStack() })
        }
    }
}
