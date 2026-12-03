package com.example

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import com.example.ui.components.DeletePdfDialog
import com.example.ui.components.FileDetailsDialog
import com.example.ui.components.RenamePdfDialog
import com.example.ui.favorites.FavoritesScreen
import com.example.ui.home.HomeScreen
import com.example.ui.library.PdfLibraryScreen
import com.example.ui.navigation.PdfBottomNav
import com.example.ui.permission.PermissionScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.splash.SplashScreen
import com.example.ui.theme.PDFROXTheme
import com.example.ui.viewer.PdfViewerScreen
import com.example.ui.viewmodel.ActiveDialog
import com.example.ui.viewmodel.NavigationTab
import com.example.ui.viewmodel.PdfViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: PdfViewModel by viewModels()
    private val hasStoragePermissionState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        hasStoragePermissionState.value = checkStoragePermission()

        // Handle external PDF launch intent
        handleIntent(intent)

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val hasPermission by hasStoragePermissionState

            PDFROXTheme(themeMode = themeMode) {
                PdfRoxApp(
                    viewModel = viewModel,
                    hasStoragePermission = hasPermission
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = checkStoragePermission()
        hasStoragePermissionState.value = granted
        if (granted) {
            viewModel.scanDevice()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val data = intent.data
        if (Intent.ACTION_VIEW == action && data != null) {
            viewModel.openExternalUri(data)
        }
    }

    private fun checkStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager() ||
                ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }
}

@Composable
fun PdfRoxApp(
    viewModel: PdfViewModel,
    hasStoragePermission: Boolean
) {
    var isSplashFinished by remember { mutableStateOf(false) }
    var isPermissionPassed by remember { mutableStateOf(hasStoragePermission) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(hasStoragePermission) {
        if (hasStoragePermission) {
            isPermissionPassed = true
        }
    }

    val currentTab by viewModel.currentTab.collectAsState()
    val activeDialog by viewModel.activeDialog.collectAsState()
    val currentViewingPdf by viewModel.currentViewingPdf.collectAsState()
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()

    val tabs = listOf(
        NavigationTab.HOME,
        NavigationTab.LIBRARY,
        NavigationTab.FAVORITES,
        NavigationTab.SETTINGS
    )
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })

    // Sync pager swipe gesture -> viewModel.currentTab
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (page in tabs.indices && tabs[page] != viewModel.currentTab.value) {
                viewModel.setTab(tabs[page])
            }
        }
    }

    // Sync tab click -> pager smooth animation
    LaunchedEffect(currentTab) {
        val targetIndex = tabs.indexOf(currentTab)
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    // Handle snackbars
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    if (!isSplashFinished) {
        SplashScreen(
            onSplashFinished = {
                isSplashFinished = true
            }
        )
    } else if (!isPermissionPassed) {
        PermissionScreen(
            onPermissionGranted = {
                isPermissionPassed = true
                viewModel.scanDevice()
            },
            onSkipOrContinue = {
                isPermissionPassed = true
            }
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (currentViewingPdf == null) {
                    PdfBottomNav(
                        viewModel = viewModel,
                        onTabClick = { clickedTab ->
                            val index = tabs.indexOf(clickedTab)
                            if (index >= 0) {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (currentViewingPdf == null) innerPadding.calculateBottomPadding() else 0.dp)
            ) {
                // If viewing a PDF document, show PDF Viewer screen
                if (currentViewingPdf != null) {
                    PdfViewerScreen(
                        pdf = currentViewingPdf!!,
                        viewModel = viewModel
                    )
                } else {
                    // Smooth Swipeable Tabs with HorizontalPager
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = true,
                        beyondViewportPageCount = 1,
                        key = { page -> tabs[page].name }
                    ) { page ->
                        when (tabs[page]) {
                            NavigationTab.HOME -> HomeScreen(viewModel = viewModel)
                            NavigationTab.LIBRARY -> PdfLibraryScreen(viewModel = viewModel)
                            NavigationTab.FAVORITES -> FavoritesScreen(viewModel = viewModel)
                            NavigationTab.SETTINGS -> SettingsScreen(viewModel = viewModel)
                        }
                    }
                }

                // Global Dialogs
                when (val dialog = activeDialog) {
                    is ActiveDialog.Rename -> {
                        RenamePdfDialog(
                            pdf = dialog.pdf,
                            onDismiss = { viewModel.dismissDialog() },
                            onConfirm = { newName -> viewModel.renamePdf(dialog.pdf, newName) }
                        )
                    }
                    is ActiveDialog.Delete -> {
                        DeletePdfDialog(
                            pdf = dialog.pdf,
                            onDismiss = { viewModel.dismissDialog() },
                            onConfirm = { viewModel.deletePdf(dialog.pdf) }
                        )
                    }
                    is ActiveDialog.Details -> {
                        FileDetailsDialog(
                            pdf = dialog.pdf,
                            onDismiss = { viewModel.dismissDialog() }
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}

