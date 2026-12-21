package com.louis.musix.ui.screens.artist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.louis.musix.data.newpipe.YouTubeRepository
import com.louis.musix.domain.model.ArtistAlbum
import com.louis.musix.domain.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ─── Album page state ────────────────────────────────────────────────────────

data class AlbumDetailUiState(
    val songs: List<Song>              = emptyList(),
    val isLoading: Boolean             = true,
    val error: String?                 = null,
    /** Other albums by the same artist ("More by …" section). */
    val moreAlbums: List<ArtistAlbum>  = emptyList(),
    /** True when only part of a very long album was loaded (count/duration are not totals). */
    val isPartial: Boolean             = false,
) {
    /** Total running time in seconds. */
    val totalDurationSeconds: Long get() = songs.sumOf { it.durationSeconds.coerceAtLeast(0) }
}

// ─── ViewModel ─────────────────────────────────────────────────────────────────

class AlbumDetailViewModel(
    private val youtubeRepo: YouTubeRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AlbumDetailUiState())
    val uiState: StateFlow<AlbumDetailUiState> = _uiState.asStateFlow()

    private var loadedUrl: String? = null
    private var loadJob: Job? = null

    /**
     * Loads the album tracks and, when the artist is known, the artist's other
     * albums. Called from a [LaunchedEffect] in [AlbumDetailScreen]; a repeated
     * call for an album that is loading or loaded (e.g. after a configuration
     * change) is a no-op, while a failed load is retried.
     */
    fun loadAlbum(playlistUrl: String, artistName: String) {
        if (playlistUrl == loadedUrl) return
        loadedUrl = playlistUrl
        loadJob?.cancel()
        _uiState.value = AlbumDetailUiState()

        loadJob = viewModelScope.launch {
            launch {
                try {
                    val songs = youtubeRepo.getAlbumTracks(playlistUrl)
                    if (songs.isEmpty()) loadedUrl = null   // allow a retry
                    _uiState.update {
                        it.copy(
                            songs     = songs,
                            isPartial = youtubeRepo.isAlbumTruncated(playlistUrl),
                            isLoading = false,
                            error     = if (songs.isEmpty()) "No tracks found in this album" else null,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    loadedUrl = null   // a failed load can be retried (e.g. after rotation)
                    _uiState.update {
                        it.copy(isLoading = false, error = e.localizedMessage ?: "Failed to load album")
                    }
                }
            }

            if (artistName.isNotBlank()) {
                launch {
                    // searchAlbums never throws and is cached from the artist page.
                    val others = youtubeRepo.searchAlbums(artistName)
                        .filterNot { it.playlistUrl == playlistUrl }
                    _uiState.update { it.copy(moreAlbums = others) }
                }
            }
        }
    }
}
