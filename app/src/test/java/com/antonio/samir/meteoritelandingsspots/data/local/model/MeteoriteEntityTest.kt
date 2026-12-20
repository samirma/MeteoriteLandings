package com.antonio.samir.meteoritelandingsspots.data.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeteoriteEntityTest {

    @Test
    fun `parses the NASA timestamp with milliseconds`() {
        assertEquals(1880, "1880-01-01T00:00:00.000".toLandingYear())
    }

    @Test
    fun `parses the NASA timestamp without milliseconds`() {
        assertEquals(1951, "1951-01-01T00:00:00".toLandingYear())
    }

    @Test
    fun `falls back to a bare year`() {
        assertEquals(2012, "2012".toLandingYear())
    }

    @Test
    fun `returns null for blank or unparseable years`() {
        assertNull(null.toLandingYear())
        assertNull("".toLandingYear())
        assertNull("   ".toLandingYear())
        assertNull("not a date".toLandingYear())
    }

    @Test
    fun `maps to the domain model with parsed numbers`() {
        val domain = MeteoriteEntity(
            id = 1,
            mass = "21",
            nametype = "Valid",
            recclass = "L5",
            name = "Aachen",
            fall = "Fell",
            year = "1880-01-01T00:00:00.000",
            reclong = 6.08333,
            reclat = 50.775,
            address = "Aachen, Germany",
        ).toDomain()

        assertEquals(1, domain.id)
        assertEquals("Aachen", domain.name)
        assertEquals(21.0, domain.massInGrams!!, 0.001)
        assertEquals(1880, domain.year)
        assertEquals(50.775, domain.latitude!!, 0.0001)
        assertEquals("Aachen, Germany", domain.address)
    }

    @Test
    fun `treats a blank address as absent`() {
        // The old geocoder wrote " " on failure, which is not the same as "has an address".
        val domain = MeteoriteEntity(id = 1, address = " ").toDomain()
        assertNull(domain.address)
    }

    @Test
    fun `a zero-zero coordinate is an unknown location, not a place`() {
        // NASA's placeholder for an unrecorded landing site. Passed through, it drew a map pin in
        // the Gulf of Guinea for some 6,200 meteorites.
        val domain = MeteoriteEntity(id = 1, reclat = 0.0, reclong = 0.0).toDomain()

        assertNull(domain.latitude)
        assertNull(domain.longitude)
    }

    @Test
    fun `a coordinate that is not on Earth is an unknown location`() {
        // Meridiani Planum, found on Mars, is recorded at longitude 354.47.
        val domain = MeteoriteEntity(id = 1, reclat = -1.94617, reclong = 354.47333).toDomain()

        assertNull(domain.latitude)
        assertNull(domain.longitude)
    }

    @Test
    fun `a coordinate on the equator or the prime meridian is kept`() {
        val domain = MeteoriteEntity(id = 1, reclat = 0.0, reclong = 37.5).toDomain()

        assertEquals(0.0, domain.latitude!!, 0.0)
        assertEquals(37.5, domain.longitude!!, 0.0)
    }

    @Test
    fun `survives a mass that is not a number`() {
        val domain = MeteoriteEntity(id = 1, mass = "unknown").toDomain()
        assertNull(domain.massInGrams)
    }
}
