package com.ounben.amaradio.ui

import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.Normalizer
import org.json.JSONArray

private data class ColombianBroadcastStation(
    val code: String, val department: String, val municipality: String,
    val concessionaire: String, val name: String, val callsign: String,
    val frequency: String, val band: String, val programmingClass: String,
    val aliases: List<String> = emptyList()
)

@Composable
fun ColombianDirectoryScreen() {
    val context = LocalContext.current
    var source by remember { mutableStateOf("RadioTune") }
    // Alias comercial: el registro MinTIC de esta señal figura como RCN RADIO.
    val stationAliases = remember { mapOf("51584" to listOf("Alerta Manizales")) }
    fun normalizeSearch(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase()
            .replace("[^a-z0-9]+".toRegex(), " ")
            .trim()

    val stations = remember {
        runCatching {
            val json = context.assets.open("colombia_stations_2026.json").bufferedReader().use { it.readText() }
            val array = JSONArray(json)
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                ColombianBroadcastStation(
                    o.optString("code"), o.optString("department"), o.optString("municipality"),
                    o.optString("concessionaire"), o.optString("name"), o.optString("callsign"),
                    o.optString("frequency"), o.optString("band"), o.optString("programmingClass"),
                    stationAliases[o.optString("code")].orEmpty()
                )
            }
        }.getOrElse { emptyList() }
    }
    var query by remember { mutableStateOf("") }
    var band by remember { mutableStateOf("Todas") }
    var department by remember { mutableStateOf("Todos") }
    val departments = remember(stations) { listOf("Todos") + stations.map { it.department }.distinct().sorted() }
    val filtered = remember(stations, query, band, department) {
        stations.filter { s ->
            (band == "Todas" || s.band == band) &&
            (department == "Todos" || s.department == department) &&
            (query.isBlank() || (listOf(s.name, s.municipality, s.department, s.frequency, s.callsign, s.concessionaire, s.code) + s.aliases)
                .any { normalizeSearch(it).contains(normalizeSearch(query)) })
        }
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp)) {
        Text("Directorio nacional de emisoras", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("RadioTune: más de 3.000 emisoras · MinTIC: 1.802 registros oficiales", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = source == "RadioTune", onClick = { source = "RadioTune" }, label = { Text("RadioTune · Colombia") })
            FilterChip(selected = source == "MinTIC", onClick = { source = "MinTIC" }, label = { Text("MinTIC AM/FM") })
        }
        if (source == "RadioTune") {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = true
                        webChromeClient = WebChromeClient()
                        webViewClient = WebViewClient()
                        loadUrl("https://www.radiotune.fm/es-co/colombia")
                    }
                },
                update = { view ->
                    if (view.url != "https://www.radiotune.fm/es-co/colombia") {
                        view.loadUrl("https://www.radiotune.fm/es-co/colombia")
                    }
                }
            )
        } else {
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Buscar emisora, municipio o frecuencia") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Todas", "AM", "FM").forEach { option ->
                FilterChip(selected = band == option, onClick = { band = option }, label = { Text(option) })
            }
        }
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text(department) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                departments.forEach { item ->
                    DropdownMenuItem(text = { Text(item) }, onClick = { department = item; expanded = false })
                }
            }
        }
        Text("${filtered.size} resultados", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Directorio oficial MinTIC · 1.802 emisoras", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (stations.isEmpty()) {
            Text("El directorio oficial no se pudo cargar. Compruebe que la compilación haya generado el archivo de datos.")
        } else {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.code }) { station ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(station.name, fontWeight = FontWeight.SemiBold, color = Color(0xFF172B3A))
                            if (station.aliases.isNotEmpty()) {
                                Text("También conocida como: ${station.aliases.joinToString(" · ")}",
                                    style = MaterialTheme.typography.bodySmall, color = Color(0xFF526477))
                            }
                            Text("${station.frequency} · ${station.band} · ${station.municipality}, ${station.department}",
                                style = MaterialTheme.typography.bodyMedium, color = Color(0xFF087F83))
                            Text("${station.programmingClass} · ${station.callsign} · Código ${station.code}",
                                style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                            Text("Registro oficial AM/FM · streaming no vinculado",
                                style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                }
            }
        }
        }
    }
}
