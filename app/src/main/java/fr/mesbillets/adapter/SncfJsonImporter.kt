package fr.mesbillets.adapter

import fr.mesbillets.application.ReservationImporter
import fr.mesbillets.domain.*
import org.json.JSONObject
import java.util.Base64

internal fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

internal fun JSONObject.objects(key: String): List<JSONObject> =
    optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()

internal fun JSONObject.strings(key: String): List<String> =
    optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()

class SncfJsonImporter : ReservationImporter {
    override fun parse(json: String, importedAt: String): List<Reservation> {
        val root = JSONObject(json)
        require(root.optJSONArray("trips") != null || root.optJSONArray("passedTrips") != null) {
            "Format de réservation inconnu"
        }
        return (root.objects("trips") + root.objects("passedTrips"))
            .mapNotNull { item ->
                val trip = item.optJSONObject("trip") ?: return@mapNotNull null
                val content = trip.getJSONObject("tripContent")
                val id = trip.stringOrNull("id") ?: item.getString("id")
                require(id.isNotBlank()) { "Identifiant de réservation absent" }
                val journeys = content.objects("outwardJourneys").map { journey(it, Direction.OUTWARD) } +
                    content.objects("inwardJourneys").map { journey(it, Direction.INWARD) }
                require(journeys.isNotEmpty()) { "Aucun trajet dans la réservation" }
                Reservation(id, journeys, importedAt)
            }
    }

    private fun journey(value: JSONObject, direction: Direction): Journey {
        val detail = value.getJSONObject("detail")
        val summary = detail.getJSONObject("journeySummary")
        return Journey(
            direction,
            summary.getJSONObject("originLabel").getString("label"),
            summary.getJSONObject("destinationLabel").getString("label"),
            summary.getString("departureDate"),
            summary.getString("arrivalDate"),
            detail.strings("references"),
            summary.objects("transportersList").map {
                listOfNotNull(it.stringOrNull("description"), it.stringOrNull("number")).joinToString(" ")
            },
            detail.objects("ticketing").map(::ticket)
        )
    }

    private fun ticket(value: JSONObject): Ticket {
        val raw = value.stringOrNull("barcode")
        val png = raw?.let { encoded ->
            val bytes = runCatching { Base64.getDecoder().decode(encoded) }.getOrNull()
            val signature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
            bytes?.takeIf { it.size <= 2_000_000 && it.size >= 8 &&
                it.copyOfRange(0, 8).contentEquals(signature) }?.let { encoded }
        }
        return Ticket(
            value.optJSONObject("travelerIdentity")?.stringOrNull("fullName").orEmpty(),
            value.getString("origin"),
            value.getString("destination"),
            value.getString("departureDate"),
            value.optJSONObject("ticketTransporterInformation")?.stringOrNull("description")
                ?: value.optJSONObject("transporter")?.stringOrNull("description").orEmpty(),
            value.stringOrNull("placementLabel"),
            png,
            value.stringOrNull("pdf")?.takeIf { it.startsWith("https://") }
        )
    }
}
