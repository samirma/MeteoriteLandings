package com.antonio.samir.meteoritelandingsspots.common.ui.extension

import android.location.Location
import com.antonio.samir.meteoritelandingsspots.data.model.Meteorite
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** The meteorite's coordinates as an Android [Location], or null if it has none. */
private fun Meteorite.toAndroidLocation(): Location? {
    val latitude = this.latitude ?: return null
    val longitude = this.longitude ?: return null
    return Location(PROVIDER).apply {
        this.latitude = latitude
        this.longitude = longitude
    }
}

/**
 * Distance from [currentLocation] in whole kilometres, formatted for display, or null when either
 * position is unknown.
 *
 * Never shown in metres: the app only has the user's approximate location, which the system
 * fuzzes by a few kilometres, so "350 m" would be invented precision.
 */
fun Meteorite.distanceTextFrom(currentLocation: Location?): String? {
    if (currentLocation == null) return null
    val meteoriteLocation = toAndroidLocation() ?: return null
    val kilometres = (currentLocation.distanceTo(meteoriteLocation) / 1000).roundToInt()
    val number = NumberFormat.getInstance(Locale.getDefault())
    return if (kilometres < 1) "< ${number.format(1)} km" else "${number.format(kilometres)} km"
}

/** Mass in grams, grouped for the current locale. */
fun Meteorite.massText(): String? =
    massInGrams?.let { NumberFormat.getInstance(Locale.getDefault()).format(it) }

private const val PROVIDER = "meteorite"
