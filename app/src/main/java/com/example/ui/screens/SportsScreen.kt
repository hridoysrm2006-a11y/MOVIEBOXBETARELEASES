package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.api.ApiResult
import com.example.data.api.StreamApiRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class SportsMatchCard(
    val id: String,
    val league: String,
    val home: String,
    val away: String,
    val homeLogo: String,
    val awayLogo: String,
    val status: String,
    val score: String,
    val time: String,
    val streamUrl: String,
)

@Composable
fun SportsScreen() {
    val context = LocalContext.current
    val repository = remember(context) { StreamApiRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var matches by remember { mutableStateOf<List<SportsMatchCard>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<SportsMatchCard?>(null) }

    suspend fun refresh() {
        when (val result = repository.fetchSportsMatches()) {
            is ApiResult.Success -> {
                val parsed = parseSportsMatches(result.data)
                matches = parsed
                error = if (parsed.isEmpty()) "No matches are available right now." else null
            }
            is ApiResult.Error -> error = result.message
        }
        loading = false
    }

    LaunchedEffect(repository) {
        refresh()
        while (true) {
            delay(30_000L)
            refresh()
        }
    }

    if (selected != null) {
        val match = selected!!
        VideoPlayerScreen(
            title = "${match.home} vs ${match.away}",
            initialStreamUrl = match.streamUrl,
            onClose = { selected = null },
            startInLandscape = true,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF09090D)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("LIVE SPORTS", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Live matches & upcoming fixtures", color = Color(0xFFAAAAB5), style = MaterialTheme.typography.bodySmall)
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
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(matches, key = { it.id }) { match ->
                    SportsMatchCardView(match = match, onClick = {
                        if (match.streamUrl.isNotBlank()) selected = match
                    })
                }
            }
        }
    }
}

@Composable
private fun SportsMatchCardView(match: SportsMatchCard, onClick: () -> Unit) {
    val live = match.status.contains("live", true) || match.status.contains("in play", true) ||
        match.status.contains("ongoing", true)
    Card(
        onClick = onClick,
        enabled = match.streamUrl.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF191922)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(match.league.ifBlank { "SPORTS" }, color = Color(0xFFAAAAB5), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (live) {
                    Text("● LIVE", color = Color(0xFFFF354F), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                } else {
                    Text(match.status.ifBlank { "UPCOMING" }.uppercase(), color = Color(0xFFB7B7C2), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TeamCell(match.home, match.homeLogo, Modifier.weight(1f))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(match.score.ifBlank { "VS" }, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, maxLines = 1)
                    Spacer(Modifier.height(3.dp))
                    Text(match.time.ifBlank { if (live) "LIVE NOW" else "TIME TBA" }, color = if (live) Color(0xFFFF5268) else Color(0xFFB8B8C2), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
                TeamCell(match.away, match.awayLogo, Modifier.weight(1f), end = true)
            }
            if (match.streamUrl.isBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("Stream not provided by API", color = Color(0xFF777783), style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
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

private fun parseSportsMatches(raw: String): List<SportsMatchCard> {
    val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
    fun findArray(obj: JSONObject, depth: Int = 0): JSONArray? {
        if (depth > 4) return null
        listOf("matches", "events", "fixtures", "results", "items", "data").forEach { key ->
            val value = obj.opt(key)
            if (value is JSONArray) return value
            if (value is JSONObject) findArray(value, depth + 1)?.let { return it }
        }
        return null
    }
    val array = findArray(root) ?: return emptyList()
    fun value(obj: JSONObject, vararg keys: String): String {
        keys.forEach { key ->
            val v = obj.opt(key)
            if (v is String && v.isNotBlank()) return v
            if (v is Number) return v.toString()
            if (v is JSONObject) {
                val nested = v.optString("name").ifBlank { v.optString("title") }
                if (nested.isNotBlank()) return nested
            }
        }
        return ""
    }
    fun stream(obj: JSONObject): String {
        val direct = value(obj, "streamUrl", "stream_url", "playbackUrl", "playback_url", "videoUrl", "video_url", "hls", "m3u8", "stream")
        if (direct.startsWith("http", true)) return direct
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val v = obj.opt(key)
            if (v is JSONObject) {
                val nested = stream(v)
                if (nested.isNotBlank()) return nested
            }
            if (v is JSONArray) for (i in 0 until v.length()) {
                val item = v.optJSONObject(i) ?: continue
                val nested = stream(item)
                if (nested.isNotBlank()) return nested
            }
        }
        return ""
    }
    return (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        val homeObj = item.optJSONObject("homeTeam") ?: item.optJSONObject("home_team") ?: item.optJSONObject("home")
        val awayObj = item.optJSONObject("awayTeam") ?: item.optJSONObject("away_team") ?: item.optJSONObject("away")
        val home = value(item, "homeTeamName", "home_team_name", "home", "team1", "team_a").ifBlank { homeObj?.let { value(it, "name", "title", "shortName") }.orEmpty() }
        val away = value(item, "awayTeamName", "away_team_name", "away", "team2", "team_b").ifBlank { awayObj?.let { value(it, "name", "title", "shortName") }.orEmpty() }
        if (home.isBlank() && away.isBlank()) return@mapNotNull null
        val status = value(item, "status", "state", "matchStatus", "match_status")
        val score = value(item, "score", "scores", "result", "currentScore", "current_score")
        SportsMatchCard(
            id = value(item, "id", "matchId", "match_id").ifBlank { index.toString() },
            league = value(item, "leagueName", "league_name", "competition", "league", "tournament"),
            home = home.ifBlank { "Team 1" },
            away = away.ifBlank { "Team 2" },
            homeLogo = value(item, "homeTeamLogo", "home_team_logo", "homeLogo", "home_logo").ifBlank { homeObj?.let { value(it, "logo", "image", "badge", "crest") }.orEmpty() },
            awayLogo = value(item, "awayTeamLogo", "away_team_logo", "awayLogo", "away_logo").ifBlank { awayObj?.let { value(it, "logo", "image", "badge", "crest") }.orEmpty() },
            status = status,
            score = score,
            time = value(item, "time", "startTime", "start_time", "date", "kickoff", "minute"),
            streamUrl = stream(item),
        )
    }
}
