package com.ounben.amaradio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.ounben.amaradio.database.AMARadioDatabase
import com.ounben.amaradio.database.toEntity
import com.ounben.amaradio.database.user.AMARadioUserDatabase
import com.ounben.amaradio.ui.AMARadioTheme
import com.ounben.amaradio.ui.AmaradioAmber
import com.ounben.amaradio.utils.LocaleUtils
import com.ounben.amaradio.utils.UiScaler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SplashActivity : ComponentActivity() {
    companion object {
        private const val TAG = "SplashActivity"
    }

    override fun attachBaseContext(newBase: Context) {
        val wrapped = try {
            val sharedPref = PreferenceManager.getDefaultSharedPreferences(newBase)
            val lang = sharedPref.getString("settings_language", "system") ?: "system"
            val localeContext = LocaleUtils.wrapContext(newBase, lang)
            UiScaler.wrapContext(localeContext)
        } catch (t: Throwable) {
            Log.w(TAG, "attachBaseContext wrapping failed, using base context", t)
            newBase
        }
        super.attachBaseContext(wrapped)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            enableEdgeToEdge()
        } catch (t: Throwable) {
            Log.w(TAG, "enableEdgeToEdge failed", t)
        }

        // Asynchronous DB Unpacking & Initialization on Dispatchers.IO
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    // Pre-warm and unpack Asset SQLite databases off the Main Thread
                    try {
                        val catalogDb = AMARadioDatabase.getDatabase(applicationContext)
                        catalogDb.stationDao().getStationCount()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Log.e(TAG, "Catalog database pre-warm on Dispatchers.IO failed", t)
                    }

                    try {
                        val userDb = AMARadioUserDatabase.getDatabase(applicationContext)
                        userDb.favoriteDao().getAllFavorites()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Log.e(TAG, "User database pre-warm on Dispatchers.IO failed", t)
                    }

                    // Seed verified Colombian online stations into the shared catalogue.
                    // Keep each station idempotent so startup never creates duplicates.
                    try {
                        val stationDao = AMARadioDatabase.getDatabase(applicationContext).stationDao()

                        // Import every healthy online station currently listed for Colombia.
                        // Paging continues until the API returns an empty page.
                        try {
                            val colombiaLoader = com.ounben.amaradio.sync.DatabaseLoader(applicationContext)
                            var offset = 0
                            var imported = 0
                            val pageSize = 500
                            while (true) {
                                val page = colombiaLoader.getColombianStationsChunk(offset, pageSize)
                                if (page == null || page.isEmpty()) break
                                stationDao.syncBatch(page.map { it.toEntity() })
                                imported += page.size
                                offset += page.size
                                if (page.size < pageSize) break
                            }
                            Log.i(TAG, "Imported $imported Colombian online radio stations from Radio Browser")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            Log.e(TAG, "Colombian online radio directory import failed", t)
                        }
                        stationDao.deleteStationByUuid("radio-colombia-recuerdo-gospel-florencia")
                        val seededStations = listOf(
                            com.ounben.amaradio.database.StationEntity(
                                stationId = null,
                                name = "Sembrando Estéreo 90.1 FM",
                                url = "https://sonic.paulatina.co/8168/stream",
                                homepage = "https://sembrandoestereo.com/",
                                favicon = "",
                                creation = "2026-12-26 00:00:00",
                                country = "Colombia",
                                language = "Spanish",
                                tags = "regional,musica,colombia",
                                votes = 0,
                                subcountry = "Nariño",
                                clickCount = 0,
                                clickTrend = 0,
                                clickTimestamp = null,
                                codec = "MP3",
                                lastCheckOk = 1,
                                lastCheckTime = null,
                                bitrate = 128,
                                urlCache = "https://sonic.paulatina.co/8168/stream",
                                lastCheckOkTime = "2026-12-26 00:00:00",
                                hls = 0,
                                changeUuid = null,
                                stationUuid = "radio-colombia-sembrando-estereo-901",
                                countryCode = "CO",
                                lastLocalCheckTime = null,
                                countrySubdivisionCode = null,
                                geoLat = null,
                                geoLong = null,
                                sslError = 0,
                                languageCodes = "spa",
                                extendedInfo = 0,
                                serverUuid = null,
                                lastChangeTime = "2026-12-26 00:00:00"
                            )
                        )
                        seededStations.forEach { station ->
                            if (stationDao.getStationByUrl(station.url ?: "") == null) {
                                stationDao.syncBatch(listOf(station))
                                Log.i(TAG, "Seeded Colombian station: ${station.name}")
                            }
                        }
                        val laRecuerdo = com.ounben.amaradio.database.StationEntity(
                            stationId = null,
                            name = "La Recuerdo Radio - Manizales",
                            url = "https://play10.tikast.com/proxy/larecuerdoradio?mp=/stream",
                            homepage = "https://www.larecuerdoradio.com/",
                            favicon = "",
                            creation = "2026-12-25 00:00:00",
                            country = "Colombia",
                            language = "Spanish",
                            tags = "la recuerdo,recuerdo radio,manizales,caldas,romantica,tropical,salsa,boleros",
                            votes = 0,
                            subcountry = "Caldas",
                            clickCount = 0,
                            clickTrend = 0,
                            clickTimestamp = null,
                            codec = "MP3",
                            lastCheckOk = 1,
                            lastCheckTime = null,
                            bitrate = 128,
                            urlCache = "https://play10.tikast.com/proxy/larecuerdoradio?mp=/stream",
                            lastCheckOkTime = "2026-12-25 00:00:00",
                            hls = 0,
                            changeUuid = null,
                            stationUuid = "radio-colombia-la-recuerdo-manizales",
                            countryCode = "CO",
                            lastLocalCheckTime = null,
                            countrySubdivisionCode = null,
                            geoLat = null,
                            geoLong = null,
                            sslError = 0,
                            languageCodes = "spa",
                            extendedInfo = 0,
                            serverUuid = null,
                            lastChangeTime = "2026-12-25 00:00:00"
                        )
                        if (stationDao.getStationByUrl(laRecuerdo.url ?: "") == null) {
                            stationDao.syncBatch(listOf(laRecuerdo))
                            Log.i(TAG, "Seeded Colombian station: ${laRecuerdo.name}")
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Log.e(TAG, "Colombian station catalogue seeding failed", t)
                    }
                }

                // Navigate to ActivityMain once I/O is finished
                val intent = Intent(this@SplashActivity, ActivityMain::class.java)
                try {
                    getIntent()?.extras?.let { intent.putExtras(it) }
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to copy launch intent extras", t)
                }
                try {
                    startActivity(intent)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to start ActivityMain from SplashActivity", t)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "SplashActivity launch coroutine failed", t)
            } finally {
                if (!isFinishing) {
                    finish()
                }
            }
        }

        setContent {
            AMARadioTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(R.drawable.radio_colombia_logo),
                            contentDescription = null,
                            modifier = Modifier
                                .size(120.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Radio Colombia",
                            color = Color(0xFF19D3D0),
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "v${stringResource(R.string.version_name)}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
