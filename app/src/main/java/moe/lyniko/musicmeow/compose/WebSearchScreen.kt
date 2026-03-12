package moe.lyniko.musicmeow.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.lyniko.musicmeow.compose.model.WebSearchTarget
import moe.lyniko.musicmeow.compose.model.WebTagCandidate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebSearchScreen(
    target: WebSearchTarget,
    candidates: List<WebTagCandidate>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onApply: (WebTagCandidate) -> Unit,
    onEditTagConfig: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Web ${target.name.lowercase()} candidates") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (target == WebSearchTarget.Tags) {
                        IconButton(onClick = onEditTagConfig) {
                            Icon(Icons.Default.Menu, contentDescription = "Tag apply options")
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        if (isLoading && candidates.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Searching...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (candidates.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text("No web candidates yet.")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(candidates, key = { candidate -> "${candidate.source}-${candidate.title}-${candidate.artist}" }) { candidate ->
                    val candidateBitmap = rememberImageBitmap(
                        bytes = candidate.imageBytes,
                        maxDimension = 128
                    )
                    val hasImageData = candidate.imageBytes != null && candidate.imageBytes.isNotEmpty()
                    val durationLabel = candidate.durationMs?.takeIf { it > 0L }?.let { duration ->
                        formatDuration(duration)
                    }
                    ListItem(
                        headlineContent = { Text(candidate.title) },
                        supportingContent = {
                            Text(
                                text = when (target) {
                                    WebSearchTarget.Tags -> "${candidate.artist} - ${candidate.album}"
                                    WebSearchTarget.Lyrics -> candidate.lyric
                                    WebSearchTarget.Picture -> "Tap apply to set this cover artwork"
                                },
                                maxLines = if (target == WebSearchTarget.Lyrics) 3 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        overlineContent = { Text(candidate.source) },
                        leadingContent = {
                            CoverThumb(
                                bitmap = candidateBitmap,
                                hasImageData = hasImageData,
                                fallbackIcon = Icons.Default.Album,
                                modifier = Modifier.size(52.dp)
                            )
                        },
                        trailingContent = {
                            if (durationLabel != null) {
                                Text(durationLabel)
                            }
                        },
                        modifier = Modifier.clickable { onApply(candidate) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
