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
    // Keep the user's main station as the first native catalogue row.
    // No oversized promotional hero: the station uses the same list item and actions
    // as every other station, matching the compact RadioTune-style browsing layout.
    val visibleStations = allStations.sortedBy { station ->
        if (station.StreamUrl.contains("sonic.paulatina.co/8168/stream", ignoreCase = true) ||
            station.Name.contains("Sembrando", ignoreCase = true)) 0 else 1
    }

    var showOfficialDirectory by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showOfficialDirectory, onClick = { showOfficialDirectory = false }, label = { Text("Radio en línea") })
            FilterChip(selected = showOfficialDirectory, onClick = { showOfficialDirectory = true }, label = { Text("Todas las AM/FM") })
        }
        if (showOfficialDirectory) {
            ColombianDirectoryScreen()
        } else {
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
}
