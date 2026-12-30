package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TELEGHOR_API = "https://apifootball.teleghor.online"

private data class SportsStream(val label: String, val url: String)

private data class SportsMatchCard(
    val id: String,
    val slug: String,
    val league: String,
    val leagueLogo: String,
    val home: String,
    val away: String,
    val homeLogo: String,
    val awayLogo: String,
    val status: String,
    val score: String,
    val clock: String,
    val matchTime: String,
    val streams: List<SportsStream>,
)

private val sportsHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()
}

private suspend fun fetchTeleghorMatches(): List<SportsMatchCard> = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url("$TELEGHOR_API/api/events")
        .header("Accept", "application/json")
        .build()
    sportsHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) error("Live events API error: HTTP ${response.code}")
        val raw = response.body?.string().orEmpty()
        val root = JSONObject(raw)
        val array = root.optJSONArray("matches") ?: JSONArray()
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val home = item.optJSONObject("home") ?: JSONObject()
                val away = item.optJSONObject("away") ?: JSONObject()
                val streamsJson = item.optJSONArray("streams") ?: JSONArray()
                val streams = buildList {
                    for (s in 0 until streamsJson.length()) {
                        val stream = streamsJson.optJSONObject(s) ?: continue
                        val url = stream.optString("url").trim()
                        if (url.startsWith("https://") || url.startsWith("http://")) {
                            add(SportsStream(
                                label = stream.optString("label").ifBlank { "Server ${s + 1}" },
                                url = url,
                            ))
                        }
                    }
                }
                val homeName = home.optString("name").ifBlank { "Home" }
                val awayName = away.optString("name").ifBlank { "Away" }
                val homeScore = item.opt("homeScore")?.toString()?.takeUnless { it == "null" }.orEmpty()
                val awayScore = item.opt("awayScore")?.toString()?.takeUnless { it == "null" }.orEmpty()
                val status = item.optString("status").ifBlank { "UPCOMING" }
                add(
                    SportsMatchCard(
                        id = item.optString("id").ifBlank { item.optString("slug").ifBlank { i.toString() } },
                        slug = item.optString("slug"),
                        league = item.optString("competitionName").ifBlank { "Football" },
                        leagueLogo = item.optString("competitionLogo"),
                        home = homeName,
                        away = awayName,
                        homeLogo = home.optString("logo"),
                        awayLogo = away.optString("logo"),
                        status = status,
                        score = if (homeScore.isNotBlank() || awayScore.isNotBlank()) "${homeScore.ifBlank { "0" }} - ${awayScore.ifBlank { "0" }}" else "VS",
                        clock = item.optString("clock"),
                        matchTime = item.optString("matchTime"),
                        streams = streams,
                    ),
                )
            }
        }
    }
}

@Composable
fun SportsScreen() {
    var matches by remember { mutableStateOf<List<SportsMatchCard>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<SportsMatchCard?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            try {
                matches = fetchTeleghorMatches()
                error = if (matches.isEmpty()) "No matches are available right now." else null
            } catch (e: Exception) {
                if (matches.isEmpty()) error = e.message ?: "Unable to load live matches."
            } finally {
                loading = false
            }
            delay(30_000L)
        }
    }

    selected?.let { match ->
        VideoPlayerScreen(
            title = "${match.home} vs ${match.away}",
            initialStreamUrl = match.streams.firstOrNull()?.url.orEmpty(),
            streamOptions = match.streams.mapIndexed { index, stream ->
                (stream.label.ifBlank { "Server ${index + 1}" }) to stream.url
            },
            onClose = { selected = null },
            startInLandscape = true,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF09090D))) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("LIVE SPORTS", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Live matches, scores & fixtures", color = Color(0xFFAAAAB5), style = MaterialTheme.typography.bodySmall)
            }
            Text("AUTO REFRESH 30s", color = Color(0xFF9A9AA5), style = MaterialTheme.typography.labelSmall)
        }

        when {
            loading && matches.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFFE50936))
            }
            matches.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(error ?: "No matches found.", color = Color(0xFFB9B9C3), textAlign = TextAlign.Center)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(matches, key = { it.id }) { match ->
                    SportsMatchCardView(match) { if (match.streams.isNotEmpty()) selected = match }
                }
            }
        }
    }
}

@Composable
private fun SportsMatchCardView(match: SportsMatchCard, onClick: () -> Unit) {
    val live = match.status.equals("LIVE", true)
    val playable = match.streams.isNotEmpty()
    Card(
        onClick = onClick,
        enabled = playable,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF191922)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (match.leagueLogo.isNotBlank()) {
                    AsyncImage(match.leagueLogo, contentDescription = match.league, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(7.dp))
                }
                Text(match.league, color = Color(0xFFAAAAB5), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (live) "● LIVE" else match.status.uppercase(),
                    color = if (live) Color(0xFFFF354F) else Color(0xFFB7B7C2),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TeamCell(match.home, match.homeLogo, Modifier.weight(1f))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(match.score, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        match.clock.ifBlank { match.matchTime.ifBlank { if (live) "LIVE NOW" else " " } },
                        color = if (live) Color(0xFFFF5268) else Color(0xFFB8B8C2),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
                TeamCell(match.away, match.awayLogo, Modifier.weight(1f), end = true)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (playable) "▶  WATCH LIVE  •  ${match.streams.size} SERVER${if (match.streams.size == 1) "" else "S"}"
                else if (live) "Stream currently unavailable" else "No live stream",
                color = if (playable) Color(0xFFFF5268) else Color(0xFF777783),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun TeamCell(name: String, logo: String, modifier: Modifier, end: Boolean = false) {
    Column(modifier, horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
        if (logo.isNotBlank()) {
            AsyncImage(model = logo, contentDescription = name, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)))
        } else {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF292934)), contentAlignment = Alignment.Center) {
                Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(name, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (end) TextAlign.End else TextAlign.Start)
    }
}
