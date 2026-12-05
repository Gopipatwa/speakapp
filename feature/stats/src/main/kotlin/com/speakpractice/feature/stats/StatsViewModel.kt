package com.speakpractice.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speakpractice.core.model.ModelKind
import com.speakpractice.data.models.DeviceInfo
import com.speakpractice.data.models.ModelCatalogRepository
import com.speakpractice.data.models.ModelStore
import com.speakpractice.data.settings.SessionHistoryRepository
import com.speakpractice.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What this phone is, and how much room the models take. */
data class DeviceSummary(
    val phone: String,
    val chip: String,
    val cores: Int,
    val ramGb: Int,
    val freeRamMb: Long,
    val abi: String,
    val android: String,
    val modelsBytes: Long,
    val freeBytes: Long,
    val chatModel: String?,
    val sttEngine: String,
)

data class StatsUiState(
    val loading: Boolean = true,
    val stats: Stats = Stats.EMPTY,
    val device: DeviceSummary? = null,
    /** Model id to display name, for engine rows. */
    val names: Map<String, String> = emptyMap(),
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val history: SessionHistoryRepository,
    settings: SettingsRepository,
    private val store: ModelStore,
    private val catalog: ModelCatalogRepository,
    private val device: DeviceInfo,
) : ViewModel() {
    private val deviceRefresh = MutableStateFlow(0)

    private val names: Map<String, String> by lazy {
        ModelKind.entries.flatMap { catalog.all(it) }.associate { it.id to it.displayName }
    }

    val state: StateFlow<StatsUiState> = combine(
        history.history.filterNotNull().map { StatsCalculator.compute(it, LocalDate.now(), ZoneId.systemDefault()) },
        settings.settings,
        store.installed,
        deviceRefresh,
    ) { stats, s, _, _ ->
        StatsUiState(
            loading = false,
            stats = stats,
            names = names,
            device = DeviceSummary(
                phone = device.phoneModel,
                chip = device.chip,
                cores = device.cpuCores,
                ramGb = device.totalRamGb,
                freeRamMb = device.availableRamBytes() / 1_048_576,
                abi = device.abi,
                android = device.androidVersion,
                modelsBytes = store.totalSizeOnDisk(),
                freeBytes = store.freeSpace(),
                chatModel = s.chatModelId?.let { names[it] ?: it },
                sttEngine = s.sttEngine.name.lowercase().replaceFirstChar { it.uppercase() },
            ),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    /** Re-reads free memory and storage, which change while the app runs. */
    fun refreshDevice() {
        deviceRefresh.value++
    }

    fun clearHistory() {
        viewModelScope.launch { history.clear() }
    }
}
