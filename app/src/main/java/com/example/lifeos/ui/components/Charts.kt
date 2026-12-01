package com.example.lifeos.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lifeos.domain.BurnUp
import com.example.lifeos.domain.HeatCell
import com.example.lifeos.domain.MomentumDayPoint
import com.example.lifeos.domain.WEEKDAY_NAMES
import com.example.lifeos.domain.WeekStat
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.LocalReducedMotion
import com.example.lifeos.ui.theme.tabular
import kotlin.math.max
import kotlin.math.roundToInt

data class DonutSlice(
    val label: String,
    val value: Double,
    val color: Color? = null,
)

data class AreaSeries(
    val label: String,
    val points: List<Pair<String, Double>>,
    val color: Color,
    val dashed: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonutBreakdownChart(
    slices: List<DonutSlice>,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    valueFormatter: (Double) -> String = { it.roundToInt().toString() },
    testTag: String = "donut_chart",
) {
    val c = LocalLifeosColors.current
    val reducedMotion = LocalReducedMotion.current
    val nonZero = slices.filter { it.value > 0.0 }
    val total = nonZero.sumOf { it.value }
    var selectedIndex by remember(nonZero) { mutableIntStateOf(-1) }
    val sweepScale by animateFloatAsState(
        targetValue = if (nonZero.isEmpty()) 0f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 650),
        label = "donut_sweep",
    )
    val effectiveScale = if (reducedMotion) 1f else sweepScale

    if (nonZero.isEmpty() || total <= 0.0) {
        Column(
            modifier = modifier.fillMaxWidth().testTag(testTag),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(132.dp)) {
                    drawArc(
                        color = c.surface2,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Butt),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(centerTitle, style = MaterialTheme.typography.labelSmall, color = c.muted)
                    Text(centerValue, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily).tabular(), color = c.sub)
                }
            }
            MutedText("No breakdown data recorded yet.")
        }
        return
    }

    val resolvedColors = nonZero.mapIndexed { idx, slice ->
        slice.color ?: c.chartPalette[idx % c.chartPalette.size]
    }
    val inspected = selectedIndex.takeIf { it in nonZero.indices }?.let { idx -> nonZero[idx] }

    Column(
        modifier = modifier.fillMaxWidth().testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(136.dp)) {
                    val strokeW = 16.dp.toPx()
                    val inset = strokeW / 2f + 2.dp.toPx()
                    val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                    drawArc(
                        color = c.surface2,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW),
                    )
                    var startAngle = -90f
                    nonZero.forEachIndexed { idx, slice ->
                        val rawSweep = ((slice.value / total) * 360.0).toFloat() * effectiveScale
                        val gap = if (nonZero.size > 1) 2.2f else 0f
                        val drawSweep = (rawSweep - gap).coerceAtLeast(1.5f)
                        val isSelected = selectedIndex == idx
                        drawArc(
                            color = resolvedColors[idx],
                            startAngle = startAngle,
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = if (isSelected) strokeW + 3.dp.toPx() else strokeW,
                                cap = StrokeCap.Butt,
                            ),
                        )
                        startAngle += rawSweep
                    }
                }
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = (inspected?.label ?: centerTitle).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = inspected?.let { valueFormatter(it.value) } ?: centerValue,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                        ).tabular(),
                        color = c.text,
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                nonZero.take(5).forEachIndexed { idx, slice ->
                    val pct = ((slice.value / total) * 100.0).roundToInt()
                    val selected = selectedIndex == idx
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) c.surface2 else Color.Transparent)
                            .clickable { selectedIndex = if (selected) -1 else idx }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(resolvedColors[idx]),
                            )
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) c.text else c.sub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = if (selected) resolvedColors[idx] else c.muted,
                        )
                    }
                }
            }
        }
        if (nonZero.size > 5) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                nonZero.drop(5).forEachIndexed { offset, slice ->
                    val idx = offset + 5
                    val pct = ((slice.value / total) * 100.0).roundToInt()
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selectedIndex == idx) c.accentSoft else c.surface2,
                        border = BorderStroke(1.dp, c.line),
                        modifier = Modifier.clickable { selectedIndex = if (selectedIndex == idx) -1 else idx },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(resolvedColors[idx]))
                            Text("${slice.label} · $pct%", style = MaterialTheme.typography.labelSmall, color = c.sub)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AreaLineChart(
    series: List<AreaSeries>,
    modifier: Modifier = Modifier,
    valueFormatter: (Double) -> String = { it.roundToInt().toString() },
    testTag: String = "area_line_chart",
) {
    val c = LocalLifeosColors.current
    val nonEmpty = series.filter { it.points.isNotEmpty() }
    val primary = nonEmpty.firstOrNull()
    if (primary == null || primary.points.size < 2) {
        EmptyState("Chart unavailable", "Add more data points to render trajectory.")
        return
    }
    var selectedIdx by remember(primary.points) { mutableIntStateOf(primary.points.lastIndex) }
    val allValues = nonEmpty.flatMap { s -> s.points.map { it.second } }
    val minVal = (allValues.minOrNull() ?: 0.0).coerceAtMost(0.0)
    val maxVal = max(minVal + 1.0, allValues.maxOrNull() ?: 1.0)
    val span = (maxVal - minVal).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth().testTag(testTag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                nonEmpty.forEach { s -> LegendDot(s.color, s.label) }
            }
            Text(
                text = "Max ${valueFormatter(maxVal)}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = c.muted,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .padding(vertical = 4.dp),
        ) {
            val padX = 10.dp.toPx()
            val padY = 10.dp.toPx()
            val plotW = (size.width - padX * 2).coerceAtLeast(1f)
            val plotH = (size.height - padY * 2).coerceAtLeast(1f)

            listOf(0f, 0.5f, 1f).forEach { ratio ->
                val y = padY + plotH * ratio
                drawLine(
                    color = c.lineSubtle,
                    start = Offset(padX, y),
                    end = Offset(padX + plotW, y),
                    strokeWidth = 0.8.dp.toPx(),
                )
            }

            nonEmpty.forEach { s ->
                val n = s.points.size
                val coords = s.points.mapIndexed { idx, (_, v) ->
                    val x = if (n == 1) padX + plotW / 2f else padX + (idx.toFloat() / (n - 1).toFloat()) * plotW
                    val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
                    val y = padY + (1f - norm) * plotH
                    Offset(x, y)
                }
                if (!s.dashed && coords.size >= 2) {
                    val fillPath = Path().apply {
                        moveTo(coords.first().x, padY + plotH)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, padY + plotH)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(s.color.copy(alpha = 0.28f), s.color.copy(alpha = 0.02f)),
                            startY = padY,
                            endY = padY + plotH,
                        ),
                    )
                }
                val linePath = Path().apply {
                    coords.forEachIndexed { idx, o -> if (idx == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
                }
                drawPath(
                    path = linePath,
                    color = s.color,
                    style = Stroke(
                        width = if (s.dashed) 2.dp.toPx() else 2.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = if (s.dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null,
                    ),
                )
                coords.getOrNull(selectedIdx)?.let { sel ->
                    drawCircle(color = c.bg, radius = 5.dp.toPx(), center = sel)
                    drawCircle(color = s.color, radius = 3.5.dp.toPx(), center = sel)
                }
            }
        }

        // Scrubber chips for quick point inspection (max 8 labels evenly spaced)
        val count = primary.points.size
        val step = max(1, (count + 5) / 6)
        val indices = (0 until count step step).toMutableList()
        if (indices.lastOrNull() != count - 1) indices.add(count - 1)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            indices.forEach { idx ->
                val isSel = selectedIdx == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSel) c.accentSoft else c.surface2)
                        .clickable { selectedIdx = idx }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = primary.points[idx].first,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = if (isSel) c.accent else c.muted,
                        maxLines = 1,
                    )
                }
            }
        }
        val activeLabel = primary.points.getOrNull(selectedIdx)?.first ?: ""
        val details = nonEmpty.mapNotNull { s ->
            s.points.getOrNull(selectedIdx)?.let { "${s.label}: ${valueFormatter(it.second)}" }
        }.joinToString("  ·  ")
        Text(
            text = "$activeLabel — $details",
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = c.sub,
        )
    }
}

