package fr.mesbillets.application

import fr.mesbillets.domain.Reservation
import java.time.Instant

fun interface ReservationImporter {
    fun parse(json: String, importedAt: String): List<Reservation>
}

interface ReservationRepository {
    fun all(): List<Reservation>
    fun save(reservations: List<Reservation>)
}

class ImportReservations(
    private val importer: ReservationImporter,
    private val repository: ReservationRepository,
    private val now: () -> String = { Instant.now().toString() }
) {
    fun execute(json: String): List<Reservation> {
        val imported = importer.parse(json, now())
        require(imported.isNotEmpty()) { "Aucune réservation trouvée" }
        val merged = (repository.all() + imported).associateBy { it.id }.values.toList()
        repository.save(merged)
        return merged
    }
}
