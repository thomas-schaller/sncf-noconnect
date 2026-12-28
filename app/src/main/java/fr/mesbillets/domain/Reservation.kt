package fr.mesbillets.domain

enum class Direction { OUTWARD, INWARD }

data class Reservation(
    val id: String,
    val journeys: List<Journey>,
    val importedAt: String
)

data class Journey(
    val direction: Direction,
    val origin: String,
    val destination: String,
    val departure: String,
    val arrival: String,
    val references: List<String>,
    val trains: List<String>,
    val tickets: List<Ticket>
)

data class Ticket(
    val traveler: String,
    val origin: String,
    val destination: String,
    val departure: String,
    val carrier: String,
    val seat: String?,
    val barcodePngBase64: String?,
    val pdfUrl: String?
)