@Composable
fun BurnUpChart(burn: BurnUp, modifier: Modifier = Modifier) {
    val c = LocalLifeosColors.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(116.dp)
            .padding(vertical = 4.dp),
    ) {
        val w = size.width
        val h = size.height
        val pad = 8.dp.toPx()
        val plotW = (w - pad * 2).coerceAtLeast(1f)
        val plotH = (h - pad * 2).coerceAtLeast(1f)

        val endT = max(burn.end ?: (burn.start + 86_400_000L * 14), burn.actual.lastOrNull()?.t ?: (burn.start + 1L))
        val spanT = max(1L, endT - burn.start).toFloat()

        fun xFor(t: Long): Float = pad + ((t - burn.start).toFloat() / spanT).coerceIn(0f, 1f) * plotW
        fun yFor(v: Double): Float = pad + (1f - v.toFloat().coerceIn(0f, 1f)) * plotH

        drawLine(c.line, Offset(pad, pad + plotH), Offset(pad + plotW, pad + plotH), strokeWidth = 1.dp.toPx())
        drawLine(c.lineSubtle, Offset(pad, pad + plotH * 0.5f), Offset(pad + plotW, pad + plotH * 0.5f), strokeWidth = 0.8.dp.toPx())
        drawLine(c.line, Offset(pad, pad), Offset(pad + plotW, pad), strokeWidth = 0.8.dp.toPx())

        if (burn.planned.size >= 2) {
            val p0 = burn.planned.first()
            val p1 = burn.planned.last()
            drawLine(
                color = c.muted,
                start = Offset(xFor(p0.t), yFor(p0.v)),
                end = Offset(xFor(p1.t), yFor(p1.v)),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
        }

        if (burn.actual.size >= 2) {
            val path = Path()
            val area = Path()
            val first = burn.actual.first()
            area.moveTo(xFor(first.t), pad + plotH)
            burn.actual.forEachIndexed { idx, pt ->
                val x = xFor(pt.t)
                val y = yFor(pt.v)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                area.lineTo(x, y)
            }
            val last = burn.actual.last()
            area.lineTo(xFor(last.t), pad + plotH)
            area.close()
            drawPath(
                path = area,
                brush = Brush.verticalGradient(
                    colors = listOf(c.accent.copy(alpha = 0.24f), c.accent.copy(alpha = 0.01f)),
                    startY = pad,
                    endY = pad + plotH,
                ),
            )
            drawPath(
                path = path,
                color = c.accent,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
            drawCircle(
                color = c.accent,
                radius = 4.5.dp.toPx(),
                center = Offset(xFor(last.t), yFor(last.v)),
            )
        }
    }
}

@Composable
fun RadialScoreGauge(
    percent: Int,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    accentColor: Color? = null,
) {
    val c = LocalLifeosColors.current
    val reducedMotion = LocalReducedMotion.current
    val clamped = percent.coerceIn(0, 100)
    val targetSweep = (clamped / 100f) * 260f
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 700),
        label = "radial_sweep",
    )
    val sweepToDraw = if (reducedMotion) targetSweep else animatedSweep
    val ringColor = accentColor ?: c.accent

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeW = 9.dp.toPx()
            val inset = strokeW / 2f + 4.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            // Outer subtle telemetry halo
            drawArc(
                color = ringColor.copy(alpha = 0.14f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset - 3.dp.toPx(), inset - 3.dp.toPx()),
                size = Size(arcSize.width + 6.dp.toPx(), arcSize.height + 6.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
            )
            // Base recessed track
            drawArc(
                color = c.surface2,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
            if (sweepToDraw > 0.5f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(ringColor, c.secondary, ringColor),
                    ),
                    startAngle = 140f,
                    sweepAngle = sweepToDraw,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped%",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                ).tabular(),
                color = c.text,
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = ringColor,
            )
        }
    }
}

