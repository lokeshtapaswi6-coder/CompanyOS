package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Cyan500
import com.example.ui.theme.Emerald500
import com.example.ui.theme.LocalCompanyOsDarkMode
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue500
import com.example.ui.theme.RoyalBlue700
import com.example.ui.theme.SkyBlue400
import com.example.ui.theme.Violet500

/**
 * Full-bleed royal-blue glassmorphic hero banner modeled on the user's reference theme.
 * Loads local generated skyline / wave artwork asynchronously via Coil.
 */
@Composable
fun HeroBannerCard(
    title: String,
    subtitle: String,
    @DrawableRes imageRes: Int,
    badgeLabel: String? = null,
    secondaryPill: String? = null,
    leadingIcon: ImageVector? = null,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp),
        shape = RoundedCornerShape(20.dp),
        color = RoyalBlue700,
        shadowElevation = 4.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle legibility scrim from rich royal blue left to transparent right
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                RoyalBlue700.copy(alpha = 0.86f),
                                RoyalBlue500.copy(alpha = 0.56f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (leadingIcon != null) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PureWhite.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(leadingIcon, contentDescription = null, tint = PureWhite, modifier = Modifier.size(24.dp))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!badgeLabel.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PureWhite.copy(alpha = 0.22f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = PureWhite,
                                    maxLines = 1
                                )
                            }
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.90f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!secondaryPill.isNullOrBlank()) {
                            Text(
                                text = secondaryPill,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = SkyBlue400.copy(alpha = 0.95f)
                            )
                        }
                    }
                }
                if (trailingContent != null) {
                    Spacer(Modifier.width(10.dp))
                    trailingContent()
                }
            }
        }
    }
}

/**
 * Crisp mini sparkline drawn with Jetpack Compose Canvas from live metric series.
 */
@Composable
fun MiniSparkline(
    points: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val safePoints = if (points.size >= 2) points else listOf(0f, 0.2f, 0.15f, 0.3f)
    Canvas(modifier = modifier) {
        val minVal = safePoints.minOrNull() ?: 0f
        val maxVal = safePoints.maxOrNull() ?: 1f
        val span = (maxVal - minVal).takeIf { it > 0.0001f } ?: 1f
        val stepX = size.width / (safePoints.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        safePoints.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value - minVal) / span
            val y = size.height - (normalized * (size.height * 0.78f)) - (size.height * 0.10f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.26f), lineColor.copy(alpha = 0.02f))
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

data class DonutSegment(
    val label: String,
    val valueText: String,
    val amount: Float,
    val color: Color
)

/**
 * Circular ring chart matching the user's Inventory Overview & Financial Summary cards.
 */
@Composable
fun DonutRingCard(
    title: String,
    centerHeadline: String,
    centerSublabel: String,
    segments: List<DonutSegment>,
    modifier: Modifier = Modifier
) {
    val isDark = LocalCompanyOsDarkMode.current
    val total = segments.sumOf { it.amount.toDouble() }.toFloat().coerceAtLeast(0f)

    CompanyCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                        val trackColor = if (isDark) Color(0xFF1F3666) else Color(0xFFE6EEF9)
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke,
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height)
                        )
                        if (total > 0f) {
                            var start = -90f
                            segments.filter { it.amount > 0f }.forEach { seg ->
                                val sweep = (seg.amount / total) * 360f
                                drawArc(
                                    color = seg.color,
                                    startAngle = start,
                                    sweepAngle = sweep.coerceAtLeast(4f),
                                    useCenter = false,
                                    style = stroke,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width, size.height)
                                )
                                start += sweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = centerHeadline,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = centerSublabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    segments.forEach { seg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(seg.color))
                                Text(seg.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                seg.valueText,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dual-series cash flow / revenue-vs-expense line & gradient area chart drawn from live Firestore data.
 */
@Composable
fun CashFlowTrendCard(
    title: String,
    primaryLabel: String,
    secondaryLabel: String,
    primarySeries: List<Float>,
    secondarySeries: List<Float>,
    labels: List<String>,
    primaryColor: Color = RoyalBlue500,
    secondaryColor: Color = Violet500,
    modifier: Modifier = Modifier
) {
    val isDark = LocalCompanyOsDarkMode.current
    val gridColor = if (isDark) Color(0xFF20386B) else Color(0xFFE6EEF9)

    CompanyCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(primaryColor, primaryLabel)
                    LegendDot(secondaryColor, secondaryLabel)
                }
            }
            val safeA = if (primarySeries.size >= 2) primarySeries else listOf(0f, 0f, 0f, 0f, 0f)
            val safeB = if (secondarySeries.size >= 2) secondarySeries else listOf(0f, 0f, 0f, 0f, 0f)
            val maxVal = (safeA + safeB).maxOrNull()?.takeIf { it > 0f } ?: 1f

            Canvas(modifier = Modifier.fillMaxWidth().height(132.dp)) {
                val h = size.height
                val w = size.width
                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }

                fun drawSeries(values: List<Float>, color: Color, fill: Boolean) {
                    val stepX = w / (values.size - 1).coerceAtLeast(1)
                    val line = Path()
                    val area = Path()
                    values.forEachIndexed { i, v ->
                        val x = i * stepX
                        val y = h - ((v / maxVal) * h * 0.84f) - h * 0.08f
                        if (i == 0) {
                            line.moveTo(x, y)
                            area.moveTo(x, h)
                            area.lineTo(x, y)
                        } else {
                            line.lineTo(x, y)
                            area.lineTo(x, y)
                        }
                    }
                    area.lineTo(w, h)
                    area.close()
                    if (fill) {
                        drawPath(
                            area,
                            Brush.verticalGradient(listOf(color.copy(alpha = 0.24f), color.copy(alpha = 0.01f)))
                        )
                    }
                    drawPath(line, color, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    values.forEachIndexed { i, v ->
                        val x = i * stepX
                        val y = h - ((v / maxVal) * h * 0.84f) - h * 0.08f
                        drawCircle(PureWhite, radius = 4.dp.toPx(), center = Offset(x, y))
                        drawCircle(color, radius = 2.5.dp.toPx(), center = Offset(x, y))
                    }
                }

                drawSeries(safeB, secondaryColor, fill = true)
                drawSeries(safeA, primaryColor, fill = true)
            }
            if (labels.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    labels.forEach { lbl ->
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Pastel square Quick Action tile matching the user's colorful Quick Actions grid.
 */
@Composable
fun PastelActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDark = LocalCompanyOsDarkMode.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) tint.copy(alpha = 0.16f) else surfaceColor,
        border = BorderStroke(1.dp, tint.copy(alpha = if (isDark) 0.35f else 0.18f)),
        modifier = modifier.height(74.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(tint.copy(alpha = if (isDark) 0.30f else 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = if (isDark) PureWhite else tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Vibrant progress bar row for Top Selling Products / Category Breakdown cards.
 */
@Composable
fun MetricProgressRow(
    title: String,
    valueText: String,
    fraction: Float,
    color: Color = Emerald500
) {
    val isDark = LocalCompanyOsDarkMode.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                valueText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (isDark) Color(0xFF1F3666) else Color(0xFFE7EFFA))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Brush.horizontalGradient(listOf(color, Cyan500)))
            )
        }
    }
}
