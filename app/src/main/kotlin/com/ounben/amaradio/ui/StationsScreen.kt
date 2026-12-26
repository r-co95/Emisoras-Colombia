package com.ounben.amaradio.ui

import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ounben.amaradio.R
import com.ounben.amaradio.station.DataRadioStation

@Composable
fun StationsScreen(
    viewModel: StationsViewModel,
    url: String?,
    onStationClick: (DataRadioStation) -> Unit,
    onFavoriteClick: (DataRadioStation) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    LaunchedEffect(url) {
        url?.let { viewModel.loadStations(it) }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0D2A3D))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Text("RADIO COLOMBIA", color = Color(0xFF19D3D0), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Spacer(modifier = Modifier.height(5.dp))
            Text("Tu país suena aquí", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Explora emisoras de Colombia y del mundo", color = Color(0xFFD3E6EF), style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(10.dp))
            Text("🇨🇴  EMISORAS DESTACADAS", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
    StationListTemplate(
        stations = uiState.filteredStations,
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