@Composable
fun MultiSeriesMomentumChart(
    points: List<MomentumDayPoint>,
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeosColors.current
    var selected by remember(points) { mutableStateOf<MomentumDayPoint?>(points.lastOrNull()) }

    if (points.isEmpty()) return
    val maxOutput = max(
        10f,
        points.maxOfOrNull { (it.focusMinutes / 10f) + it.habitCheckins * 2f + it.tasksDone * 2f } ?: 10f,
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(c.accent, "Focus & Wins")
            LegendDot(c.info, "Energy (1-5)")
            LegendDot(c.warn, "Sleep (hrs)")
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .padding(vertical = 4.dp),
        ) {
            val pad = 10.dp.toPx()
            val plotW = (size.width - pad * 2).coerceAtLeast(1f)
            val plotH = (size.height - pad * 2).coerceAtLeast(1f)
            val n = points.size
            val barSlot = plotW / n.toFloat()

            drawLine(c.line, Offset(pad, pad + plotH), Offset(pad + plotW, pad + plotH), 1.dp.toPx())
            drawLine(c.lineSubtle, Offset(pad, pad + plotH * 0.5f), Offset(pad + plotW, pad + plotH * 0.5f), 0.8.dp.toPx())

            points.forEachIndexed { idx, pt ->
                val score = (pt.focusMinutes / 10f) + pt.habitCheckins * 2f + pt.tasksDone * 2f
                val frac = (score / maxOutput).coerceIn(0f, 1f)
                val barH = frac * plotH
                val barW = (barSlot * 0.56f).coerceAtLeast(4f)
                val left = pad + idx * barSlot + (barSlot - barW) * 0.5f
                if (barH > 0f) {
                    drawRect(
                        color = c.accent.copy(alpha = if (selected?.dateKey == pt.dateKey) 0.88f else 0.50f),
                        topLeft = Offset(left, pad + plotH - barH),
                        size = Size(barW, barH),
                    )
                }
            }

            val energyPts = points.mapIndexedNotNull { idx, pt ->
                pt.energyAvg?.let { e ->
                    Offset(
                        x = pad + idx * barSlot + barSlot * 0.5f,
                        y = pad + (1f - (e.toFloat() / 5f).coerceIn(0f, 1f)) * plotH,
                    )
                }
            }
            if (energyPts.size >= 2) {
                val p = Path()
                energyPts.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
                drawPath(p, color = c.info, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            }
            energyPts.forEach { o -> drawCircle(color = c.info, radius = 3.dp.toPx(), center = o) }

            val sleepPts = points.mapIndexedNotNull { idx, pt ->
                pt.sleepAvg?.let { s ->
                    Offset(
                        x = pad + idx * barSlot + barSlot * 0.5f,
                        y = pad + (1f - (s.toFloat() / 10f).coerceIn(0f, 1f)) * plotH,
                    )
                }
            }
            if (sleepPts.size >= 2) {
                val p = Path()
                sleepPts.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
                drawPath(p, color = c.warn, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
            sleepPts.forEach { o -> drawCircle(color = c.warn, radius = 2.8.dp.toPx(), center = o) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            points.forEach { pt ->
                val isSel = selected?.dateKey == pt.dateKey
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSel) c.accentSoft else Color.Transparent)
                        .clickable { selected = pt }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = pt.dateKey.takeLast(2),
                        fontSize = 9.sp,
                        fontFamily = JetBrainsMonoFamily,
                        color = if (isSel) c.accent else c.muted,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }

        selected?.let { pt ->
            val energyTxt = pt.energyAvg?.let { " · Energy ${(it * 10).roundToInt() / 10.0}/5" } ?: ""
            val sleepTxt = pt.sleepAvg?.let { " · Sleep ${(it * 10).roundToInt() / 10.0}h" } ?: ""
            MutedText("${pt.dateKey}: ${pt.focusMinutes}m focus · ${pt.habitsDoneOrTasks()} wins$energyTxt$sleepTxt")
        }
    }
}

private fun MomentumDayPoint.habitsDoneOrTasks(): String = "$habitCheckins habits, $tasksDone tasks"

@Composable
private fun LegendDot(color: Color, label: String) {
    val c = LocalLifeosColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
        Text(text = label, fontSize = 11.sp, color = c.sub)
    }
}

@Composable
fun CategoryBreakdownBars(
    items: List<Pair<String, Double>>,
    valueFormatter: (Double) -> String = { it.roundToInt().toString() },
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeosColors.current
    val maxVal = max(1.0, items.maxOfOrNull { it.second } ?: 1.0)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { idx, (label, value) ->
            val frac = (value / maxVal).toFloat().coerceIn(0.04f, 1f)
            val barColor = c.chartPalette[idx % c.chartPalette.size]
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = c.text)
                    Text(
                        valueFormatter(value),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily).tabular(),
                        color = barColor,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(c.surface2),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(barColor),
                    )
                }
            }
        }
    }
}

