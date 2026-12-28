package com.soumit.technovision

import android.animation.ObjectAnimator
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.rememberNavController
import com.soumit.technovision.data.local.ThemeMode
import com.soumit.technovision.navigation.AppNavHost
import com.soumit.technovision.navigation.Screen
import com.soumit.technovision.ui.common.TechnoVisionLogo
import com.soumit.technovision.ui.screens.update.UpdateScreen
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import dagger.hilt.android.AndroidEntryPoint

private enum class LaunchStage {
    LOADING,
    FORCE_UPDATE,
    READY
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { splashScreenView ->
            ObjectAnimator.ofFloat(splashScreenView.view, View.ALPHA, 1f, 0f).apply {
                duration = 200L
                doOnEnd { splashScreenView.remove() }
                start()
            }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }

            TechnoVisionTheme(
                darkTheme = darkTheme,
                oled = uiState.oledBlack,
                dynamicColor = uiState.dynamicColor
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    val launchStage = when {
                        uiState.isLoadingRole || uiState.isLoadingData || uiState.startDestination == null -> {
                            LaunchStage.LOADING
                        }
                        else -> LaunchStage.READY
                    }
                    val fixedStartDestination = remember(launchStage == LaunchStage.READY) {
                        uiState.startDestination ?: Screen.Auth
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = launchStage,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)) +
                                    scaleIn(
                                        initialScale = 0.97f,
                                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                                    )) togetherWith
                                    (fadeOut(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                                        scaleOut(
                                            targetScale = 1.05f,
                                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                                        ))
                            },
                            label = "launch_stage_transition"
                        ) { stage ->
                            when (stage) {
                                LaunchStage.LOADING -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TechnoVisionLogo(
                                            modifier = Modifier.size(80.dp),
                                            isAnimating = true
                                        )
                                    }
                                }

                                LaunchStage.FORCE_UPDATE,
                                LaunchStage.READY -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(
                                                if (uiState.isForceUpdateRequired) {
                                                    Modifier.clearAndSetSemantics {}
                                                } else Modifier
                                            )
                                    ) {
                                        AppNavHost(
                                            navController = navController,
                                            startDestination = fixedStartDestination
                                        )
                                    }
                                    LaunchedEffect(navController) {
                                        viewModel.navigationEvents.collect { destination ->
                                            if (navController.currentDestination?.hasRoute(destination::class) != true) {
                                                navController.navigate(destination) {
                                                    popUpTo(navController.graph.id) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (launchStage == LaunchStage.READY && uiState.isForceUpdateRequired) {
                            UpdateScreen(
                                onBack = {},
                                isForced = true
                            )
                        }
                    }
                }
            }
        }
    }
}
