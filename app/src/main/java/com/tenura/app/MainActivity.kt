package com.tenura.app

import com.tenura.app.ui.components.CrashReportPrompt
import com.tenura.app.ui.backup.checkDrivePermissionQuietly
import com.tenura.app.ui.backup.DriveReconnectPrompt
import com.tenura.app.ui.components.SheetHostLayer
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tenura.app.ui.TenuraNavHost
import com.tenura.app.work.Notifier
import com.tenura.app.ui.lock.LockScreen
import com.tenura.app.ui.onboarding.OnboardingPrefs
import com.tenura.app.ui.onboarding.OnboardingScreen
import com.tenura.app.ui.theme.Brand
import com.tenura.app.ui.theme.TenuraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class RootScreen { LOADING, WELCOME, LOCKED, APP }

private const val ROOT_CROSSFADE_MS = 350
private const val STATE_PENDING_OPEN = "pendingOpen"
private val LIGHT_NAV_SCRIM = android.graphics.Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DARK_NAV_SCRIM = android.graphics.Color.argb(0x80, 0x1B, 0x1B, 0x1B)

internal class AppLockSession : ViewModel() {
    enum class Access { CHECK, OPEN, LOCKED }

    var access by mutableStateOf(Access.CHECK)
}

class MainActivity : FragmentActivity() {

    private val container get() = (application as TenuraApp).container
    private val appLock: AppLockSession by viewModels()
    private var recheckLockOnStart = false

    /** Screen requested by a notification ("Remind all", backup problem); consumed once by the nav host. */
    private val pendingOpen = mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Notifier.EXTRA_OPEN)?.let { pendingOpen.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pendingOpen.value = if (savedInstanceState == null) intent?.getStringExtra(Notifier.EXTRA_OPEN)
            else savedInstanceState.getString(STATE_PENDING_OPEN)
        applyScreenshotPolicy(container.security.blockScreenshots.value)
        setContent {
            val appearance by container.appearance.state.collectAsStateWithLifecycle()
            // Settings › Security › Block screenshots: FLAG_SECURE hides the app from screenshots, screen recording
            // and the Recent apps preview. Pop-up sheets are drawn in this same window, so they're covered too.
            val blockScreenshots by container.security.blockScreenshots.collectAsStateWithLifecycle()
            LaunchedEffect(blockScreenshots) { applyScreenshotPolicy(blockScreenshots) }
            val dark = appearance.theme.isDark(isSystemInDarkTheme())
            // Status/navigation bar icons follow the app's theme, not just the phone's.
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_NAV_SCRIM, DARK_NAV_SCRIM) { dark },
                )
            }
            TenuraTheme(dark = dark, scale = appearance.size.scale) {
                // Every pop-up sheet is drawn in this layer, inside the app's edge-to-edge window, so it always sits
                // above the navigation bar and keyboard.
                SheetHostLayer { AppRoot() }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_PENDING_OPEN, pendingOpen.value)
        super.onSaveInstanceState(outState)
    }

    private fun applyScreenshotPolicy(blockScreenshots: Boolean) {
        if (blockScreenshots) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStart() {
        super.onStart()
        // A rotation keeps the current session. An in-progress device credential prompt can return to the lock screen.
        if (recheckLockOnStart && (appLock.access != AppLockSession.Access.LOCKED || !canAuthenticate())) {
            appLock.access = AppLockSession.Access.CHECK
        }
        recheckLockOnStart = false
    }

    override fun onStop() {
        recheckLockOnStart = !isChangingConfigurations
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // Creates this month's charges as soon as the app is opened in a new month.
        lifecycleScope.launch { runCatching { container.repository.runDailyBilling() } }
        // Notices early if Google has withdrawn Drive permission, so the owner can reconnect before a nightly run fails.
        lifecycleScope.launch { runCatching { checkDrivePermissionQuietly(this@MainActivity) } }
    }

    @Composable
    private fun AppRoot() {
        val settings by container.repository.settings.collectAsStateWithLifecycle(initialValue = null)
        var onboarded by rememberSaveable { mutableStateOf(OnboardingPrefs.isDone(this@MainActivity)) }

        val current = settings
        val access = appLock.access
        LaunchedEffect(current != null, access) {
            if (current != null && access == AppLockSession.Access.CHECK) {
                appLock.access = if (current.biometricLock && canAuthenticate()) {
                    AppLockSession.Access.LOCKED
                } else {
                    AppLockSession.Access.OPEN
                }
            }
        }
        val checkingLock = current?.biometricLock == true && access == AppLockSession.Access.CHECK
        val screen = when {
            current == null || checkingLock -> RootScreen.LOADING
            !onboarded -> RootScreen.WELCOME
            access == AppLockSession.Access.LOCKED -> RootScreen.LOCKED
            else -> RootScreen.APP
        }
        LaunchedEffect(screen, Brand.isDark) {
            if (screen != RootScreen.APP) {
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
            }
        }
        val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        LaunchedEffect(screen) {
            if (screen != RootScreen.APP || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@LaunchedEffect
            delay(ROOT_CROSSFADE_MS.toLong())
            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                container.messaging.markNotificationPermissionAsked()
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val screenState = rememberSaveableStateHolder()
        val content: @Composable (RootScreen) -> Unit = { target ->
            when (target) {
                RootScreen.LOADING -> Box(Modifier.fillMaxSize().background(Brand.Teal))
                RootScreen.WELCOME -> OnboardingScreen(onFinish = {
                    OnboardingPrefs.markDone(this@MainActivity)
                    onboarded = true
                })
                RootScreen.LOCKED -> LockScreen(onUnlock = { authenticate { appLock.access = AppLockSession.Access.OPEN } })
                RootScreen.APP -> screenState.SaveableStateProvider(RootScreen.APP.name) {
                    TenuraNavHost(
                        onRestartRequired = { restartApp() },
                        openRequest = pendingOpen.value,
                        onOpenHandled = { pendingOpen.value = null },
                    )
                }
            }
        }
        if (checkingLock || screen == RootScreen.LOCKED) {
            // Remove the open screen immediately so its content is never drawn under the lock screen.
            content(screen)
        } else {
            Crossfade(targetState = screen, animationSpec = tween(ROOT_CROSSFADE_MS), label = "root", content = content)
        }
        // Over any screen once the app is open (never on the lock screen or the welcome tour).
        if (screen == RootScreen.APP) { CrashReportPrompt(); DriveReconnectPrompt() }
        LaunchedEffect(screen) {
            if (screen == RootScreen.LOCKED) authenticate { appLock.access = AppLockSession.Access.OPEN }
        }
    }

    private fun canAuthenticate(): Boolean =
        BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS

    private fun authenticate(onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            },
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock " + getString(R.string.app_name))
                .setSubtitle("Use your fingerprint, face or screen lock")
                .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                .build()
        )
    }

    /** Used after restoring a backup so every screen reloads from the restored database. */
    private fun restartApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
        Runtime.getRuntime().exit(0)
    }
}
