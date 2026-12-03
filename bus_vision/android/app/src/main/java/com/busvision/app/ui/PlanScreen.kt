package com.busvision.app.ui

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.busvision.app.R
import com.busvision.app.data.Stop
import com.busvision.app.notify.TripNotifier
import com.busvision.app.ui.components.EmptyStateCard
import com.busvision.app.ui.components.ErrorStateCard
import com.busvision.app.ui.components.RouteCardSkeleton
import com.busvision.app.ui.components.RouteOptionCard
import com.busvision.app.ui.theme.BusVisionTheme

@Composable
private fun StopPicker(
    label: String,
    stops: List<Stop>,
    value: String?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    val selectedStop = stops.find { it.id == value }
    val displayText = selectedStop?.let { "${it.id} (${it.nameHy})" } ?: label

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .semantics { contentDescription = "$label picker: current selection $displayText" },
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                text = displayText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            stops.forEach { s ->
                DropdownMenuItem(
                    text = { Text("${s.id} · ${s.nameHy}") },
                    onClick = {
                        onPick(s.id)
                        open = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(vm: BusViewModel, onShowOnMap: () -> Unit) {
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val uiState = vm.uiState

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = { vm.refreshData() },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.tab_plan),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Origin / Destination Stop Pickers with Swap Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StopPicker(
                    label = stringResource(R.string.from_hint),
                    stops = uiState.stops,
                    value = uiState.originStopId,
                    onPick = { vm.setOriginStop(it) },
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        vm.swapStops()
                    },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "Swap origin and destination stops" }
                ) {
                    Text("↔️", style = MaterialTheme.typography.titleLarge)
                }
                StopPicker(
                    label = stringResource(R.string.to_hint),
                    stops = uiState.stops,
                    value = uiState.destStopId,
                    onPick = { vm.setDestStop(it) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Find Routes Button
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.findRoutes()
                },
                enabled = !uiState.originStopId.isNull_or_blank() &&
                        !uiState.destStopId.isNull_or_blank() &&
                        uiState.originStopId != uiState.destStopId &&
                        !uiState.loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = if (uiState.loading) stringResource(R.string.searching) else stringResource(R.string.find_routes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Error Display with Retry Button
            uiState.error?.let { err ->
                ErrorStateCard(message = err, onRetry = { vm.refreshData() })
            }

            // Skeleton Shimmer Loading during search
            if (uiState.loading) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    RouteCardSkeleton()
                    RouteCardSkeleton()
                }
            } else if (uiState.options.isEmpty() && uiState.error == null && uiState.originStopId != null) {
                EmptyStateCard(message = stringResource(R.string.no_routes_found))
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(uiState.options, key = { it.name + it.totalMin }) { opt ->
                        RouteOptionCard(
                            opt = opt,
                            isSelected = uiState.selectedOption == opt,
                            onSelect = {
                                vm.selectOption(opt)
                            },
                            onShowOnMap = {
                                vm.selectOption(opt)
                                onShowOnMap()
                            },
                            onStartTrip = {
                                vm.startTrip(opt)
                                val enabled = TripNotifier.start(ctx, opt.notifications)
                                val msg = if (enabled) "Trip started!" else "Trip started! Enable notification permissions."
                                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun String?.isNull_or_blank(): Boolean = this == null || this.trim().isEmpty()