@Composable
fun HabitHeatmap(
    grid: List<List<HeatCell>>,
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeosColors.current
    var selectedCell by remember { mutableStateOf<HeatCell?>(null) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            grid.forEach { column ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    column.forEach { cell ->
                        val cellColor = when {
                            cell.future -> c.bg
                            cell.level == 0 -> c.heat0
                            cell.level == 1 -> c.heat1
                            cell.level == 2 -> c.heat2
                            cell.level == 3 -> c.heat3
                            else -> c.heat4
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(cellColor)
                                .border(
                                    width = if (selectedCell?.key == cell.key) 1.5.dp else 0.5.dp,
                                    color = if (selectedCell?.key == cell.key) c.text else c.line,
                                    shape = RoundedCornerShape(3.dp),
                                )
                                .clickable(enabled = !cell.future) { selectedCell = cell }
                                .testTag("heat_cell_${cell.key}"),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selectedCell?.let { "${it.key}: ${it.count} habit check-in${if (it.count == 1) "" else "s"}" }
                    ?: "Tap a day square to inspect activity",
                style = MaterialTheme.typography.bodySmall,
                color = c.muted,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Less", fontSize = 10.sp, color = c.muted)
                listOf(c.heat0, c.heat1, c.heat2, c.heat3, c.heat4).forEach { col ->
                    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(col))
                }
                Text("More", fontSize = 10.sp, color = c.muted)
            }
        }
    }
}

