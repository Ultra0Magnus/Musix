package com.louis.musix.ui.screens.artist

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.louis.musix.domain.model.ArtistAlbum
import com.louis.musix.domain.model.Song
import com.louis.musix.domain.model.formatDuration
import com.louis.musix.ui.components.LocalCurrentSongId
import com.louis.musix.ui.components.PageHeader
import com.louis.musix.ui.components.PillButton
import com.louis.musix.ui.components.SectionTitle
import com.louis.musix.ui.components.ShimmerBox
import com.louis.musix.ui.components.VinylDisc
import com.louis.musix.ui.theme.PillShape
import org.koin.androidx.compose.koinViewModel

/**
 * Album page — sleeve + record hero, album metadata, numbered tracklist and
 * a "More by <artist>" shelf.
 *
 * @param albumName     Album name (displayed in the hero).
 * @param playlistUrl   YouTube Music playlist URL of the album.
 * @param artistName    Album artist, or blank if unknown.
 * @param artworkUrl    Album cover, or blank to fall back to the first track's thumbnail.
 * @param onSongClick   Starts playback of a track.
 * @param onArtistClick Opens the artist page.
 * @param onAlbumClick  Opens another album by the same artist.
 * @param onBack        Navigates back.
 */
@Composable
fun AlbumDetailScreen(
    albumName: String,
    playlistUrl: String,
    artistName: String,
    artworkUrl: String,
    onSongClick: (songs: List<Song>, index: Int) -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (ArtistAlbum) -> Unit,
    onBack: () -> Unit,
) {
    val viewModel: AlbumDetailViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(playlistUrl) {
        viewModel.loadAlbum(playlistUrl, artistName)
    }

    // Artist shown in the hero: the navigation argument, else the tracks' uploader.
    val displayArtist = artistName.ifBlank { state.songs.firstOrNull()?.artist.orEmpty() }
    val cover = artworkUrl.ifBlank { state.songs.firstOrNull()?.thumbnailUrl.orEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item { PageHeader(onBack = onBack, label = "Album") }

        // ── Hero ─────────────────────────────────────────────────────────────
        item {
            AlbumHero(
                albumName     = albumName,
                artistName    = displayArtist,
                coverUrl      = cover,
                trackCount    = state.songs.size,
                totalSeconds  = state.totalDurationSeconds,
                isPartial     = state.isPartial,
                canPlay       = state.songs.isNotEmpty(),
                onPlayAll     = { onSongClick(state.songs, 0) },
                onShuffle     = { onSongClick(state.songs.shuffled(), 0) },
                onArtistClick = if (displayArtist.isNotBlank()) {
                    { onArtistClick(displayArtist) }
                } else null,
            )
        }

        // ── Tracklist ────────────────────────────────────────────────────────
        when {
            state.isLoading -> items(6) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .height(52.dp),
                    cornerRadius = 26.dp,
                )
            }
            state.error != null -> item {
                Text(
                    text      = state.error!!,
                    style     = MaterialTheme.typography.bodyMedium,
                    color     = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier  = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
            else -> itemsIndexed(
                items = state.songs,
                key   = { i, song -> "${i}_${song.id}" },
            ) { index, song ->
                AlbumTrackRow(
                    number     = index + 1,
                    song       = song,
                    showArtist = displayArtist.isNotBlank() &&
                        !song.artist.equals(displayArtist, ignoreCase = true),
                    onClick    = { onSongClick(state.songs, index) },
                )
            }
        }

        // ── More by the artist ───────────────────────────────────────────────
        if (state.moreAlbums.isNotEmpty() && displayArtist.isNotBlank()) {
            item {
                SectionTitle(
                    "More by $displayArtist",
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(items = state.moreAlbums, key = { it.id }) { album ->
                        AlbumRecord(album = album, onClick = { onAlbumClick(album) })
                    }
                }
            }
        }
    }
}

// ── Local composables ─────────────────────────────────────────────────────────

/** Sleeve (square cover) with the record sliding out of it, then title, artist, meta and actions. */
@Composable
private fun AlbumHero(
    albumName: String,
    artistName: String,
    coverUrl: String,
    trackCount: Int,
    totalSeconds: Long,
    isPartial: Boolean,
    canPlay: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onArtistClick: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(280.dp)
                .height(200.dp),
            contentAlignment = Alignment.Center,
        ) {
            VinylDisc(
                artworkUrl    = coverUrl.ifBlank { null },
                labelKey      = albumName,
                labelFraction = 0.4f,
                modifier      = Modifier
                    .offset(x = 40.dp)
                    .size(188.dp),
            )
            val sleeveShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .offset(x = (-40).dp)
                    .size(200.dp)
                    .shadow(16.dp, sleeveShape)
                    .clip(sleeveShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (coverUrl.isNotBlank()) {
                    AsyncImage(
                        model              = coverUrl,
                        contentDescription = "Album cover",
                        contentScale       = ContentScale.Crop,
                        modifier           = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector        = Icons.Outlined.Album,
                        contentDescription = null,
                        tint               = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier           = Modifier.size(64.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text      = albumName,
            style     = MaterialTheme.typography.displaySmall,
            color     = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines  = 2,
            overflow  = TextOverflow.Ellipsis,
        )
        if (artistName.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text     = artistName,
                style    = MaterialTheme.typography.titleMedium,
                color    = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(PillShape)
                    .then(if (onArtistClick != null) Modifier.clickable { onArtistClick() } else Modifier)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        if (trackCount > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                text  = albumMeta(trackCount, totalSeconds, isPartial),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (canPlay) {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(text = "Play all", icon = Icons.Outlined.PlayArrow, onClick = onPlayAll)
                PillButton(text = "Shuffle", icon = Icons.Outlined.Shuffle, outlined = true, onClick = onShuffle)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Tracklist row: track number (or an equaliser when it is the current song), title, duration. */
@Composable
private fun AlbumTrackRow(
    number: Int,
    song: Song,
    showArtist: Boolean,
    onClick: () -> Unit,
) {
    val isCurrent = LocalCurrentSongId.current == song.id
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
            if (isCurrent) {
                Icon(
                    imageVector        = Icons.Outlined.GraphicEq,
                    contentDescription = "Now playing",
                    tint               = MaterialTheme.colorScheme.primary,
                    modifier           = Modifier.size(20.dp),
                )
            } else {
                Text(
                    text  = number.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text     = song.title,
                style    = MaterialTheme.typography.titleMedium,
                color    = if (isCurrent) MaterialTheme.colorScheme.primary
                           else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showArtist) {
                Text(
                    text     = song.artist,
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (song.durationSeconds > 0) {
            Text(
                text     = formatDuration(song.durationSeconds),
                style    = MaterialTheme.typography.bodySmall,
                color    = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, end = 14.dp),
            )
        }
    }
}

/**
 * "12 tracks · 43 min", or "12 tracks · 1 h 05 min" for long albums.
 * When only part of the album was loaded ([isPartial]) it reads "500+ tracks"
 * and omits the duration, which would not be the album total.
 */
internal fun albumMeta(trackCount: Int, totalSeconds: Long, isPartial: Boolean = false): String {
    if (isPartial) return "$trackCount+ tracks"
    val tracks = "$trackCount track${if (trackCount > 1) "s" else ""}"
    if (totalSeconds <= 0) return tracks
    val totalMinutes = (totalSeconds + 30) / 60
    val duration = if (totalMinutes >= 60)
        "${totalMinutes / 60} h ${"%02d".format(totalMinutes % 60)} min"
    else
        "$totalMinutes min"
    return "$tracks · $duration"
}
