package com.ounben.amaradio.ui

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
import org.json.JSONArray

private data class ColombianBroadcastStation(
    val code: String, val department: String, val municipality: String,
    val concessionaire: String, val name: String, val callsign: String,
    val frequency: String, val band: String, val programmingClass: String
)

@Composable
fun ColombianDirectoryScreen() {
    val context = LocalContext.current
    val stations = remember {
        runCatching {
            val json = context.assets.open("colombia_stations_2026.json").bufferedReader().use { it.readText() }
            val array = JSONArray(json)
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                ColombianBroadcastStation(
                    o.optString("code"), o.optString("department"), o.optString("municipality"),
                    o.optString("concessionaire"), o.optString("name"), o.optString("callsign"),
                    o.optString("frequency"), o.optString("band"), o.optString("programmingClass")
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
            (query.isBlank() || listOf(s.name, s.municipality, s.department, s.frequency, s.callsign, s.concessionaire, s.code)
                .any { it.contains(query.trim(), ignoreCase = true) })
        }
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp)) {
        Text("Directorio nacional MinTIC", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("1.802 emisoras oficiales · 285 AM · 1.517 FM", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        if (stations.isEmpty()) {
            Text("El directorio oficial no se pudo cargar. Compruebe que la compilación haya generado el archivo de datos.")
        } else {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.code }) { station ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(station.name, fontWeight = FontWeight.SemiBold, color = Color(0xFF172B3A))
                            Text("${station.frequency} · ${station.band} · ${station.municipality}, ${station.department}",
                                style = MaterialTheme.typography.bodyMedium, color = Color(0xFF087F83))
                            Text("${station.programmingClass} · ${station.callsign} · Código ${station.code}",
                                style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                            Text("Señal terrestre AM/FM · streaming no confirmado",
                                style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}
