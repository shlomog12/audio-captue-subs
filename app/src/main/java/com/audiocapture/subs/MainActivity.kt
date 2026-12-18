package com.audiocapture.subs

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.audiocapture.subs.capture.AudioCaptureService
import com.audiocapture.subs.ui.MainViewModel
import com.audiocapture.subs.ui.PermissionStatus
import com.audiocapture.subs.ui.PermissionStep
import com.audiocapture.subs.ui.components.PermissionDialog
import com.audiocapture.subs.ui.screens.AppearanceScreen
import com.audiocapture.subs.ui.screens.HistoryScreen
import com.audiocapture.subs.ui.screens.HomeScreen
import com.audiocapture.subs.ui.screens.OnboardingScreen
import com.audiocapture.subs.ui.screens.ProviderScreen
import com.audiocapture.subs.ui.theme.LiveSubsTheme
import com.audiocapture.subs.update.UpdateCheckWorker
import com.audiocapture.subs.update.UpdateManager

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var permissions by mutableStateOf(PermissionStatus(overlay = false, audio = false, notifications = false))
    private var pendingDialog by mutableStateOf<PermissionStep?>(null)
    private var navigationRequest by mutableStateOf<String?>(null)

    /** True while walking through the permissions as part of pressing "Start". */
    private var startingCapture = false

    private val overlayPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshPermissions()
            if (!permissions.overlay) toast(R.string.error_overlay_permission) else continueStartIfPending()
        }

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            refreshPermissions()
            if (results[Manifest.permission.RECORD_AUDIO] == true) {
                continueStartIfPending()
            } else {
                startingCapture = false
                if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
                    // Permanently denied: only the system settings can grant it now.
                    openAppSettings()
                }
                toast(R.string.error_audio_permission)
            }
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshPermissions() }

    private val installPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            UpdateManager.onInstallPermissionResult(this)
        }

    private val screenCaptureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            startingCapture = false
            val data = result.data
            if (result.resultCode == RESULT_OK && data != null) {
                ContextCompat.startForegroundService(
                    this, AudioCaptureService.startIntent(this, result.resultCode, data),
                )
            } else {
                toast(R.string.error_capture_permission)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        refreshPermissions()
        setContent {
            LiveSubsTheme { AppContent() }
        }
        UpdateCheckWorker.schedule(this, viewModel.autoCheckUpdates)
        if (viewModel.autoCheckUpdates) UpdateManager.check()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
        viewModel.refreshFromStorage()
    }

    @Composable
    private fun AppContent() {
        val navController = rememberNavController()
        val running by AudioCaptureService.running.collectAsStateWithLifecycle()
        val paused by AudioCaptureService.paused.collectAsStateWithLifecycle()
        val updateState by UpdateManager.state.collectAsStateWithLifecycle()

        LaunchedEffect(navigationRequest) {
            navigationRequest?.let { route ->
                navController.navigate(route) { launchSingleTop = true }
                navigationRequest = null
            }
        }

        NavHost(
            navController = navController,
            startDestination = if (viewModel.onboardingCompleted) Routes.HOME else Routes.ONBOARDING,
            enterTransition = {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start) + fadeIn()
            },
            exitTransition = { fadeOut() },
            popEnterTransition = { fadeIn() },
            popExitTransition = {
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End) + fadeOut()
            },
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(viewModel) {
                    viewModel.completeOnboarding()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            }
            composable(Routes.HOME) {
                HomeScreen(
                    viewModel = viewModel,
                    running = running,
                    paused = paused,
                    permissions = permissions,
                    onStartStop = {
                        if (running) startService(AudioCaptureService.stopIntent(this@MainActivity))
                        else startCaptureFlow()
                    },
                    onPauseToggle = { startService(AudioCaptureService.togglePauseIntent(this@MainActivity)) },
                    onRequestPermission = { step ->
                        startingCapture = false
                        pendingDialog = step
                    },
                    onOpenProvider = { navController.navigate(Routes.PROVIDER) },
                    onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                    updateState = updateState,
                    onUpdate = { UpdateManager.downloadAndInstall(this@MainActivity, it) },
                    onGrantInstallPermission = ::requestInstallPermission,
                )
            }
            composable(Routes.PROVIDER) { ProviderScreen(viewModel) { navController.popBackStack() } }
            composable(Routes.APPEARANCE) {
                AppearanceScreen(
                    viewModel = viewModel,
                    updateState = updateState,
                    onCheckForUpdates = UpdateManager::check,
                    onUpdate = { UpdateManager.downloadAndInstall(this@MainActivity, it) },
                    onGrantInstallPermission = ::requestInstallPermission,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.HISTORY) { HistoryScreen(viewModel) { navController.popBackStack() } }
        }

        pendingDialog?.let { step ->
            PermissionDialog(
                step = step,
                onConfirm = { onDialogConfirmed(step) },
                onDismiss = {
                    pendingDialog = null
                    startingCapture = false
                },
            )
        }
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_START_CAPTURE -> if (!AudioCaptureService.running.value) startCaptureFlow()
            ACTION_OPEN_PROVIDER -> navigationRequest = Routes.PROVIDER
            ACTION_SHOW_UPDATE -> UpdateManager.check()
        }
    }

    /** Walks through each prerequisite in turn; every permission result re-enters here. */
    private fun startCaptureFlow() {
        if (!viewModel.isProviderReady) {
            toast(R.string.error_api_key_missing)
            navigationRequest = Routes.PROVIDER
            return
        }
        startingCapture = true
        refreshPermissions()
        pendingDialog = when {
            !permissions.overlay -> PermissionStep.OVERLAY
            !permissions.audio -> PermissionStep.AUDIO
            !viewModel.screenShareHintSeen -> PermissionStep.SCREEN_SHARE
            else -> null
        }
        if (pendingDialog == null) launchScreenCapture()
    }

    private fun continueStartIfPending() {
        if (startingCapture) startCaptureFlow()
    }

    private fun onDialogConfirmed(step: PermissionStep) {
        pendingDialog = null
        when (step) {
            PermissionStep.OVERLAY -> overlayPermissionLauncher.launch(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            PermissionStep.AUDIO -> audioPermissionLauncher.launch(audioPermissions())
            PermissionStep.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            PermissionStep.SCREEN_SHARE -> {
                viewModel.markScreenShareHintSeen()
                launchScreenCapture()
            }
        }
    }

    private fun launchScreenCapture() {
        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun audioPermissions(): Array<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

    private fun refreshPermissions() {
        permissions = PermissionStatus(
            overlay = Settings.canDrawOverlays(this),
            audio = isGranted(Manifest.permission.RECORD_AUDIO),
            notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                isGranted(Manifest.permission.POST_NOTIFICATIONS),
        )
    }

    private fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun toast(messageRes: Int) = Toast.makeText(this, messageRes, Toast.LENGTH_LONG).show()

    private object Routes {
        const val ONBOARDING = "onboarding"
        const val HOME = "home"
        const val PROVIDER = "provider"
        const val APPEARANCE = "appearance"
        const val HISTORY = "history"
    }

    companion object {
        const val ACTION_START_CAPTURE = "com.audiocapture.subs.action.START_CAPTURE"
        const val ACTION_OPEN_PROVIDER = "com.audiocapture.subs.action.OPEN_PROVIDER"
        const val ACTION_SHOW_UPDATE = "com.audiocapture.subs.action.SHOW_UPDATE"
    }

    private fun requestInstallPermission() {
        installPermissionLauncher.launch(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
        )
    }
}
