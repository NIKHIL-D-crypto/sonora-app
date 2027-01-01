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
import com.nikhil.sonora.data.SettingsRepository
import com.nikhil.sonora.data.db.AppDatabase
import com.nikhil.sonora.domain.AppSettings
import com.nikhil.sonora.domain.PlayStat
import com.nikhil.sonora.domain.PlaylistEntry
import com.nikhil.sonora.domain.PlaylistSummary
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.SortOrder
import com.nikhil.sonora.domain.buildPlaylistSummaries
import com.nikhil.sonora.domain.isSongVisible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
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
    private val settingsRepository = SettingsRepository.get(application)

    /** The result of scanning the phone, before the user's settings are applied. */
    private sealed interface Scan {
        data object Loading : Scan
        data object Error : Scan
        data class Done(val songs: List<Song>) : Scan
    }

    private val scan = MutableStateFlow<Scan>(Scan.Loading)

    val settings: StateFlow<AppSettings> = settingsRepository.settings

    /** Every music file found, including the ones the settings hide. Used by the folder settings. */
    val scannedSongs: StateFlow<List<Song>> = scan
        .map { (it as? Scan.Done)?.songs.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The library as the user wants to see it: the scan with the settings applied. */
    val uiState: StateFlow<LibraryUiState> = combine(scan, settingsRepository.settings) { result, current ->
        when (result) {
            Scan.Loading -> LibraryUiState.Loading
            Scan.Error -> LibraryUiState.Error
            is Scan.Done -> {
                val visible = result.songs.filter { isSongVisible(it, current) }
                if (visible.isEmpty()) LibraryUiState.Empty else LibraryUiState.Ready(visible)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LibraryUiState.Loading)

    val songControls = SongListControls()
    val favoriteControls = SongListControls()
    val searchControls = SongListControls()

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
        uiState,
    ) { lists, entries, state ->
        val available = (state as? LibraryUiState.Ready)?.songs?.map { it.id }?.toSet().orEmpty()
        buildPlaylistSummaries(lists, entries, available)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var loadJob: Job? = null

    /** Scans the library. Keeps showing the current list while refreshing. */
    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (scan.value !is Scan.Done) {
                scan.value = Scan.Loading
            }
            scan.value = try {
                Scan.Done(repository.loadSongs())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Scan.Error
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settingsRepository.update(transform)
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
