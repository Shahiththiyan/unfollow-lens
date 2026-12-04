package com.unfollowlens.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unfollowlens.app.data.local.UnfollowLensDatabase
import com.unfollowlens.app.data.repository.SnapshotRepository
import com.unfollowlens.app.ui.DashboardScreen
import com.unfollowlens.app.ui.DashboardViewModel
import com.unfollowlens.app.ui.theme.UnfollowLensTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels {
        val database = UnfollowLensDatabase.getInstance(applicationContext)
        val repository = SnapshotRepository(database)
        DashboardViewModel.Factory(repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            UnfollowLensTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                val zipPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        viewModel.importZip(contentResolver, uri)
                    }
                }

                DashboardScreen(
                    uiState = uiState,
                    events = viewModel.events,
                    onImportZipClick = {
                        zipPickerLauncher.launch(
                            arrayOf(
                                "application/zip",
                                "application/x-zip-compressed",
                                "application/octet-stream"
                            )
                        )
                    },
                    onSelectTab = viewModel::selectTab,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSortOptionChange = viewModel::updateSortOption,
                    onSelectSnapshot = viewModel::selectSnapshot,
                    onDeleteSnapshot = viewModel::deleteSnapshot,
                    onToggleWhitelist = viewModel::setWhitelisted,
                    onDismissError = viewModel::dismissImportError,
                    onOpenInstagramProfile = ::openInstagramProfile,
                    onOpenInstagramApp = ::openInstagramApp
                )
            }
        }
    }

    private fun openInstagramProfile(username: String) {
        val cleanUsername = username.trim()
        if (cleanUsername.isEmpty()) return

        val profileUri = Uri.parse("https://www.instagram.com/$cleanUsername/")
        val intent = Intent(Intent.ACTION_VIEW, profileUri)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "Could not open https://www.instagram.com/$cleanUsername/",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun openInstagramApp() {
        val launchIntent = packageManager.getLaunchIntentForPackage("com.instagram.android")
        if (launchIntent != null) {
            startActivity(launchIntent)
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Instagram app not found", Toast.LENGTH_SHORT).show()
        }
    }
}
