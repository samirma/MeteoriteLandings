package com.antonio.samir.meteoritelandingsspots.designsystem.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.antonio.samir.meteoritelandingsspots.R
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.theme.MeteoriteLandingsTheme
import com.antonio.samir.meteoritelandingsspots.designsystem.ui.theme.MeteoriteTheme
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState

const val TAG_METEORITE_DETAIL = "meteorite_detail"
const val TAG_DETAIL_MAP = "detail_map"
const val TAG_DETAIL_LOCATION_UNKNOWN = "detail_location_unknown"

/**
 * @property mass grouped for the locale but without a unit, e.g. "1,234"; the unit is added from
 *   a string resource where it is shown. Blank when unknown, like the other text fields.
 * @property latitude null when the landing position is not recorded. These used to be non-null
 *   with 0.0 standing in for "unknown", which put a confident pin in the Gulf of Guinea.
 */
@Immutable
data class MeteoriteView(
    val id: Int,
    val name: String,
    val yearString: String,
    val address: String,
    val type: String,
    val mass: String,
    val latitude: Double?,
    val longitude: Double?,
)

@Composable
fun MeteoriteDetail(
    meteoriteView: MeteoriteView,
    modifier: Modifier = Modifier,
) {
    // The map used to take weight(1f) of a non-scrolling column: in phone landscape, or once the
    // rows grew at large font scales, it was squeezed to a sliver and the rows could be cut off.
    // Now the map gets a share of the available height with a usable floor, and the column
    // scrolls whenever map and rows together do not fit. Drags that start on the map still pan
    // the map; the rows below stay reachable by scrolling from anywhere outside it.
    BoxWithConstraints(modifier = modifier.testTag(TAG_METEORITE_DETAIL)) {
        val mapHeight = if (constraints.hasBoundedHeight) {
            (maxHeight * MAP_HEIGHT_FRACTION).coerceAtLeast(MIN_MAP_HEIGHT)
        } else {
            MIN_MAP_HEIGHT
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            val latitude = meteoriteView.latitude
            val longitude = meteoriteView.longitude
            val locationModifier = Modifier
                .fillMaxWidth()
                .height(mapHeight)
            if (latitude != null && longitude != null) {
                MeteoriteMap(
                    meteoriteView = meteoriteView,
                    latitude = latitude,
                    longitude = longitude,
                    modifier = locationModifier,
                )
            } else {
                UnknownLocation(modifier = locationModifier)
            }

            LineDetail(R.drawable.ic_globe, R.string.detail_location, meteoriteView.address)
            LineDetail(
                icon = R.drawable.ic_weight,
                labelRes = R.string.detail_mass,
                // A bare "720" said nothing about the unit; the old label "Mass in grams" was
                // only ever heard by TalkBack users.
                value = if (meteoriteView.mass.isBlank()) {
                    ""
                } else {
                    stringResource(R.string.detail_mass_value, meteoriteView.mass)
                },
            )
            LineDetail(R.drawable.ic_type, R.string.detail_type, meteoriteView.type)
            LineDetail(R.drawable.ic_crash, R.string.detail_year, meteoriteView.yearString)
        }
    }
}

