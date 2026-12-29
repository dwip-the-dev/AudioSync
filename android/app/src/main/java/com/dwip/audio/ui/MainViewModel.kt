package com.dwip.audio.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dwip.audio.audio.AudioPlayer
import com.dwip.audio.model.AudioFormatSpec
import com.dwip.audio.model.DiscoveredPc
import com.dwip.audio.model.Quality
import com.dwip.audio.network.AudioClient
import com.dwip.audio.network.DiscoveryListener
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val pcs: List<DiscoveredPc> = emptyList(),
    val selectedPc: DiscoveredPc? = null,
    val selectedQuality: Quality = Quality.HIGH,
    val status: String = "Idle",
    val format: AudioFormatSpec? = null,
    val isStreaming: Boolean = false
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val discovery = DiscoveryListener()
    private val client = AudioClient()
    private val player = AudioPlayer()
    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            discovery.listen().collect { pc ->
                _state.update { s ->
                    val list = (s.pcs + pc).distinctBy { it.ip }
                    s.copy(pcs = list)
                }
            }
        }
    }

    fun selectPc(pc: DiscoveredPc) { _state.update { it.copy(selectedPc = pc) } }
    fun setQuality(q: Quality) { _state.update { it.copy(selectedQuality = q) } }

    fun start() {
        val pc = _state.value.selectedPc ?: return
        if (_state.value.isStreaming) return
        _state.update { it.copy(isStreaming = true, status = "Connecting...") }
        streamJob = viewModelScope.launch {
            client.stream(
                ip = pc.ip,
                port = pc.port,
                quality = _state.value.selectedQuality,
                player = player,
                onStatus = { msg -> _state.update { it.copy(status = msg) } },
                onFormat = { fmt -> _state.update { it.copy(format = fmt) } }
            )
            _state.update { it.copy(isStreaming = false) }
        }
    }

    fun stop() {
        streamJob?.cancel()
        client.stop()
        player.stop()
        _state.update { it.copy(isStreaming = false, status = "Stopped", format = null) }
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}
EOF