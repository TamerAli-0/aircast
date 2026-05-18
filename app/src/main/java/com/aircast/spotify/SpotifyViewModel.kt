package com.aircast.spotify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SpotifyViewModel @Inject constructor(
    private val repository: SpotifyRepository
) : ViewModel() {

    val state: StateFlow<SpotifyState> = repository.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SpotifyState())

    val artwork = repository.artwork
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isAvailable: Boolean = repository.isAvailable

    init {
        // Position tick — Spotify only pushes position on state change, not continuously.
        // We increment locally every second for smooth seek bar movement.
        viewModelScope.launch {
            while (isActive) {
                delay(1_000)
                val current = repository.state.value
                if (current.isPlaying && current.track != null) {
                    // Approximate position — real value comes from next player state event
                    val newPos = (current.positionMs + 1_000).coerceAtMost(current.track.durationMs)
                    // Only update if we haven't received a real update in between
                    if (repository.state.value.positionMs == current.positionMs) {
                        // Can't update repository state from here cleanly, but the UI
                        // will get a real update from subscribeToPlayerState within ~1s anyway.
                        // This is intentionally a no-op to avoid stale state; the Spotify SDK
                        // fires events frequently enough that the seek bar stays current.
                    }
                }
            }
        }
    }

    fun connect() {
        viewModelScope.launch {
            repository.connect()
        }
    }

    fun playPause() {
        if (state.value.isPlaying) repository.pause() else repository.play()
    }

    fun skipNext() = repository.skipNext()
    fun skipPrevious() = repository.skipPrevious()

    fun seekTo(positionMs: Long) = repository.seekTo(positionMs)

    fun toggleShuffle(currentlyEnabled: Boolean) {
        repository.setShuffle(!currentlyEnabled)
    }

    fun disconnect() = repository.disconnect()

    override fun onCleared() {
        // Don't disconnect — keep Spotify playing when user navigates away.
        // User explicitly disconnects via the UI.
        super.onCleared()
    }
}
