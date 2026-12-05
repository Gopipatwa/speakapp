package com.speakpractice.feature.stats.charts

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.speakpractice.feature.stats.R
import kotlin.math.max

/*
 * Small single-series charts drawn with Canvas. Rules followed (see the dataviz guidance in docs):
 * one hue (the theme's primary) for the data, recessive grid and axis text in neutral inks,
 * thin marks (2dp lines, 8dp markers with a surface ring, 4dp rounded bar tops anchored to the
 * baseline), selective labels only (the selected value, axis ends), tap or drag to read any
 * value, and every chart can be switched to a plain table.
 */

/** A card holding one chart, with a title, a one-line takeaway and a chart/table switch. */
@Composable
fun ChartCard(
    title: String,
    takeaway: String?,
    table: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
    chart: @Composable () -> Unit,
) {
    var showTable by rememberSaveable(title) { mutableStateOf(false) }
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (takeaway !=
                        null
                    ) {
                        Text(takeaway, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (table.isNotEmpty()) {
                    TextButton(onClick = { showTable = !showTable }) {
                        Text(stringResource(if (showTable) R.string.stats_show_chart else R.string.stats_show_table))
                    }
                }
            }
            AnimatedContent(showTable, label = "chart-or-table") { asTable ->
                if (asTable) DataTable(table) else chart()
            }
            footer?.invoke()
        }
    }
}

