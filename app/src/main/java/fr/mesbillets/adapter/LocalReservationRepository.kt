package fr.mesbillets.adapter

import android.util.AtomicFile
import fr.mesbillets.application.ReservationRepository
import fr.mesbillets.domain.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LocalReservationRepository(file: File) : ReservationRepository {
    private val storage = AtomicFile(file)

    override fun all(): List<Reservation> {
        val bytes = try { storage.readFully() }
        catch (_: java.io.FileNotFoundException) {
            if (!storage.baseFile.exists()) return emptyList()
            throw java.io.IOException("Stockage inaccessible")
        }
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        return root.objects("reservations").map { r ->
            Reservation(r.getString("id"), r.objects("journeys").map { j ->
                Journey(Direction.valueOf(j.getString("direction")), j.getString("origin"),
                    j.getString("destination"), j.getString("departure"), j.getString("arrival"),
                    j.strings("references"), j.strings("trains"), j.objects("tickets").map { t ->
                        Ticket(t.getString("traveler"), t.getString("origin"), t.getString("destination"),
                            t.getString("departure"), t.getString("carrier"), t.stringOrNull("seat"),
                            t.stringOrNull("barcode"), t.stringOrNull("pdf"))
                    })
            }, r.getString("importedAt"))
        }
    }

    override fun save(reservations: List<Reservation>) {
        val root = JSONObject().put("reservations", JSONArray(reservations.map { r ->
            JSONObject().put("id", r.id).put("importedAt", r.importedAt)
                .put("journeys", JSONArray(r.journeys.map { j ->
                    JSONObject().put("direction", j.direction.name).put("origin", j.origin)
                        .put("destination", j.destination).put("departure", j.departure)
                        .put("arrival", j.arrival).put("references", JSONArray(j.references))
                        .put("trains", JSONArray(j.trains)).put("tickets", JSONArray(j.tickets.map { t ->
                            JSONObject().put("traveler", t.traveler).put("origin", t.origin)
                                .put("destination", t.destination).put("departure", t.departure)
                                .put("carrier", t.carrier).put("seat", t.seat)
                                .put("barcode", t.barcodePngBase64).put("pdf", t.pdfUrl)
                        }))
                }))
        }))
        val stream = storage.startWrite()
        try {
            stream.write(root.toString().toByteArray(Charsets.UTF_8))
            storage.finishWrite(stream)
        } catch (error: Exception) {
            storage.failWrite(stream)
            throw error
        }
    }
}
