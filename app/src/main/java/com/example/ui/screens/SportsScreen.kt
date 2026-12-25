package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class SportsLink(
    val title: String,
    val description: String,
    val icon: String,
    val url: String,
)

@Composable
fun SportsScreen() {
    val uriHandler = LocalUriHandler.current
    val links = listOf(
        SportsLink("Cricket", "Live scores, fixtures and match updates", "🏏", "https://www.espncricinfo.com/live-cricket-score"),
        SportsLink("Football", "Live scores, leagues and fixtures", "⚽", "https://www.espn.com/soccer/scoreboard"),
        SportsLink("Basketball", "NBA scores and match schedules", "🏀", "https://www.espn.com/nba/scoreboard"),
        SportsLink("Tennis", "Tournament scores and results", "🎾", "https://www.espn.com/tennis/scoreboard"),
        SportsLink("Formula 1", "Race calendar and championship standings", "🏎️", "https://www.formula1.com/en/results.html"),
        SportsLink("All Sports", "Explore more sports and competitions", "🏆", "https://www.espn.com/"),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF090709)).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(top = 20.dp, bottom = 6.dp)) {
                Text("Sports", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(5.dp))
                Text("Scores, fixtures and results", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB9B2B8))
            }
        }
        items(links) { sport ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { uriHandler.openUri(sport.url) },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF191319)),
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(sport.icon, style = MaterialTheme.typography.headlineMedium)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sport.title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(sport.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB9B2B8))
                    }
                    Text("OPEN ↗", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE50936), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
