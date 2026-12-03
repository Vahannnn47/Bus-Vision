package com.busvision.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.busvision.app.Config
import com.busvision.app.data.ApiClient
import com.busvision.app.data.ChatMsg
import com.busvision.app.data.ChatRequest
import com.busvision.app.data.LiveState
import com.busvision.app.data.RouteInfo
import com.busvision.app.data.RouteOption
import com.busvision.app.data.Stop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class UiState(
    val stops: List<Stop> = emptyList(),
    val routes: List<RouteInfo> = emptyList(),
    val live: LiveState? = null,
    val options: List<RouteOption> = emptyList(),
    val selectedOption: RouteOption? = null,
    val activeTripOption: RouteOption? = null,
    val error: String? = null,
    val loading: Boolean = false,
    val isRefreshing: Boolean = false,
    val language: String = "hy", // default language "hy", "en", "ru"
    val searchQuery: String = "",
    val originStopId: String? = null,
    val destStopId: String? = null
)

class BusViewModel : ViewModel() {
    private val api = ApiClient.api

    var uiState by mutableStateOf(UiState())
        private set

    val messages = mutableStateListOf(
        ChatMsg(false, "Բարև՛։ Հարցրեք ինձ երթուղու մասին, օրինակ՝ «Կոմիտասից Օպերա» կամ \"Davtashen to Zeytun\".")
    )

    init {
        loadInitialData()
        startPolling()
    }

    fun refreshData() {
        viewModelScope.launch {
            uiState = uiState.copy(isRefreshing = true)
            try {
                val stops = api.stops()
                val routes = api.routes()
                val live = api.buses()
                uiState = uiState.copy(
                    stops = stops,
                    routes = routes,
                    live = live,
                    error = null,
                    isRefreshing = false
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    error = "Cannot reach server (${Config.BASE_URL}): ${e.message}",
                    isRefreshing = false
                )
            }
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            uiState = uiState.copy(loading = true)
            try {
                val stops = api.stops()
                val routes = api.routes()
                val live = api.buses()
                uiState = uiState.copy(
                    stops = stops,
                    routes = routes,
                    live = live,
                    error = null,
                    loading = false
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    error = "Cannot reach server (${Config.BASE_URL}): ${e.message}",
                    loading = false
                )
            }
        }
    }

    private fun startPolling() {
        viewModelScope.launch {
            while (true) {
                delay(5000)
                try {
                    val live = api.buses()
                    val stops = if (uiState.stops.isEmpty()) api.stops() else uiState.stops
                    val routes = if (uiState.routes.isEmpty()) api.routes() else uiState.routes
                    uiState = uiState.copy(live = live, stops = stops, routes = routes, error = null)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun setLanguage(lang: String) {
        uiState = uiState.copy(language = lang)
    }

    fun setSearchQuery(query: String) {
        uiState = uiState.copy(searchQuery = query)
    }

    fun setOriginStop(stopId: String?) {
        uiState = uiState.copy(originStopId = stopId)
    }

    fun setDestStop(stopId: String?) {
        uiState = uiState.copy(destStopId = stopId)
    }

    fun swapStops() {
        uiState = uiState.copy(
            originStopId = uiState.destStopId,
            destStopId = uiState.originStopId
        )
    }

    fun selectOption(option: RouteOption?) {
        uiState = uiState.copy(selectedOption = option)
    }

    fun startTrip(option: RouteOption) {
        uiState = uiState.copy(activeTripOption = option, selectedOption = option)
    }

    fun endTrip() {
        uiState = uiState.copy(activeTripOption = null)
    }

    fun findRoutes(origin: String? = uiState.originStopId, destination: String? = uiState.destStopId) {
        if (origin.isNull_or_blank() || destination.isNull_or_blank()) return
        val orig = origin!!
        val dest = destination!!
        viewModelScope.launch {
            uiState = uiState.copy(loading = true)
            try {
                val r = api.plan(orig, dest)
                uiState = uiState.copy(
                    options = r.options,
                    selectedOption = r.options.firstOrNull(),
                    error = null,
                    loading = false
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    error = "Planning failed: ${e.message}",
                    loading = false
                )
            }
        }
    }

    fun sendChat(text: String) {
        if (text.isBlank()) return
        messages.add(ChatMsg(true, text))
        viewModelScope.launch {
            uiState = uiState.copy(loading = true)
            try {
                val r = api.chat(ChatRequest(text))
                messages.add(ChatMsg(false, r.reply))
                if (r.options.isNotEmpty()) {
                    uiState = uiState.copy(
                        options = r.options,
                        selectedOption = r.options.first()
                    )
                }
            } catch (e: Exception) {
                messages.add(ChatMsg(false, "Server error: ${e.message}"))
            }
            uiState = uiState.copy(loading = false)
        }
    }

    private fun String?.isNull_or_blank(): Boolean = this == null || this.trim().isEmpty()
}
