package com.nikhil.sonora.ui.library

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nikhil.sonora.data.FavoritesRepository
import com.nikhil.sonora.data.ListeningRepository
import com.nikhil.sonora.data.MusicRepository
import com.nikhil.sonora.data.PlaylistRepository
import com.nikhil.sonora.data.db.AppDatabase
import com.nikhil.sonora.domain.PlayStat
import com.nikhil.sonora.domain.PlaylistEntry
import com.nikhil.sonora.domain.PlaylistSummary
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.SortOrder
import com.nikhil.sonora.domain.buildPlaylistSummaries
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data object Empty : LibraryUiState
    data object Error : LibraryUiState
    data class Ready(val songs: List<Song>) : LibraryUiState
}

/** Search text and sort order of one song list. Kept here so it survives tab switches. */
class SongListControls {
    var query by mutableStateOf("")
    var sortOrder by mutableStateOf(SortOrder.TITLE)
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application)
    private val database = AppDatabase.get(application)
    private val favorites = FavoritesRepository(database.favoriteDao())
    private val playlistRepository = PlaylistRepository(database)
    private val listening = ListeningRepository(database.listeningDao())

    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    val songControls = SongListControls()
    val favoriteControls = SongListControls()

    val favoriteIds: StateFlow<Set<Long>> = favorites.favoriteIds
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val playlistEntries: StateFlow<List<PlaylistEntry>> = playlistRepository.entries
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Play counts and last played times, for Recently played and Most played. */
    val playStats: StateFlow<List<PlayStat>> = listening.stats
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Playlist rows with song counts. Null until the database has answered. */
    val playlists: StateFlow<List<PlaylistSummary>?> = combine(
        playlistRepository.playlists,
        playlistRepository.entries,
        _uiState,
    ) { lists, entries, state ->
        val available = (state as? LibraryUiState.Ready)?.songs?.map { it.id }?.toSet().orEmpty()
        buildPlaylistSummaries(lists, entries, available)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var loadJob: Job? = null

    /** Scans the library. Keeps showing the current list while refreshing. */
    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (_uiState.value !is LibraryUiState.Ready) {
                _uiState.value = LibraryUiState.Loading
            }
            _uiState.value = try {
                val songs = repository.loadSongs()
                if (songs.isEmpty()) LibraryUiState.Empty else LibraryUiState.Ready(songs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LibraryUiState.Error
            }
        }
    }

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch {
            favorites.setFavorite(songId, songId !in favoriteIds.value)
        }
    }

    fun createPlaylist(name: String, songIds: List<Long> = emptyList()) {
        viewModelScope.launch { playlistRepository.create(name, songIds) }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch { playlistRepository.rename(playlistId, name) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { playlistRepository.delete(playlistId) }
    }

    /** Calls [onResult] with true if the song was added, false if it was already there. */
    fun addSongToPlaylist(playlistId: Long, songId: Long, onResult: (added: Boolean) -> Unit) {
        viewModelScope.launch {
            val added = playlistRepository.addSongs(playlistId, listOf(songId)) > 0
            onResult(added)
        }
    }

    fun removeFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { playlistRepository.removeSong(playlistId, songId) }
    }
}
