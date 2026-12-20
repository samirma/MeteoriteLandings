package com.antonio.samir.meteoritelandingsspots.data.local.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.antonio.samir.meteoritelandingsspots.data.model.Meteorite
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Room representation of a meteorite landing.
 *
 * Column names are kept as they are in the shipped `meteorites_v2.db` asset. `reclat`/`reclong`
 * are REAL (they were TEXT until schema v2) because the distance ordering does arithmetic on
 * them — SQLite would otherwise coerce every row on every query and sort malformed values as 0.
 */
@Entity(tableName = "meteorites")
data class MeteoriteEntity(
    @PrimaryKey val id: Int,
    val mass: String? = null,
    val nametype: String? = null,
    val recclass: String? = null,
    val name: String? = null,
    val fall: String? = null,
    val year: String? = null,
    val reclong: Double? = null,
    val reclat: Double? = null,
    val address: String? = null,
)

/** Projection used to carry existing addresses across a remote refresh. */
data class MeteoriteAddress(val id: Int, val address: String)

private val YEAR_FORMATS = listOf(
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS"),
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
)

/**
 * NASA publishes the landing date as an ISO timestamp, with and without milliseconds depending on
 * the row. Only the year is ever displayed, so parse it once here instead of at every render.
 */
internal fun String?.toLandingYear(): Int? {
    val raw = this?.trim().orEmpty()
    if (raw.isEmpty()) return null
    for (format in YEAR_FORMATS) {
        try {
            return LocalDateTime.parse(raw, format).year
        } catch (_: DateTimeParseException) {
            // Not this format; try the next one.
        }
    }
    // Fall back to a bare year, which some rows use.
    return raw.take(4).toIntOrNull()
}

/**
 * NASA records an unknown landing site as exactly 0°, 0° — about 6,200 rows, mostly Antarctic
 * finds. Passed through as coordinates they put a map pin in the Gulf of Guinea and a distance
 * on the list, both of which are simply wrong, so the domain model carries no location for them.
 *
 * Coordinates outside ±90° / ±180° are not a location either. The dataset has one: Meridiani
 * Planum, found by the Opportunity rover, is recorded at longitude 354° — on Mars. The platform
 * geocoder throws on such a value rather than answering.
 */
private val MeteoriteEntity.hasKnownLocation: Boolean
    get() = reclat != null && reclong != null &&
        reclat in LATITUDE_RANGE && reclong in LONGITUDE_RANGE &&
        !(reclat == 0.0 && reclong == 0.0)

private val LATITUDE_RANGE = -90.0..90.0
private val LONGITUDE_RANGE = -180.0..180.0

fun MeteoriteEntity.toDomain() = Meteorite(
    id = id,
    name = name,
    nameType = nametype,
    recClass = recclass,
    fall = fall,
    massInGrams = mass?.toDoubleOrNull(),
    year = year.toLandingYear(),
    latitude = reclat.takeIf { hasKnownLocation },
    longitude = reclong.takeIf { hasKnownLocation },
    address = address?.takeIf { it.isNotBlank() },
)
