package com.ounben.amaradio.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ounben.amaradio.AMARadioApp
import com.ounben.amaradio.database.AMARadioDatabase
import com.ounben.amaradio.database.toDataStation
import com.ounben.amaradio.station.DataRadioStation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

class SearchViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "SearchViewModel"
    }

    data class SearchUiState(
        val results: List<DataRadioStation> = emptyList(),
        val favoriteIds: Set<String> = emptySet(),
        val isSearching: Boolean = false,
        val error: String? = null
    )

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val app = application as AMARadioApp
    private var searchJob: Job? = null
    private val radioApiClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun fetchColombianStations(query: String): List<DataRadioStation> {
        val request = Request.Builder()
            .url("https://api-colombia.com/api/v1/Radio")
            .header("Accept", "application/json")
            .build()
        return try {
            radioApiClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val rows = JSONArray(body)
                val q = query.lowercase().trim()
                buildList {
                    for (i in 0 until rows.length()) {
                        val item = rows.optJSONObject(i) ?: continue
                        val name = item.optString("name").trim()
                        val city = item.optJSONObject("city")?.optString("name", "") ?: ""
                        val band = item.optString("band", "")
                        val frequency = item.optDouble("frequency", 0.0)
                        val streams = item.optJSONArray("streamers") ?: JSONArray()
                        val streamUrl = (0 until streams.length())
                            .mapNotNull { streams.optString(it).takeIf { value -> value.isNotBlank() } }
                            .firstOrNull { candidate ->
                                val u = candidate.lowercase()
                                (u.contains("/stream") || u.endsWith(".m3u8") || u.endsWith(".mp3") || u.contains("livestream-redirect")) &&
                                    !u.endsWith(".pls") && !u.contains("player.streamtheworld.com/liveplayer")
                            } ?: continue
                        val searchable = "$name $city $band $frequency".lowercase()
                        if (!q.split(Regex("\\s+")).all { searchable.contains(it) }) continue
                        val id = item.optInt("id", i)
                        add(DataRadioStation(
                            Name = name + if (city.isNotBlank()) " · $city" else "",
                            StationUuid = "api-colombia-$id",
                            ChangeUuid = "api-colombia-$id",
                            StreamUrl = streamUrl,
                            HomePageUrl = item.optString("url", ""),
                            Country = "Colombia",
                            CountryCode = "CO",
                            State = city,
                            TagsAll = band + if (frequency > 0) " · $frequency" else "",
                            Language = "Spanish"
                        ))
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Colombian radio API search failed", t)
            emptyList()
        }
    }

    init {
        viewModelScope.launch {
            try {
                app.favouriteManager.stationsFlow.collect { favorites ->
                    try {
                        val ids = favorites.map { it.StationUuid }.toSet()
                        _uiState.update { it.copy(favoriteIds = ids) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Log.w(TAG, "Failed to update favorite IDs in SearchViewModel", t)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Favorites flow collection failed", t)
            }
        }
    }

    fun search(query: String) {
        searchJob?.cancel()

        val cleanedQuery = query.trim()
        if (cleanedQuery.length < 2) {
            _uiState.update { it.copy(results = emptyList(), isSearching = false, error = null) }
            return
        }

        searchJob = viewModelScope.launch {
            try {
                delay(300)
                _uiState.update { it.copy(isSearching = true, error = null) }

                val queryWords = cleanedQuery.split(Regex("\\s+")).filter { it.isNotBlank() }

                // STRICT OFFLINE SEARCH: Only use local SQL database
                val localResults = withContext(Dispatchers.IO) {
                    val dao = AMARadioDatabase.getDatabase(app).stationDao()
                    if (queryWords.size > 1) {
                        dao.searchStationsMulti(
                            queryWords.getOrNull(0),
                            queryWords.getOrNull(1),
                            queryWords.getOrNull(2)
                        )
                    } else {
                        dao.searchStations(cleanedQuery)
                    }
                }

                val remoteResults = withContext(Dispatchers.IO) {
                    fetchColombianStations(cleanedQuery)
                }
                val prioritized = withContext(Dispatchers.Default) {
                    val decoded = localResults.map { it.toDataStation() }
                    (decoded + remoteResults)
                        .distinctBy { it.StreamUrl.lowercase().trim() }
                        .sortedWith(compareByDescending<DataRadioStation> { station ->
                            SearchUtils.calculateMultiWordScore(station.Name, queryWords)
                        }.thenByDescending { it.ClickCount })
                }

                _uiState.update { it.copy(results = prioritized, isSearching = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Offline search failed for query='$cleanedQuery'", t)
                _uiState.update {
                    it.copy(
                        results = emptyList(),
                        isSearching = false,
                        error = t.localizedMessage ?: "Search failed"
                    )
                }
            }
        }
    }

    fun clearResults() {
        searchJob?.cancel()
        _uiState.update { it.copy(results = emptyList(), isSearching = false, error = null) }
    }
}
