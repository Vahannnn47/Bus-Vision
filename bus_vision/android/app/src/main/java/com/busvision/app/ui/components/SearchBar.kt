package com.busvision.app.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.busvision.app.R
import com.busvision.app.ui.theme.BusVisionTheme

@Composable
fun SearchBarPill(
    query: String,
    currentLang: String,
    onLangChange: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var langMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Search destination field. Current language $currentLang" },
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "🔍",
                modifier = Modifier.padding(end = 10.dp),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = query.ifBlank { stringResource(R.string.search_hint) },
                style = MaterialTheme.typography.bodyLarge,
                color = if (query.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            // Language Switcher Chip
            Box {
                Surface(
                    onClick = { langMenuExpanded = true },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.semantics { contentDescription = "Language switcher" }
                ) {
                    Text(
                        text = currentLang.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                DropdownMenu(
                    expanded = langMenuExpanded,
                    onDismissRequest = { langMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("🇦🇲 Հայերեն (hy)") },
                        onClick = { onLangChange("hy"); langMenuExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text("🇬🇧 English (en)") },
                        onClick = { onLangChange("en"); langMenuExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text("🇷🇺 Русский (ru)") },
                        onClick = { onLangChange("ru"); langMenuExpanded = false }
                    )
                }
            }
        }
    }
}

@Preview(name = "SearchBar Light", showBackground = true)
@Preview(name = "SearchBar Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun SearchBarPillPreview() {
    BusVisionTheme {
        SearchBarPill(
            query = "",
            currentLang = "hy",
            onLangChange = {},
            onClick = {}
        )
    }
}