@Composable
private fun MeteoriteMap(
    meteoriteView: MeteoriteView,
    latitude: Double,
    longitude: Double,
    modifier: Modifier = Modifier,
) {
    val target = remember(latitude, longitude) { LatLng(latitude, longitude) }

    // Keyed on the meteorite id: without a key the camera state was reused across meteorites,
    // which is what commit 2d0a7f3 worked around with a LaunchedEffect that re-centred the map
    // on every coordinate change — and which also fought any manual pan.
    //
    // The identity lives in key() rather than in rememberCameraPositionState's own `key` parameter,
    // which is deprecated. Both do the same thing — give the underlying rememberSaveable a fresh
    // slot per meteorite — but key() changes the composition group, so it does not depend on an
    // API that is on its way out.
    val cameraPositionState = key(meteoriteView.id) {
        rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(target, DEFAULT_ZOOM)
        }
    }
    val markerState = rememberUpdatedMarkerState(position = target)

    // Stated explicitly rather than left to the default. Since maps-compose 8.6 the default is
    // FOLLOW_SYSTEM, but this app has its own theme switch: in-app light on a dark-system phone
    // would otherwise get a dark map inside a light screen. The SDK's own dark scheme also
    // replaces the hand-written JSON style this used to apply.
    val colorScheme = if (MeteoriteTheme.isDark) {
        ComposeMapColorScheme.DARK
    } else {
        ComposeMapColorScheme.LIGHT
    }

    val description = stringResource(R.string.detail_map_description, meteoriteView.name)
    GoogleMap(
        modifier = modifier
            .testTag(TAG_DETAIL_MAP)
            .semantics { contentDescription = description },
        cameraPositionState = cameraPositionState,
        mapColorScheme = colorScheme,
        uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
    ) {
        Marker(state = markerState, title = meteoriteView.name, snippet = meteoriteView.address)
    }
}

/**
 * Takes the map's place when there are no coordinates, so the layout does not jump and the
 * absence reads as a fact about the record rather than as a map that failed to load.
 */
@Composable
private fun UnknownLocation(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(24.dp)
            .testTag(TAG_DETAIL_LOCATION_UNKNOWN),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Image, not Icon: a multi-colour vector that a tint would flatten.
            Image(
                painter = painterResource(id = R.drawable.ic_map),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = stringResource(R.string.detail_location_unknown),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/**
 * One fact about the meteorite: icon, a visible label, and the value.
 *
 * The label used to exist only as a contentDescription, so sighted users saw a bare "720" next to
 * an icon. That description also sat on the Row while the value Text remained a separate node,
 * so TalkBack stopped on — and read — each row twice. The row is now one merged node that reads
 * "Mass, 720 g". A row with nothing to say is not drawn at all rather than shown empty.
 */
@Composable
private fun LineDetail(
    @DrawableRes icon: Int,
    @StringRes labelRes: Int,
    value: String,
) {
    if (value.isBlank()) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        // Image, not Icon: these are multi-colour vectors that a tint would flatten.
        Image(
            painter = painterResource(id = icon),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.padding(start = 16.dp)) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * Share of the available height given to the map. On a typical portrait phone that still leaves
 * room for the four rows below without scrolling, as the old weight(1f) layout did.
 */
private const val MAP_HEIGHT_FRACTION = 0.55f

/** Below this a map is too small to pan or read, so the column scrolls instead. */
private val MIN_MAP_HEIGHT: Dp = 240.dp

private const val DEFAULT_ZOOM = 10f

private val previewMeteorite = MeteoriteView(
    id = 1,
    name = "Aachen",
    yearString = "1880",
    address = "Aachen, Nordrhein-Westfalen, Germany",
    type = "L5",
    mass = "21",
    latitude = 50.775,
    longitude = 6.08333,
)

@PreviewLightDark
@Composable
private fun MeteoriteDetailPreview() {
    MeteoriteLandingsTheme {
        MeteoriteDetail(meteoriteView = previewMeteorite)
    }
}

@PreviewLightDark
@Composable
private fun MeteoriteDetailUnknownLocationPreview() {
    MeteoriteLandingsTheme {
        MeteoriteDetail(
            meteoriteView = previewMeteorite.copy(
                address = "",
                yearString = "",
                latitude = null,
                longitude = null,
            )
        )
    }
}

@PreviewFontScale
@Composable
private fun MeteoriteDetailFontScalePreview() {
    MeteoriteLandingsTheme {
        MeteoriteDetail(meteoriteView = previewMeteorite.copy(latitude = null, longitude = null))
    }
}

@Preview(name = "Phone landscape", widthDp = 800, heightDp = 340)
@Composable
private fun MeteoriteDetailLandscapePreview() {
    MeteoriteLandingsTheme {
        MeteoriteDetail(meteoriteView = previewMeteorite.copy(latitude = null, longitude = null))
    }
}