@Composable
private fun DataTable(rows: List<Pair<String, String>>) {
    Column(Modifier.fillMaxWidth()) {
        rows.forEachIndexed { i, (k, v) ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(v, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * Vertical bars, one per label. [selectedByDefault] is shown in the readout until the user taps
 * another bar. Values are drawn from a zero baseline.
 */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    readout: (index: Int) -> String,
    description: String,
    modifier: Modifier = Modifier,
    selectedByDefault: Int = values.lastIndex,
) {
    var selected by remember(values) { mutableStateOf(selectedByDefault) }
    val primary = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val maxValue = max(values.maxOrNull() ?: 0f, 1f)
    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Readout(if (selected in values.indices) readout(selected) else "")
        Canvas(
            Modifier.fillMaxWidth().height(140.dp).pointerInput(values) {
                detectTapGestures { pos -> selected = (pos.x / (size.width / values.size)).toInt().coerceIn(0, values.lastIndex) }
            },
        ) {
            val slot = size.width / values.size
            val barWidth = minOf(slot * 0.6f, 28.dp.toPx())
            val radius = 4.dp.toPx()
            // Recessive grid: baseline plus a half-way line.
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            drawLine(grid, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
            values.forEachIndexed { i, v ->
                if (v <= 0f) return@forEachIndexed
                val h = (v / maxValue) * (size.height - radius)
                val left = slot * i + (slot - barWidth) / 2
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = left,
                            top = size.height - h,
                            right = left + barWidth,
                            bottom = size.height,
                            topLeftCornerRadius = CornerRadius(radius),
                            topRightCornerRadius = CornerRadius(radius),
                            bottomLeftCornerRadius = CornerRadius.Zero,
                            bottomRightCornerRadius = CornerRadius.Zero,
                        ),
                    )
                }
                drawPath(path, if (i == selected) primary else primary.copy(alpha = 0.55f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            labels.forEachIndexed { i, l ->
                Text(
                    l,
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * A trend line over sessions, oldest on the left. [band] shades a neutral "good range" behind the
 * line (for example comfortable speaking pace) and is named in [bandLabel] under the chart.
 */
@Composable
fun LineChart(
    values: List<Float>,
    readout: (index: Int) -> String,
    axisText: (Float) -> String,
    startLabel: String,
    endLabel: String,
    description: String,
    modifier: Modifier = Modifier,
    band: ClosedFloatingPointRange<Float>? = null,
    bandLabel: String? = null,
    floor: Float? = null,
) {
    var selected by remember(values) { mutableStateOf(values.lastIndex) }
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val grid = MaterialTheme.colorScheme.outlineVariant
    val bandColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = axisColor)
    val measurer = rememberTextMeasurer()

    val dataMin = values.minOrNull() ?: 0f
    val dataMax = values.maxOrNull() ?: 1f
    val lo0 = minOf(dataMin, band?.start ?: dataMin)
    val hi0 = maxOf(dataMax, band?.endInclusive ?: dataMax)
    val pad = max((hi0 - lo0) * 0.1f, 1f)
    val lo = floor?.let { maxOf(it, lo0 - pad) } ?: (lo0 - pad)
    val hi = hi0 + pad

    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Readout(if (selected in values.indices) readout(selected) else "")
        Canvas(
            Modifier.fillMaxWidth().height(150.dp)
                .pointerInput(values) {
                    detectTapGestures { pos -> selected = nearest(pos.x, (32 + 6).dp.toPx(), size.width - 6.dp.toPx(), values.size) }
                }
                .pointerInput(values) {
                    detectHorizontalDragGestures { change, _ ->
                        selected =
                            nearest(change.position.x, (32 + 6).dp.toPx(), size.width - 6.dp.toPx(), values.size)
                    }
                },
        ) {
            val axisWidth = 32.dp.toPx()
            val plotLeft = axisWidth
            val plotWidth = size.width - axisWidth
            val inset = 6.dp.toPx()
            fun y(v: Float) = inset + (1 - (v - lo) / (hi - lo)) * (size.height - 2 * inset)
            fun x(i: Int) = if (values.size ==
                1
            ) {
                plotLeft + plotWidth / 2
            } else {
                plotLeft + inset + i * (plotWidth - 2 * inset) / (values.size - 1)
            }

            band?.let { b ->
                drawRect(bandColor, Offset(plotLeft, y(b.endInclusive)), Size(plotWidth, y(b.start) - y(b.endInclusive)))
            }
            // Axis ends only: top and bottom values, in neutral text.
            listOf(hi - pad, lo + if (floor != null && lo == floor) 0f else pad).distinct().forEach { v ->
                drawLine(grid, Offset(plotLeft, y(v)), Offset(size.width, y(v)), 1.dp.toPx())
                val text = measurer.measure(axisText(v), axisStyle)
                drawText(text, topLeft = Offset(0f, y(v) - text.size.height / 2f))
            }
            if (values.size > 1) {
                val path = Path().apply {
                    values.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) }
                }
                drawPath(path, primary, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (selected in values.indices) {
                drawLine(grid, Offset(x(selected), 0f), Offset(x(selected), size.height), 1.dp.toPx())
            }
            // Markers only where they help: the selected point and the latest one.
            setOf(values.lastIndex, selected).filter { it in values.indices }.forEach { i ->
                val c = Offset(x(i), y(values[i]))
                drawCircle(surface, radius = 6.dp.toPx(), center = c)
                drawCircle(primary, radius = 4.dp.toPx(), center = c)
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 32.dp, top = 4.dp)) {
            Text(startLabel, style = MaterialTheme.typography.labelSmall, color = axisColor)
            Spacer(Modifier.weight(1f))
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = axisColor)
        }
        if (band != null && bandLabel != null) {
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(bandColor, RoundedCornerShape(2.dp)))
                Spacer(Modifier.width(6.dp))
                Text(bandLabel, style = MaterialTheme.typography.labelSmall, color = axisColor)
            }
        }
    }
}

/** Index of the point closest to [x], for points spread evenly from [left] to [right]. */
private fun nearest(x: Float, left: Float, right: Float, count: Int): Int {
    if (count <= 1) return 0
    val step = (right - left) / (count - 1)
    return ((x - left) / step).let { kotlin.math.round(it).toInt() }.coerceIn(0, count - 1)
}

/** Horizontal bars for a ranked list, with the value written beside each bar. */
@Composable
fun RankedBars(items: List<Pair<String, Int>>, valueText: (Int) -> String, modifier: Modifier = Modifier) {
    val maxValue = max(items.maxOfOrNull { it.second } ?: 1, 1)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (label, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    Modifier.width(112.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(Modifier.weight(1f).heightIn(min = 12.dp)) {
                    Box(
                        Modifier.fillMaxWidth(value / maxValue.toFloat()).height(12.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(valueText(value), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun Readout(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp).heightIn(min = 20.dp))
}
