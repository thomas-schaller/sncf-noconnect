package fr.mesbillets

import fr.mesbillets.adapter.SncfJsonImporter
import fr.mesbillets.application.ImportReservations
import fr.mesbillets.application.ReservationRepository
import fr.mesbillets.domain.Direction
import fr.mesbillets.domain.Reservation
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ImportReservationsTest {
    private val fixture = File("src/main/assets/demo.json").readText()
    private val importer = SncfJsonImporter()

    @Test fun importsOutwardAndReturnAndTicketImage() {
        val reservation = importer.parse(fixture, "2027-01-01T10:00:00Z").single()
        assertEquals(2, reservation.journeys.size)
        val outward = reservation.journeys.first()
        assertEquals(Direction.OUTWARD, outward.direction)
        assertEquals("Gare A", outward.origin)
        assertNotNull(outward.tickets.single().barcodePngBase64)
        assertEquals(Direction.INWARD, reservation.journeys.last().direction)
        assertTrue(reservation.journeys.last().tickets.isEmpty())
    }

    @Test fun repeatedImportDoesNotDuplicateReservation() {
        val storage = MemoryRepository()
        val useCase = ImportReservations(importer, storage) { "2027-01-01T10:00:00Z" }
        useCase.execute(fixture)
        assertEquals(1, useCase.execute(fixture).size)
    }

    @Test fun invalidInputDoesNotReplaceExistingReservations() {
        val storage = MemoryRepository()
        val useCase = ImportReservations(importer, storage)
        useCase.execute(fixture)
        assertThrows(IllegalArgumentException::class.java) { useCase.execute("{}") }
        assertEquals(1, storage.all().size)
    }

    @Test fun malformedBarcodeIsNotStoredAsImage() {
        val root = JSONObject(fixture)
        root.getJSONArray("trips").getJSONObject(0).getJSONObject("trip")
            .getJSONObject("tripContent").getJSONArray("outwardJourneys")
            .getJSONObject(0).getJSONObject("detail").getJSONArray("ticketing")
            .getJSONObject(0).put("barcode", "not-base64")
        assertNull(importer.parse(root.toString(), "now").single().journeys.first()
            .tickets.single().barcodePngBase64)
    }

    private class MemoryRepository : ReservationRepository {
        private var values = emptyList<Reservation>()
        override fun all() = values
        override fun save(reservations: List<Reservation>) { values = reservations }
    }
}
