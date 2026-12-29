package dev.dashcast.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CarConnectionState {
    DISCONNECTED,
    CONNECTED_LOCKED,
    CONNECTED_ACTIVE
}

enum class CarMode {
    BROWSER,
    MIRROR
}

enum class MirrorState {
    STOPPED,
    ACTIVE,
    STOPPED_BY_LOCK
}

sealed interface BrowserCommand {
    data class LoadUrl(val url: String) : BrowserCommand
    data object Back : BrowserCommand
    data object Forward : BrowserCommand
    data object Reload : BrowserCommand
    data object Home : BrowserCommand
}

class CarSessionRepository {

    private val _connectionState = MutableStateFlow(CarConnectionState.DISCONNECTED)
    val connectionState: StateFlow<CarConnectionState> = _connectionState.asStateFlow()

    private val _activeMode = MutableStateFlow(CarMode.BROWSER)
    val activeMode: StateFlow<CarMode> = _activeMode.asStateFlow()

    private val _mirrorState = MutableStateFlow(MirrorState.STOPPED)
    val mirrorState: StateFlow<MirrorState> = _mirrorState.asStateFlow()

    private val _aspectMode = MutableStateFlow(AspectMode.FIT)
    val aspectMode: StateFlow<AspectMode> = _aspectMode.asStateFlow()

    private val _currentUrl = MutableStateFlow(AppPreferences.DEFAULT_HOME_URL)
    val currentUrl: StateFlow<String> = _currentUrl.asStateFlow()

    private val _commands = MutableSharedFlow<BrowserCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<BrowserCommand> = _commands.asSharedFlow()

    @Volatile
    private var activeSessionTag: String? = null

    fun onCarConnectedLocked(sessionTag: String? = null) {
        activeSessionTag = sessionTag
        _connectionState.value = CarConnectionState.CONNECTED_LOCKED
    }

    fun onSafetyConfirmed() {
        _connectionState.value = CarConnectionState.CONNECTED_ACTIVE
    }

    fun onCarDisconnected(sessionTag: String? = null) {
        if (sessionTag != null && activeSessionTag != null && activeSessionTag != sessionTag) {
            return
        }
        activeSessionTag = null
        _connectionState.value = CarConnectionState.DISCONNECTED
    }

    fun setActiveMode(mode: CarMode) {
        _activeMode.value = mode
    }

    fun setMirrorState(state: MirrorState) {
        _mirrorState.value = state
    }

    fun setAspectMode(mode: AspectMode) {
        _aspectMode.value = mode
    }

    fun updateCurrentUrl(url: String) {
        if (url.isNotBlank()) {
            _currentUrl.value = url
        }
    }

    fun sendCommand(command: BrowserCommand) {
        if (command is BrowserCommand.LoadUrl) {
            _currentUrl.value = command.url
            _activeMode.value = CarMode.BROWSER
        }
        _commands.tryEmit(command)
    }
}
