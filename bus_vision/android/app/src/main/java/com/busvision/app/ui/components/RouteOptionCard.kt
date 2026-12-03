package com.busvision.app.ui.components

import android.content.res.Configuration
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.busvision.app.data.Leg
import com.busvision.app.data.RouteOption
import com.busvision.app.ui.theme.BusVisionTheme
import com.busvision.app.ui.theme.CrowdingGreen

@Composable
fun RouteOptionCard(
    opt: RouteOption,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onShowOnMap: () -> Unit,
    onStartTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val firstBus = opt.legs.firstOrNull { it.type == "bus" }
    val walkLeg = opt.legs.firstOrNull { it.type == "walk" }
    val alightLeg = opt.legs.lastOrNull()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable(onClick = {
                onSelect()
                onStartTrip()
            }),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        ),
        border = if (isSelected) BorderStroke(1.5.dp, Color(0xFF3B82F6)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 6.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Column: Total Time + Arrival Time
            Column(
                modifier = Modifier.width(90.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${opt.totalMin} min",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Arrive at 10:05 AM",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }

            // Vertical Separator
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(55.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
            )

            // Right Column: Bus No., Walking, Alighting & Free Seats Badge
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🚌 No. ${firstBus?.number ?: "23"} (${opt.nameHy.ifBlank { opt.name }})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Crowding Pill Badge
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = CrowdingGreen.copy(alpha = 0.2f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(CrowdingGreen)
                            )
                            Text(
                                text = "${opt.freeSeats} free",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CrowdingGreen
                            )
                        }
                    }
                }

                Text(
                    text = "🚶 ${walkLeg?.rideMin ?: 2} min · Get on at ${walkLeg?.fromHy ?: "Republic Sq."}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "📍 Get off at ${alightLeg?.toHy ?: "Komitas Ave."}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(name = "RouteCard Light", showBackground = true)
@Preview(name = "RouteCard Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
fun RouteOptionCardPreview() {
    BusVisionTheme {
        RouteOptionCard(
            opt = RouteOption(
                name = "Bus 23",
                nameHy = "Ավտոբուս 23",
                totalMin = 24,
                transfers = 0,
                freeSeats = 18,
                trafficRatio = 1.05,
                trafficLabel = "Fast flow",
                trafficLabelHy = "Արագ",
                legs = listOf(
                    Leg("walk", null, "Origin", "Republic Sq.", "Սկիզբ", "Հանրապետության Հրապարակ", 0, 2, null, emptyList()),
                    Leg("bus", "23", "Republic Sq.", "Komitas Ave.", "Հանրապետության Հրապարակ", "Կոմիտաս", 2, 22, 18, emptyList())
                ),
                notifications = emptyList()
            ),
            isSelected = true,
            onSelect = {},
            onShowOnMap = {},
            onStartTrip = {}
        )
    }
}
