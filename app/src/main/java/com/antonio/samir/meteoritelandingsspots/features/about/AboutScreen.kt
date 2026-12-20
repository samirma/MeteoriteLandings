package com.antonio.samir.meteoritelandingsspots.features.about

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.antonio.samir.meteoritelandingsspots.BuildConfig
import com.antonio.samir.meteoritelandingsspots.R
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.components.MeteoriteDetailTopBar
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.theme.MeteoriteLandingsTheme

const val TAG_ABOUT_SCREEN = "about_screen"
const val TAG_ABOUT_APP_SETTINGS = "about_app_settings"

/**
 * About and privacy.
 *
 * Google Play requires an app that requests location to make its privacy information reachable
 * from inside the app, not only from the store listing. The text lives in string resources rather
 * than behind a link, so it is readable offline and changes together with the code it describes.
 */
@Composable
fun AboutScreenNavigation(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    AboutScreen(
        versionName = BuildConfig.VERSION_NAME,
        onBack = onBack,
        onOpenAppSettings = { context.openAppDetailsSettings() },
        modifier = modifier,
    )
}

@Composable
fun AboutScreen(
    versionName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAppSettings: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier.testTag(TAG_ABOUT_SCREEN),
        topBar = { MeteoriteDetailTopBar(title = stringResource(R.string.about), onBack = onBack) },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Inside the scroll, so the last section can scroll clear of the navigation bar
                // instead of the whole column being cut off above it.
                .padding(contentPadding)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.about_version, versionName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AboutSection(title = R.string.about_privacy_title, body = R.string.about_privacy_body)

            AboutSection(title = R.string.about_location_title, body = R.string.about_location_body) {
                // Next to the sentence that mentions the system settings, so the way to act on it
                // is where the user reads about it.
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TAG_ABOUT_APP_SETTINGS),
                ) {
                    Text(stringResource(R.string.about_open_app_settings))
                }
            }

            AboutSection(title = R.string.about_maps_title, body = R.string.about_maps_body)

            AboutSection(
                title = R.string.about_place_names_title,
                body = R.string.about_place_names_body,
            )

            AboutSection(
                title = R.string.about_data_source_title,
                body = R.string.about_data_source_body,
            )
        }
    }
}

/**
 * A titled block of text. Titles are marked as headings so TalkBack users can jump between
 * sections instead of listening to the whole page in order.
 */
@Composable
private fun AboutSection(
    @StringRes title: Int,
    @StringRes body: Int,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        action()
    }
}

/**
 * Opens this app's page in the system settings, where location access can be changed or revoked.
 *
 * Some OEM and managed-profile builds have no activity for this action; failing to open settings
 * must not crash the screen that explains privacy.
 */
private fun Context.openAppDetailsSettings() {
    try {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null),
            )
        )
    } catch (_: ActivityNotFoundException) {
        // Nothing to open. The button simply does nothing on such a device.
    }
}

@PreviewLightDark
@Composable
private fun AboutScreenPreview() {
    MeteoriteLandingsTheme {
        AboutScreen(versionName = "2.0.1", onBack = {})
    }
}

@PreviewFontScale
@Composable
private fun AboutScreenFontScalePreview() {
    MeteoriteLandingsTheme {
        AboutScreen(versionName = "2.0.1", onBack = {})
    }
}
