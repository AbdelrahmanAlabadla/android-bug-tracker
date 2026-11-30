package com.example.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.tracker.data.local.BugDatabase
import com.example.tracker.data.remote.RetrofitClient
import com.example.tracker.data.repository.BugRepository
import com.example.tracker.ui.BugViewModel
import com.example.tracker.ui.BugViewModelFactory
import com.example.tracker.ui.screens.BugFormScreen
import com.example.tracker.ui.screens.BugListScreen
import com.example.tracker.ui.theme.TrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = BugDatabase.getDatabase(applicationContext)
        val repository = BugRepository(database.bugDao(), RetrofitClient.apiService)
        val factory = BugViewModelFactory(application, repository)

        setContent {
            TrackerTheme {
                val bugViewModel: BugViewModel = viewModel(factory = factory)
                TrackerApp(viewModel = bugViewModel)
            }
        }
    }
}

@Composable
fun TrackerApp(viewModel: BugViewModel) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "list") {
        composable("list") {
            BugListScreen(
                viewModel = viewModel,
                onAddBugClick = { navController.navigate("form") },
                onBugClick = { bug ->
                    viewModel.populateFormForEdit(bug)
                    navController.navigate("form?bugId=${bug.id}")
                }
            )
        }
        composable(
            route = "form?bugId={bugId}",
            arguments = listOf(navArgument("bugId") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            })
        ) { backStackEntry ->
            val bugId = backStackEntry.arguments?.getString("bugId")
            BugFormScreen(
                viewModel = viewModel,
                editingBugId = bugId,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
