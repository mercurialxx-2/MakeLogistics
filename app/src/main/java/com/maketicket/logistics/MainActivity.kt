package com.maketicket.logistics

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.maketicket.logistics.ui.entry.EntryManifestScreen
import com.maketicket.logistics.ui.entry.EntryManifestViewModel
import com.maketicket.logistics.ui.exit.ExitManifestScreen
import com.maketicket.logistics.ui.exit.ExitManifestViewModel
import com.maketicket.logistics.ui.manifests.ManifestListScreen
import com.maketicket.logistics.ui.manifests.ManifestListViewModel
import com.maketicket.logistics.ui.theme.MakeTicketTheme

object Routes {
    const val MANIFEST_LIST = "manifests"
    const val EXIT_MANIFEST = "exit_manifest"
    const val ENTRY_MANIFEST = "entry_manifest/{manifestId}"

    fun entryManifest(manifestId: String): String = "entry_manifest/$manifestId"
}

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as MakeTicketApplication).container

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            MakeTicketTheme {
                MakeTicketLogisticsApp(
                    appContainer = appContainer,
                    widthSizeClass = windowSizeClass.widthSizeClass
                )
            }
        }
    }
}

@Composable
private fun MakeTicketLogisticsApp(
    appContainer: AppContainer,
    widthSizeClass: WindowWidthSizeClass
) {
    val navController = rememberNavController()
    val isDemoMode by appContainer.demoModeManager.isDemoMode.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = Routes.MANIFEST_LIST
    ) {
        composable(Routes.MANIFEST_LIST) {
            val listViewModel: ManifestListViewModel = viewModel(
                factory = ManifestListViewModel.Factory(
                    repository = appContainer.repository,
                    demoModeManager = appContainer.demoModeManager
                )
            )
            ManifestListScreen(
                viewModel = listViewModel,
                widthSizeClass = widthSizeClass,
                onCreateExitManifest = {
                    navController.navigate(Routes.EXIT_MANIFEST)
                },
                onOpenEntryManifest = { manifestId ->
                    navController.navigate(Routes.entryManifest(manifestId))
                }
            )
        }

        composable(Routes.EXIT_MANIFEST) {
            val exitViewModel: ExitManifestViewModel = viewModel(
                factory = ExitManifestViewModel.Factory(
                    repository = appContainer.repository,
                    feedbackHelper = appContainer.feedbackHelper
                )
            )
            ExitManifestScreen(
                viewModel = exitViewModel,
                isDemoMode = isDemoMode,
                onToggleDemoMode = { enabled -> appContainer.demoModeManager.setDemoMode(enabled) },
                widthSizeClass = widthSizeClass,
                onBack = { navController.popBackStack() },
                onManifestCreated = {
                    navController.popBackStack(Routes.MANIFEST_LIST, inclusive = false)
                }
            )
        }

        composable(
            route = Routes.ENTRY_MANIFEST,
            arguments = listOf(
                navArgument("manifestId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val manifestId = backStackEntry.arguments?.getString("manifestId").orEmpty()
            val entryViewModel: EntryManifestViewModel = viewModel(
                key = "entry_$manifestId",
                factory = EntryManifestViewModel.Factory(
                    manifestId = manifestId,
                    repository = appContainer.repository,
                    feedbackHelper = appContainer.feedbackHelper
                )
            )
            EntryManifestScreen(
                viewModel = entryViewModel,
                isDemoMode = isDemoMode,
                onToggleDemoMode = { enabled -> appContainer.demoModeManager.setDemoMode(enabled) },
                widthSizeClass = widthSizeClass,
                onBack = { navController.popBackStack() },
                onManifestClosed = {
                    navController.popBackStack(Routes.MANIFEST_LIST, inclusive = false)
                }
            )
        }
    }
}
