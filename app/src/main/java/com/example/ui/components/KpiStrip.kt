package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.BoardFilter
import com.example.ui.CuraKpi
import com.example.ui.theme.GlassDivider
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.UrgentRed

@Composable
fun KpiStrip(
    kpi: CuraKpi,
    selectedFilter: BoardFilter,
    onFilterClick: (BoardFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .liquidGlass(shape = RoundedCornerShape(22.dp), highOpacity = true, elevation = 10.dp)
    ) {
        KpiSegment(
            label = "Orders",
            value = kpi.activeOrders,
            dotColor = null,
            selected = selectedFilter == BoardFilter.ORDERS,
            tag = "kpi_orders",
            onClick = {
                onFilterClick(if (selectedFilter == BoardFilter.ORDERS) BoardFilter.ALL else BoardFilter.ORDERS)
            },
            modifier = Modifier.weight(1f)
        )
        GlassVerticalRule()
        KpiSegment(
            label = "Blockers",
            value = kpi.openBlockers,
            dotColor = null,
            selected = selectedFilter == BoardFilter.BLOCKERS,
            tag = "kpi_blockers",
            onClick = {
                onFilterClick(if (selectedFilter == BoardFilter.BLOCKERS) BoardFilter.ALL else BoardFilter.BLOCKERS)
            },
            modifier = Modifier.weight(1f)
        )
        GlassVerticalRule()
        KpiSegment(
            label = "Pending",
            value = kpi.pendingConfirm,
            dotColor = if (kpi.pendingConfirm > 0) PendingAmber else null,
            selected = selectedFilter == BoardFilter.PENDING,
            tag = "kpi_pending",
            onClick = {
                onFilterClick(if (selectedFilter == BoardFilter.PENDING) BoardFilter.ALL else BoardFilter.PENDING)
            },
            modifier = Modifier.weight(1f)
        )
        GlassVerticalRule()
        KpiSegment(
            label = "At Risk",
            value = kpi.atRisk,
            dotColor = if (kpi.atRisk > 0) UrgentRed else null,
            selected = false,
            tag = "kpi_at_risk",
            onClick = { onFilterClick(BoardFilter.ALL) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GlassVerticalRule() {
    Box(
        modifier = Modifier
            .padding(vertical = 12.dp)
            .width(1.dp)
            .fillMaxHeight()
            .background(GlassDivider)
    )
}

@Composable
private fun KpiSegment(
    label: String,
    value: Int,
    dotColor: Color?,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(if (selected) Color.White.copy(alpha = 0.7f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
                fontWeight = FontWeight.SemiBold
            )
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
