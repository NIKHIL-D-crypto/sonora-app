package com.nikhil.sonora.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nikhil.sonora.data.FavoritesRepository
import com.nikhil.sonora.data.MusicRepository
import com.nikhil.sonora.data.db.AppDatabase
import com.nikhil.sonora.domain.Song
import com.nikhil.sonora.domain.SortOrder
import com.nikhil.sonora.domain.filterAndSort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data object Empty : LibraryUiState
    data object Error : LibraryUiState

    /** [songs] is already filtered by the search and favorites switch, and sorted. */
    data class Ready(
        val songs: List<Song>,
        val totalCount: Int,
        val query: String,
        val sortOrder: SortOrder,
        val favoritesOnly: Boolean,
        val favoriteIds: Set<Long>,
    ) : LibraryUiState
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application)
    private val favorites = FavoritesRepository(AppDatabase.get(application).favoriteDao())

    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    val favoriteIds: StateFlow<Set<Long>> = favorites.favoriteIds
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private var allSongs: List<Song> = emptyList()
    private var query: String = ""
    private var sortOrder: SortOrder = SortOrder.TITLE
    private var favoritesOnly: Boolean = false
    private var loadJob: Job? = null

    init {
        // Rebuild the list whenever a favorite is added or removed.
        viewModelScope.launch {
            favoriteIds.collect {
                if (_uiState.value is LibraryUiState.Ready) _uiState.value = buildState()
            }
        }
    }

    /** Scans the library. Keeps showing the current list while refreshing. */
    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (_uiState.value !is LibraryUiState.Ready) {
                _uiState.value = LibraryUiState.Loading
            }
            _uiState.value = try {
                allSongs = repository.loadSongs()
                buildState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LibraryUiState.Error
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        query = newQuery
        if (_uiState.value is LibraryUiState.Ready) _uiState.value = buildState()
    }

    fun onSortChange(newOrder: SortOrder) {
        sortOrder = newOrder
        if (_uiState.value is LibraryUiState.Ready) _uiState.value = buildState()
    }

    fun onFavoritesOnlyChange(value: Boolean) {
        favoritesOnly = value
        if (_uiState.value is LibraryUiState.Ready) _uiState.value = buildState()
    }

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch {
            favorites.setFavorite(songId, songId !in favoriteIds.value)
        }
    }

    private fun buildState(): LibraryUiState {
        if (allSongs.isEmpty()) return LibraryUiState.Empty
        val ids = favoriteIds.value
        val base = if (favoritesOnly) allSongs.filter { it.id in ids } else allSongs
        return LibraryUiState.Ready(
            songs = filterAndSort(base, query, sortOrder),
            totalCount = base.size,
            query = query,
            sortOrder = sortOrder,
            favoritesOnly = favoritesOnly,
            favoriteIds = ids,
        )
    }
}
