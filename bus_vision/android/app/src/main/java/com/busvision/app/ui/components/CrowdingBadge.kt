package com.busvision.app.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.busvision.app.R
import com.busvision.app.ui.theme.BusVisionTheme
import com.busvision.app.ui.theme.CrowdingAmber
import com.busvision.app.ui.theme.CrowdingGreen
import com.busvision.app.ui.theme.CrowdingRed

@Composable
fun CrowdingBadge(
    freePlaces: Int,
    modifier: Modifier = Modifier
) {
    val (color, icon, textRes) = when {
        freePlaces >= 25 -> Triple(CrowdingGreen, "🟢", R.string.crowding_low)
        freePlaces >= 10 -> Triple(CrowdingAmber, "🟠", R.string.crowding_medium)
        else -> Triple(CrowdingRed, "🔴", R.string.crowding_high)
    }

    val labelText = "${stringResource(textRes)} (~$freePlaces ${stringResource(R.string.free_places)})"

    Row(
        modifier = modifier
            .semantics { contentDescription = labelText }
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$icon $labelText",
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Preview(name = "Crowding Low", showBackground = true)
@Preview(name = "Crowding High Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun CrowdingBadgePreview() {
    BusVisionTheme {
        CrowdingBadge(freePlaces = 30)
    }
}
