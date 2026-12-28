package fr.mesbillets.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import fr.mesbillets.adapter.LocalReservationRepository
import fr.mesbillets.adapter.SncfJsonImporter
import fr.mesbillets.application.ImportReservations
import fr.mesbillets.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64

class MainActivity : ComponentActivity() {
    private val repository by lazy {
        LocalReservationRepository(File(filesDir, "reservations.json"))
    }
    private val importer by lazy { ImportReservations(SncfJsonImporter(), repository) }
    private var reservations by mutableStateOf<List<Reservation>>(emptyList())
    private var busy by mutableStateOf(true)
    private var status by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            try {
                reservations = withContext(Dispatchers.IO) { repository.all() }
            } catch (_: Exception) {
                status = "Impossible de lire les réservations enregistrées."
            } finally { busy = false }
        }
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Color(0xFF176B63), surface = Color(0xFFF9FAF8),
                background = Color(0xFFF9FAF8)
            )) {
                val picker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri -> uri?.let { importFrom(it) } }
                var selected by remember { mutableStateOf<Ticket?>(null) }
                var confirmDelete by remember { mutableStateOf(false) }
                Scaffold { padding ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Text("Mes billets", style = MaterialTheme.typography.headlineLarge)
                            Text("Vos voyages, même sans connexion.", style = MaterialTheme.typography.bodyMedium)
                        }
                        item {
                            Button(
                                onClick = { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                                enabled = !busy, modifier = Modifier.fillMaxWidth()
                            ) { Text("Importer une réservation JSON") }
                            OutlinedButton(onClick = { importFrom(null) }, enabled = !busy,
                                modifier = Modifier.fillMaxWidth()) { Text("Charger un exemple fictif") }
                            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (status.isNotBlank()) Text(status)
                        }
                        if (reservations.isEmpty() && !busy) item {
                            Card(Modifier.fillMaxWidth()) {
                                Text("Aucune réservation enregistrée.", Modifier.padding(20.dp))
                            }
                        }
                        items(reservations, key = { it.id }) { reservation ->
                            ReservationCard(reservation, onTicket = { selected = it })
                        }
                        if (reservations.isNotEmpty()) item {
                            TextButton(onClick = { confirmDelete = true }, enabled = !busy) {
                                Text("Effacer les réservations locales")
                            }
                        }
                    }
                }
                selected?.let { ticket ->
                    AlertDialog(
                        onDismissRequest = { selected = null },
                        title = { Text("Billet • " + ticket.carrier) },
                        text = { TicketDetails(ticket) },
                        confirmButton = { TextButton(onClick = { selected = null }) { Text("Fermer") } }
                    )
                }
                if (confirmDelete) AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Effacer les réservations ?") },
                    text = { Text("Les données locales seront supprimées de cette application.") },
                    confirmButton = {
                        TextButton(onClick = { confirmDelete = false; clearReservations() }) {
                            Text("Effacer")
                        }
                    },
                    dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } }
                )
            }
        }
    }

    private fun importFrom(uri: Uri?) {
        if (busy) return
        busy = true
        status = ""
        lifecycleScope.launch {
            try {
                reservations = withContext(Dispatchers.IO) {
                    val stream = if (uri == null) assets.open("demo.json")
                        else contentResolver.openInputStream(uri) ?: error("Fichier inaccessible")
                    stream.use { importer.execute(readLimited(it)) }
                }
                status = "Import terminé. Les billets sont conservés sur cet appareil."
            } catch (_: Exception) {
                status = "Import impossible : fichier non reconnu, inaccessible ou trop volumineux."
            } finally { busy = false }
        }
    }

    private fun clearReservations() {
        busy = true
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { repository.save(emptyList()) }
                reservations = emptyList()
                status = "Réservations effacées."
            } catch (_: Exception) {
                status = "Impossible d'effacer les réservations."
            } finally { busy = false }
        }
    }

    private fun readLimited(stream: InputStream): String {
        val limit = 10 * 1024 * 1024
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            require(out.size() + count <= limit)
            out.write(buffer, 0, count)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

private fun dateLabel(value: String): String =
    runCatching { LocalDateTime.parse(value).format(DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm")) }
        .getOrDefault(value)

@Composable
private fun ReservationCard(reservation: Reservation, onTicket: (Ticket) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (reservation.id.startsWith("demo-"))
                Text("DÉMONSTRATION — titre non valable", color = MaterialTheme.colorScheme.error)
            Text("Import : " + reservation.importedAt.take(10), style = MaterialTheme.typography.labelMedium)
            reservation.journeys.forEach { journey ->
                HorizontalDivider()
                Text(if (journey.direction == Direction.OUTWARD) "Aller" else "Retour",
                    style = MaterialTheme.typography.labelLarge)
                Text(journey.origin + " → " + journey.destination,
                    style = MaterialTheme.typography.titleLarge)
                Text("Départ : " + dateLabel(journey.departure))
                Text("Arrivée : " + dateLabel(journey.arrival))
                Text(journey.trains.joinToString(" • "))
                if (journey.references.isNotEmpty())
                    Text("Réf. : " + journey.references.joinToString(", "))
                if (journey.tickets.isEmpty()) Text("Aucun billet dans les données importées.")
                journey.tickets.forEach { ticket ->
                    OutlinedButton(onClick = { onTicket(ticket) }, modifier = Modifier.fillMaxWidth()) {
                        Text(listOf(ticket.carrier, ticket.traveler).filter { it.isNotBlank() }.joinToString(" • "))
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketDetails(ticket: Ticket) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(ticket.traveler)
        Text(ticket.origin + " → " + ticket.destination)
        Text(dateLabel(ticket.departure))
        ticket.seat?.let { Text(it) }
        val bitmap = remember(ticket.barcodePngBase64) {
            runCatching {
                val bytes = Base64.getDecoder().decode(ticket.barcodePngBase64 ?: error("Absent"))
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                require(options.outWidth in 1..2048 && options.outHeight in 1..2048)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        if (bitmap == null) Text("Code-barres indisponible.")
        else Box(Modifier.fillMaxWidth().background(Color.White).padding(14.dp),
            contentAlignment = Alignment.Center) {
            Image(bitmap, contentDescription = "Image originale du billet",
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
        }
        if (ticket.pdfUrl != null) Text("Lien PDF enregistré, document non téléchargé.")
        Text("Informations à la date de l'import.", style = MaterialTheme.typography.labelSmall)
    }
}
