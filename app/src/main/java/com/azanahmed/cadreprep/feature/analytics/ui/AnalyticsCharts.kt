package com.azanahmed.cadreprep.feature.analytics.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.feature.analytics.domain.DailyChartPoint
import kotlin.math.roundToInt

@Composable
fun DailyActivityBarChart(
    points: List<DailyChartPoint>,
    modifier: Modifier = Modifier,
) {
    val activeDays = points.count { it.answeredCount > 0 }
    val totalVolume = points.sumOf { it.answeredCount }
    val semantic = CadrePrepThemeTokens.semanticColors
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error.copy(alpha = 0.72f)
    val correctColor = semantic.success

    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (totalVolume == 0) {
                    "Daily question volume chart: no answers recorded in this period."
                } else {
                    "Daily question volume chart: $totalVolume questions answered across $activeDays active days."
                }
            }
            .testTag("analytics_volume_chart"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Daily Question Volume (PKT)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$totalVolume MCQs",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = primaryColor,
                )
            }

            if (points.isEmpty() || totalVolume == 0) {
                Text(
                    text = "Complete a practice drill, daily challenge, or mock exam to plot your daily question volume.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val maxCount = (points.maxOfOrNull { it.answeredCount } ?: 1).coerceAtLeast(1)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                ) {
                    val horizontalLines = 3
                    for (i in 0..horizontalLines) {
                        val y = size.height * (i.toFloat() / horizontalLines)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    val slotWidth = size.width / points.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.56f).coerceIn(8f, 36.dp.toPx())
                    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                    points.forEachIndexed { index, point ->
                        if (point.answeredCount > 0) {
                            val totalHeight = (point.answeredCount.toFloat() / maxCount) * (size.height - 8.dp.toPx())
                            val left = index * slotWidth + (slotWidth - barWidth) / 2f
                            val top = size.height - totalHeight

                            val wrongFraction = point.wrongCount.toFloat() / point.answeredCount
                            val wrongHeight = totalHeight * wrongFraction
                            val correctHeight = totalHeight - wrongHeight

                            if (wrongHeight > 0f) {
                                drawRoundRect(
                                    color = errorColor,
                                    topLeft = Offset(left, top),
                                    size = Size(barWidth, totalHeight),
                                    cornerRadius = corner,
                                )
                            }
                            if (correctHeight > 0f) {
                                drawRoundRect(
                                    color = correctColor,
                                    topLeft = Offset(left, size.height - correctHeight),
                                    size = Size(barWidth, correctHeight),
                                    cornerRadius = corner,
                                )
                            }
                        }
                    }
                }

                ChartAxisLabelRow(points = points)
                Text(
                    text = "Green: correct answers • Red: incorrect answers • Max day: $maxCount",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun AccuracyTrendLineChart(
    points: List<DailyChartPoint>,
    modifier: Modifier = Modifier,
) {
    val activePoints = points.filter { it.accuracyPercent != null }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val lineColor = MaterialTheme.colorScheme.secondary
    val dotFill = MaterialTheme.colorScheme.primary
    val thresholdColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (activePoints.isEmpty()) {
                    "Accuracy trend chart: no active days recorded."
                } else {
                    val latest = activePoints.last().accuracyPercent?.roundToInt() ?: 0
                    "Accuracy trend chart across ${activePoints.size} active days; latest day accuracy $latest percent."
                }
            }
            .testTag("analytics_accuracy_chart"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Accuracy Trend (0% - 100%)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                activePoints.lastOrNull()?.accuracyPercent?.let { latest ->
                    Text(
                        text = "Latest ${latest.roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = lineColor,
                    )
                }
            }

            if (activePoints.isEmpty()) {
                Text(
                    text = "Accuracy trend points appear once you complete at least one answered question.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                ) {
                    val topPad = 8.dp.toPx()
                    val usableHeight = size.height - topPad * 2f

                    // 0%, 50%, 100% gridlines
                    listOf(0f, 0.5f, 1f).forEach { pct ->
                        val y = topPad + usableHeight * (1f - pct)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    // 60% weak-topic reference line
                    val thresholdY = topPad + usableHeight * (1f - 0.60f)
                    drawLine(
                        color = thresholdColor,
                        start = Offset(0f, thresholdY),
                        end = Offset(size.width, thresholdY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                    )

                    val slotWidth = size.width / points.size.coerceAtLeast(1)
                    val coords = points.mapIndexedNotNull { idx, point ->
                        val acc = point.accuracyPercent ?: return@mapIndexedNotNull null
                        val x = idx * slotWidth + slotWidth / 2f
                        val y = topPad + usableHeight * (1f - (acc.toFloat() / 100f).coerceIn(0f, 1f))
                        Offset(x, y)
                    }

                    if (coords.size >= 2) {
                        val path = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            coords.drop(1).forEach { pt -> lineTo(pt.x, pt.y) }
                        }
                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    coords.forEach { pt ->
                        drawCircle(
                            color = dotFill,
                            radius = 4.dp.toPx(),
                            center = pt,
                        )
                    }
                }

                ChartAxisLabelRow(points = points)
                Text(
                    text = "Dashed line marks 60% benchmark • Only active days plotted",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ChartAxisLabelRow(points: List<DailyChartPoint>) {
    if (points.isEmpty()) return
    val labels = when {
        points.size <= 3 -> points.map { it.shortLabel }
        else -> listOf(
            points.first().shortLabel,
            points[points.size / 2].shortLabel,
            points.last().shortLabel,
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        labels.forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
