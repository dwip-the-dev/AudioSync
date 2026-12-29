package com.dwip.audio.service

import com.dwip.audio.model.AudioFormatSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackState(
    val status: String = "Idle",
    val isStreaming: Boolean = false,
    val format: AudioFormatSpec? = null
)

object PlaybackStateHolder {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()
    fun update(block: (PlaybackState) -> PlaybackState) { _state.value = block(_state.value) }
    fun reset() { _state.value = PlaybackState() }
}
EOF