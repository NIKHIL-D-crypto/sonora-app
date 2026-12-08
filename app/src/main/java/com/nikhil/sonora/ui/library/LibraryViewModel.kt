package com.nikhil.sonora.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nikhil.sonora.data.MusicRepository
import com.nikhil.sonora.domain.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data object Empty : LibraryUiState
    data object Error : LibraryUiState
    data class Ready(val songs: List<Song>) : LibraryUiState
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application)

    private val _uiState = MutableStateFlow<LibraryUiState>(LibraryUiState.Loading)
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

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
}