@Composable
fun WeekdayBars(
    counts: List<Int>,
    bestIndex: Int?,
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeosColors.current
    val maxVal = max(1, counts.maxOrNull() ?: 1)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        WEEKDAY_NAMES.forEachIndexed { idx, label ->
            val count = counts.getOrElse(idx) { 0 }
            val frac = (count.toFloat() / maxVal).coerceIn(0.08f, 1f)
            val barColor = if (idx == bestIndex && count > 0) c.accent else c.accentDim
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = c.muted,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height((48 * frac).dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(if (count == 0) c.surface2 else barColor),
                )
                Spacer(Modifier.height(4.dp))
                Text(text = label, fontSize = 11.sp, color = if (idx == bestIndex) c.accent else c.sub)
            }
        }
    }
}

@Composable
fun WeeklyTrendChart(
    stats: List<WeekStat>,
    modifier: Modifier = Modifier,
) {
    val c = LocalLifeosColors.current
    val maxTotal = max(1, stats.maxOfOrNull { it.tasksCompleted + it.habitCheckins + it.goalCheckins } ?: 1)
    var selected by remember(stats) { mutableStateOf<WeekStat?>(stats.lastOrNull()) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(c.accent, "Habits")
            LegendDot(c.info, "Tasks")
            LegendDot(c.warn, "Check-ins")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            stats.forEach { st ->
                val total = st.tasksCompleted + st.habitCheckins + st.goalCheckins
                val isSel = selected?.weekStart == st.weekStart
                val maxBarDp = 64f
                val habitH = if (total == 0) 0f else (st.habitCheckins.toFloat() / maxTotal) * maxBarDp
                val taskH = if (total == 0) 0f else (st.tasksCompleted.toFloat() / maxTotal) * maxBarDp
                val goalH = if (total == 0) 0f else (st.goalCheckins.toFloat() / maxTotal) * maxBarDp

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { selected = st },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = total.toString(),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = if (isSel) c.accent else c.muted,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (total == 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(c.surface2),
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)),
                        ) {
                            if (goalH > 0f) Box(Modifier.fillMaxWidth().height(goalH.coerceAtLeast(3f).dp).background(c.warn))
                            if (taskH > 0f) Box(Modifier.fillMaxWidth().height(taskH.coerceAtLeast(3f).dp).background(c.info))
                            if (habitH > 0f) Box(Modifier.fillMaxWidth().height(habitH.coerceAtLeast(3f).dp).background(c.accent))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = st.weekStart.takeLast(5),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = if (isSel) c.accent else c.muted,
                    )
                }
            }
        }
        selected?.let { st ->
            MutedText("Week of ${st.weekStart}: ${st.habitCheckins} habits · ${st.tasksCompleted} tasks · ${st.goalCheckins} goal check-ins")
        }
    }
}
