package com.ounben.amaradio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.res.stringResource
import com.ounben.amaradio.R
import com.ounben.amaradio.station.DataRadioStation

private val RadioNavy = Color(0xFF071B35)
private val RadioBlue = Color(0xFF103D68)
private val RadioCyan = Color(0xFF16D5D2)

@Composable
fun StationsScreen(
    viewModel: StationsViewModel,
    url: String?,
    onStationClick: (DataRadioStation) -> Unit,
    onFavoriteClick: (DataRadioStation) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val customViewModel: CustomStationsViewModel = viewModel()
    val customState by customViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(url) {
        url?.let { viewModel.loadStations(it) }
    }

    val allStations = remember(uiState.filteredStations, customState.stations) {
        val catalog = uiState.filteredStations
        val custom = customState.stations.filterNot { local ->
            catalog.any { it.StreamUrl.equals(local.StreamUrl, ignoreCase = true) }
        }
        custom + catalog
    }
    // Resolve the featured station from the same combined list shown to the user.
    val sembrando = remember(allStations) {
        allStations.firstOrNull {
            it.StreamUrl.contains("sonic.paulatina.co/8168/stream", ignoreCase = true) ||
                it.Name.contains("Sembrando", ignoreCase = true)
        }
    }
    // The featured station is shown in its own hero card, not repeated in the list.
    val visibleStations = remember(allStations, sembrando) {
        allStations.filterNot { station ->
            sembrando != null && station.StreamUrl.equals(sembrando.StreamUrl, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(RadioNavy, RadioBlue)))
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = RadioCyan.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
                    Text("🇨🇴  RADIO COLOMBIA", Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        color = RadioCyan, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = RadioCyan, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("La radio que nos une", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text("Emisoras de Colombia, en un solo lugar.", color = Color(0xFFD1E3F1), style = MaterialTheme.typography.bodyMedium)
            if (sembrando != null) {
                Spacer(Modifier.height(15.dp))
                Surface(onClick = { onStationClick(sembrando) }, shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF123B59), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(RadioCyan, Color(0xFF087D9B)))),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = RadioNavy, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("EMISORA DESTACADA", color = RadioCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text("Sembrando Estéreo 90.1 FM", color = Color.White, fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Escuchar en vivo", color = Color(0xFFB9D3E5), style = MaterialTheme.typography.bodySmall)
                        }
                        FilledIconButton(onClick = { onStationClick(sembrando) },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = RadioCyan, contentColor = RadioNavy)) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir Sembrando Estéreo")
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Explorar emisoras", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${visibleStations.size} emisoras", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }

        StationListTemplate(
            stations = visibleStations,
            isGrid = uiState.isGrid,
            isLoading = uiState.isLoading,
            error = uiState.error,
            emptyMessage = stringResource(R.string.searchpreference_no_results),
            onRetry = { url?.let { viewModel.loadStations(it, forceUpdate = true) } },
            onRefresh = { url?.let { viewModel.loadStations(it, forceUpdate = true) } },
            onStationClick = onStationClick,
            onFavoriteClick = onFavoriteClick,
            isFavorite = { uuid -> uiState.favoriteIds.contains(uuid) }
        )
    }
}
