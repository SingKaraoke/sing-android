package io.github.yohann69.sing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.yohann69.sing.PadViewModel
import io.github.yohann69.sing.tr

/** The queue: swipe a song away to remove it, arrows to reorder for hosts. */
@Composable
fun QueuePage(vm: PadViewModel) {
    val state by vm.state.collectAsState()
    val saved by vm.saved.collectAsState()
    Box(Modifier.fillMaxSize()) {
        BlobBackground(state.nowPlaying.entry?.song?.palette)
        QueueList(vm, compact = false, Modifier.fillMaxSize().widthIn(max = 900.dp).align(Alignment.TopCenter), PaddingValues(16.dp), header = {
            item {
                val minutes = state.queue.sumOf { it.song.durationMs } / 60000
                Text(if (state.queue.isEmpty()) tr("The queue is empty") else "${state.queue.size} ${tr("songs")} · ~$minutes min", style = MaterialTheme.typography.titleMedium, color = Ember.accentSoft)
                if (state.queue.isEmpty()) Text(tr("Swipe to the search page to get the party going."), color = Ember.text.copy(alpha = 0.7f), modifier = Modifier.padding(top = 6.dp))
                else Text(tr("Hold a song to move it, swipe it left to remove it."), style = MaterialTheme.typography.bodySmall, color = Ember.text.copy(alpha = 0.6f), modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            }
        }, footer = {
            if (state.requests.isNotEmpty()) {
                item { Text(tr("Requested"), style = MaterialTheme.typography.titleMedium, color = Ember.accentSoft, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)) }
                items(state.requests, key = { it.id }) { r -> ListItem({ Text(r.track.title) }, supportingContent = { Text("${r.track.artist} · ${r.votes} ♥") }, colors = ListItemDefaults.colors(containerColor = Color.Transparent)) }
            }
        })
    }
}
