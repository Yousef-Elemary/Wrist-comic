package com.yousef.wristcomic

import android.app.Application
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState {
    object Loading : UiState
    data class NoHealthConnect(val needsUpdate: Boolean) : UiState
    object NeedsPermission : UiState
    data class Ready(val report: Report, val allGranted: Boolean) : UiState
    data class Failed(val message: String) : UiState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state
    private var job: Job? = null

    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            val ctx = getApplication<Application>()
            val status = HealthConnectClient.getSdkStatus(ctx)
            if (status == HealthConnectClient.SDK_UNAVAILABLE) {
                _state.value = UiState.NoHealthConnect(false)
                return@launch
            }
            if (status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) {
                _state.value = UiState.NoHealthConnect(true)
                return@launch
            }
            try {
                val client = HealthConnectClient.getOrCreate(ctx)
                val granted = client.permissionController.getGrantedPermissions()
                if (granted.none { it in HC.permissions }) {
                    _state.value = UiState.NeedsPermission
                    return@launch
                }
                if (_state.value !is UiState.Ready) _state.value = UiState.Loading
                val raw = HealthRepo.load(client, granted)
                val stages = StageStore.loadAll(ctx)
                val report = withContext(Dispatchers.Default) { Analyzer.analyze(raw, stages) }
                ScoreWidget.push(ctx, report)
                _state.value = UiState.Ready(report, granted.containsAll(HC.permissions))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UiState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }
}
