package com.antonio.samir.meteoritelandingsspots.data.local

import androidx.paging.PagingSource
import androidx.room.Room
import com.antonio.samir.meteoritelandingsspots.data.local.database.AppDataBase
import com.antonio.samir.meteoritelandingsspots.data.local.database.MeteoriteDao
import com.antonio.samir.meteoritelandingsspots.data.local.model.MeteoriteEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Exercises the real SQL through an in-memory Room database: the queries are where the list's
 * behaviour actually lives, and a fake repository cannot tell a wrong `WHERE` from a right one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MeteoriteLocalRepositoryImplTest {

    private lateinit var database: AppDataBase
    private lateinit var dao: MeteoriteDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDataBase::class.java,
        ).allowMainThreadQueries().build()
        dao = database.meteoriteDao()
    }

    @After
    fun tearDown() = database.close()

    private fun entity(
        id: Int,
        name: String = "Meteorite $id",
        lat: Double? = 10.0,
        lng: Double? = 10.0,
        address: String? = null,
    ) = MeteoriteEntity(id = id, name = name, reclat = lat, reclong = lng, address = address)

    private suspend fun PagingSource<Int, MeteoriteEntity>.names(loadSize: Int = 100): List<String?> {
        val page = load(PagingSource.LoadParams.Refresh(null, loadSize, false))
        return (page as PagingSource.LoadResult.Page).data.map { it.name }
    }

    @Test
    fun `the alphabetical list is not capped`() = runBlocking {
        // The query used to end in LIMIT 5000, which hid 33,000 of the 38,000 meteorites.
        dao.insertAll((1..6_000).map { entity(it) })

        val page = dao.meteoriteFiltered(filter = "")
            .load(PagingSource.LoadParams.Refresh(null, 30, true)) as PagingSource.LoadResult.Page

        assertEquals(6_000, page.itemsBefore + page.data.size + page.itemsAfter)
    }

    @Test
    fun `nearest first puts the unknown zero-zero locations last`() = runBlocking {
        dao.insertAll(
            listOf(
                entity(1, name = "Unknown", lat = 0.0, lng = 0.0),
                entity(2, name = "Far", lat = 40.0, lng = 40.0),
                entity(3, name = "Near", lat = 1.0, lng = 1.0),
                entity(4, name = "Mars", lat = 2.0, lng = 354.0),
            )
        )

        // Seen from 2°, 2° the placeholder would otherwise sort between the two real rows.
        val names = dao.meteoriteOrderedByLocationFiltered(
            lat = 2.0, lng = 2.0, lngScale = 1.0, filter = "",
        ).names()

        assertEquals(listOf("Near", "Far"), names.take(2))
        assertEquals(setOf("Unknown", "Mars"), names.drop(2).toSet())
    }

    @Test
    fun `the geocoding queue skips placeholders and rows already done, and honours the cursor`() =
        runBlocking {
            dao.insertAll(
                listOf(
                    entity(1),
                    entity(2, lat = 0.0, lng = 0.0),
                    entity(3, address = "Somewhere"),
                    entity(4, lat = null, lng = null),
                    entity(5, address = " "),
                    entity(6),
                    // Not on Earth: the platform geocoder throws on it instead of answering.
                    entity(7, lat = -1.9, lng = 354.5),
                )
            )

            assertEquals(listOf(1, 5, 6), dao.meteoritesWithoutAddress(Int.MIN_VALUE, 10).map { it.id })
            assertEquals(listOf(5, 6), dao.meteoritesWithoutAddress(1, 10).map { it.id })
            assertEquals(3, dao.getMeteoritesWithoutAddressCount())
        }

    @Test
    fun `search treats glob wildcards as the characters that were typed`() = runBlocking {
        dao.insertAll(
            listOf(
                entity(1, name = "Abar al' Uj 001"),
                entity(2, name = "Odd [name]"),
                entity(3, name = "What?"),
                entity(4, name = "Star*"),
            )
        )
        val repository = MeteoriteLocalRepositoryImpl(dao)

        suspend fun search(text: String) = dao.meteoriteFiltered(repository.prepareFilter(text)).names()

        // Unescaped, "[" is an unterminated character class and matches nothing at all.
        assertEquals(listOf("Odd [name]"), search("["))
        // Unescaped, "?" matches any single character, i.e. every row.
        assertEquals(listOf("What?"), search("?"))
        // Unescaped, "*" matches everything.
        assertEquals(listOf("Star*"), search("*"))
    }

    @Test
    fun `search ignores case and surrounding spaces`() = runBlocking {
        dao.insertAll(listOf(entity(1, name = "Aachen"), entity(2, name = "Zagora")))
        val repository = MeteoriteLocalRepositoryImpl(dao)

        // Keyboards append a space after an accepted suggestion.
        val names = dao.meteoriteFiltered(repository.prepareFilter("AACHEN ")).names()

        assertEquals(listOf("Aachen"), names)
    }
}
