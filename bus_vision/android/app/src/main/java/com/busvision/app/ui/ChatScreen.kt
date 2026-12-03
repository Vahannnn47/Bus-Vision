package com.busvision.app.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.busvision.app.R
import com.busvision.app.ui.components.RouteOptionCard
import com.busvision.app.ui.theme.BusVisionTheme

@Composable
fun ChatScreen(vm: BusViewModel, onOpenPlan: () -> Unit) {
    val uiState = vm.uiState
    val haptics = LocalHapticFeedback.current
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val suggestions = listOf(
        stringResource(R.string.fastest),
        stringResource(R.string.least_crowded),
        "Davtashen to Zeytun",
        "Կոմիտասից Օպերա",
        "Komitas to Republic Square"
    )

    LaunchedEffect(vm.messages.size, uiState.loading) {
        val total = vm.messages.size + if (uiState.loading) 1 else 0
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.chat_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Chat Conversation List
        LazyColumn(
            modifier = Modifier.weight(1f),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(vm.messages) { m ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (m.fromUser) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .semantics { contentDescription = if (m.fromUser) "Your message: ${m.text}" else "Assistant response: ${m.text}" }
                    ) {
                        Text(
                            text = m.text,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (m.fromUser) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Inline Route Cards when returned by Assistant
            if (uiState.options.isNotEmpty()) {
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.route_options),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        uiState.options.take(2).forEach { opt ->
                            RouteOptionCard(
                                opt = opt,
                                isSelected = uiState.selectedOption == opt,
                                onSelect = { vm.selectOption(opt) },
                                onShowOnMap = onOpenPlan,
                                onStartTrip = {
                                    vm.startTrip(opt)
                                    onOpenPlan()
                                }
                            )
                        }
                    }
                }
            }

            // Animated Typing Indicator
            if (uiState.loading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.thinking),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Reply Suggestion Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestions.forEach { suggestion ->
                InputChip(
                    selected = false,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        vm.sendChat(suggestion)
                    },
                    label = { Text(suggestion, fontWeight = FontWeight.Medium) },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                )
            }
        }

        if (uiState.options.isNotEmpty()) {
            Button(
                onClick = onOpenPlan,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = "${stringResource(R.string.open_options)} (${uiState.options.size})",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Input Field + Send Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics { contentDescription = "Chat message input text" },
                placeholder = { Text(stringResource(R.string.chat_placeholder)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.sendChat(input)
                    input = ""
                },
                enabled = !uiState.loading && input.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(text = stringResource(R.string.send), fontWeight = FontWeight.Bold)
            }
        }
    }
}
