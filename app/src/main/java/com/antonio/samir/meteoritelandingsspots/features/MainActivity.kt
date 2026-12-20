package com.antonio.samir.meteoritelandingsspots.features

import android.content.res.Resources
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.rememberNavBackStack
import com.antonio.samir.meteoritelandingsspots.BuildConfig
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.theme.MeteoriteLandingsTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /**
     * Whether the UI is rendering its dark theme, or null until the first composition decides.
     * Read by [applySystemBarStyle]'s dark-mode detection.
     */
    private var isAppInDarkTheme: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        // Edge-to-edge has had no opt-out since targetSdk 35; opting in explicitly means the
        // system bars are transparent and Compose owns the inset handling. Called this early so
        // the first frame is already edge-to-edge; at this point it can only follow the system
        // theme, and the composition corrects it below once the stored theme is known.
        applySystemBarStyle()
        super.onCreate(savedInstanceState)

        // Hold the splash until the persisted theme has been read, so the first frame is already
        // the right colour instead of flashing light before DataStore emits.
        splashScreen.setKeepOnScreenCondition { !viewModel.themeState.value.isResolved }

        setContent {
            val themeState by viewModel.themeState.collectAsStateWithLifecycle()
            val darkTheme = themeState.isDark ?: isSystemInDarkTheme()

            // The status and navigation bar icons have to follow the theme the app renders, not
            // the system one: with the system light and the app forced dark, the icons stayed
            // dark on a dark bar and disappeared.
            DisposableEffect(darkTheme) {
                isAppInDarkTheme = darkTheme
                applySystemBarStyle()
                onDispose {}
            }

            MeteoriteLandingsTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val backStack = rememberNavBackStack(NavigationKey.List)

                    Box(Modifier.fillMaxSize()) {
                        // No BackHandler here: NavDisplay registers its own predictive-back
                        // handler, and a second one competing for the same stack could double-pop.
                        MeteoriteNavDisplay(backStack = backStack)

                        if (BuildConfig.DEBUG) {
                            ExtendedFloatingActionButton(
                                onClick = { backStack.add(NavigationKey.Debug) },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(16.dp),
                            ) {
                                Text(text = "Debug")
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * (Re)applies edge-to-edge with bar icons matching [isAppInDarkTheme].
     *
     * The detection reads the field at call time rather than capturing a value, because
     * enableEdgeToEdge keeps the styles from its *first* call and re-runs them on every
     * configuration change it observes; a captured value there would quietly put the
     * system-theme icons back. Both bars use transparent scrims: with the `auto` style on API 29+
     * (minSdk is 30) the scrim colours are never used — the bars stay transparent and the system
     * enforces navigation bar contrast itself — so this matches the default enableEdgeToEdge().
     */
    private fun applySystemBarStyle() {
        val detectDarkMode = { resources: Resources ->
            isAppInDarkTheme ?: resources.configuration.isNightModeActive
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT, detectDarkMode),
            navigationBarStyle = SystemBarStyle.auto(
                Color.TRANSPARENT,
                Color.TRANSPARENT,
                detectDarkMode,
            ),
        )
    }
}
