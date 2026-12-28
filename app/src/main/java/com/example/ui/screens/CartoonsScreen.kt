package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

data class CartoonChannel(val name: String, val url: String)

private val cartoonChannels = listOf(
    CartoonChannel("Chhota Bheem", "http://new.rkdy-playlist.workers.dev/p1/live/481514.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Shuper Bheem", "http://new.rkdy-playlist.workers.dev/p1/live/481522.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Mighty Raju", "http://new.rkdy-playlist.workers.dev/p1/live/481520.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Chikoo aur Banti", "http://new.rkdy-playlist.workers.dev/p1/live/481515.m3u8?token=RKDYIPTV&key=rkdyiptv{yrsxm5pbamozmqky}"),
    CartoonChannel("Chacha Bhatija", "http://new.rkdy-playlist.workers.dev/p1/live/481513.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Cattu Battu", "http://new.rkdy-playlist.workers.dev/p1/live/481516.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Keymon", "http://new.rkdy-playlist.workers.dev/p1/live/481517.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Kicko and Super", "http://new.rkdy-playlist.workers.dev/p1/live/481518.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Little Singham", "http://new.rkdy-playlist.workers.dev/p1/live/481519.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Little Krishna", "http://new.rkdy-playlist.workers.dev/p1/live/481524.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Vir The Robot Boy", "http://new.rkdy-playlist.workers.dev/p1/live/481523.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Kids Krish", "http://new.rkdy-playlist.workers.dev/p1/live/481528.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Mickey Mouse", "http://new.rkdy-playlist.workers.dev/p1/live/481530.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Tom And Jerry", "http://new.rkdy-playlist.workers.dev/p1/live/481531.m3u8?token=RKDYIPTV&key=rkdyiptv{sq4mk1x4pww0h3ml}"),
    CartoonChannel("Ben 10", "http://new.rkdy-playlist.workers.dev/p1/live/473727.m3u8?token=RKDYIPTV&key=rkdyiptv{tn83irwg96tba5hw}"),
    CartoonChannel("Ben 10 (2)", "http://183.giatvcdn.com/giatvplayout7/giatv-212697/playlist.m3u8"),
    CartoonChannel("Power Rangers", "http://new.rkdy-playlist.workers.dev/p1/live/473691.m3u8?token=RKDYIPTV&key=rkdyiptv{yrsxm5pbamozmqky}"),
    CartoonChannel("Shaun The Sheep", "http://new.rkdy-playlist.workers.dev/p1/live/480684.m3u8?token=RKDYIPTV&key=rkdyiptv{yrsxm5pbamozmqky}"),
    CartoonChannel("SpongeBob", "http://new.rkdy-playlist.workers.dev/p1/live/4003.m3u8?token=RKDYIPTV&key=rkdyiptv{tn83irwg96tba5hw}"),
    CartoonChannel("Inspector Gadget", "http://new.rkdy-playlist.workers.dev/p1/live/4219.m3u8?token=RKDYIPTV&key=rkdyiptv{tn83irwg96tba5hw}"),
    CartoonChannel("Scooby Doo", "http://new.rkdy-playlist.workers.dev/p1/live/482289.m3u8?token=RKDYIPTV&key=rkdyiptv{tn83irwg96tba5hw}"),
    CartoonChannel("Bugs Bunny", "http://new.rkdy-playlist.workers.dev/p1/live/3995.m3u8?token=RKDYIPTV&key=rkdyiptv{tn83irwg96tba5hw}"),
    CartoonChannel("The Simpsons", "http://new.rkdy-playlist.workers.dev/p1/live/4288.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Omar And Hanna", "http://new.rkdy-playlist.workers.dev/p1/live/3989.m3u8?token=RKDYIPTV&key=rkdyiptv{tn83irwg96tba5hw}"),
    CartoonChannel("Angry Birds", "http://new.rkdy-playlist.workers.dev/p1/live/3993.m3u8?token=RKDYIPTV&key=rkdyiptv{tn83irwg96tba5hw}"),
    CartoonChannel("Vlad And Niki", "http://new.rkdy-playlist.workers.dev/p1/live/481406.m3u8?token=RKDYIPTV&key=rkdyiptv{tn83irwg96tba5hw}"),
    CartoonChannel("Tom And Jerry (2)", "http://new.rkdy-playlist.workers.dev/p1/live/4005.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Pink Panther", "http://new.rkdy-playlist.workers.dev/p1/live/4001.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Karameesh", "http://new.rkdy-playlist.workers.dev/p1/live/2781.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Toyor Aljanah", "http://new.rkdy-playlist.workers.dev/p1/live/2773.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Atfal", "http://new.rkdy-playlist.workers.dev/p1/live/2960.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Wanasat Baby", "http://new.rkdy-playlist.workers.dev/p1/live/2716.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Spacetoon", "http://new.rkdy-playlist.workers.dev/p1/live/2711.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Rawdati", "http://new.rkdy-playlist.workers.dev/p1/live/2986.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Ien TV HD", "http://new.rkdy-playlist.workers.dev/p1/live/2987.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Gulli", "http://new.rkdy-playlist.workers.dev/p1/live/6683.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Baraem HD", "http://new.rkdy-playlist.workers.dev/p1/live/6684.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Jeem HD", "http://new.rkdy-playlist.workers.dev/p1/live/6685.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Boomerang", "http://new.rkdy-playlist.workers.dev/p1/live/6682.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("CN Arab Cartoon", "http://new.rkdy-playlist.workers.dev/p1/live/2662.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Majid Kids", "http://new.rkdy-playlist.workers.dev/p1/live/2735.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Taha", "http://new.rkdy-playlist.workers.dev/p1/live/3030.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Kids HD", "http://new.rkdy-playlist.workers.dev/p1/live/6946.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Kids Zone TV HD", "http://new.rkdy-playlist.workers.dev/p1/live/6947.m3u8?token=RKDYIPTV&key=rkdyiptv{xukae4htz9mzqjwv}"),
    CartoonChannel("Ben 10 24/7 Hindi", "http://playout.vidiyo.com/api/v1/streams/f99e880b7985a81935fb9819108aaead32efcef9ef18844339c06fe25131a72b/master.m3u8"),
    CartoonChannel("Scooby", "http://183.giatvcdn.com/giatvplayout7/giatv-212534/playlist.m3u8"),
    CartoonChannel("Phineas And Ferb", "http://183.giatvcdn.com/giatvplayout7/giatv-212841/playlist.m3u8"),
    CartoonChannel("Winx", "http://183.giatvcdn.com/giatvplayout7/giatv-212687/playlist.m3u8"),
    CartoonChannel("Power Kids TV", "http://cc-j2qrmdlg5y7lg.akamaized.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-j2qrmdlg5y7lg/powerkids.m3u8"),
    CartoonChannel("Green Gold TV", "http://jmp2.uk/stvp-IN4000625P"),
    CartoonChannel("Epic Kids", "http://jmp2.uk/stvp-IN800021X7"),
    CartoonChannel("PBS Kids", "http://2-fss-2.streamhoster.com/pl_140/amlst:200914-1298290/playlist.m3u8"),
    CartoonChannel("3ABN Kids", "http://tvsen6.aynaott.com/3abnkids/index.m3u8"),
    CartoonChannel("Dios Te Ve Kids", "http://s.emisoras.tv:8081/diostevekids/index.m3u8"),
    CartoonChannel("Moonbug Kids", "http://tvsen6.aynaott.com/MoonbugKids/index.m3u8"),
    CartoonChannel("Cartoon Network", "http://vodzong.mjunoon.tv:8087/streamtest/cartoon-network-87/playlist.m3u8"),
    CartoonChannel("Da Vinci Kids", "http://iptv.prosto.tv:7000/ch78/video.m3u8"),
    CartoonChannel("Niki Kids", "http://iptv.prosto.tv:7000/ch71/video.m3u8"),
    CartoonChannel("Niki Jr Kids", "http://iptv.prosto.tv:7000/ch72/video.m3u8"),
    CartoonChannel("Kino Kazka Kids", "http://iptv.prosto.tv:7000/ch79/video.m3u8"),
    CartoonChannel("Cartoon Network (2)", "http://iptv.prosto.tv:7000/ch207/video.m3u8"),
)

@Composable
fun CartoonsScreen(onChannelClick: (CartoonChannel) -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        cartoonChannels.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090709))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Cartoons",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${filtered.size} channels",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFAAAAAA),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search cartoon channels") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFFE50914),
                unfocusedBorderColor = Color(0xFF444044),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Color(0xFFE50914),
            ),
        )
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No channels found", color = Color(0xFFAAAAAA))
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.name }) { channel ->
                    Card(
                        onClick = { onChannelClick(channel) },
                        modifier = Modifier.fillMaxWidth().height(104.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B171B)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(10.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = channel.name,
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play ${channel.name}",
                                    tint = Color(0xFFE50914),
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
