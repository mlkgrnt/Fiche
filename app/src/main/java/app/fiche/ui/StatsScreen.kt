package app.fiche.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fiche.data.DayActivity
import app.fiche.data.ForecastDay
import app.fiche.data.StudyStats

/**
 * 统计 tab: what was learned / reviewed today, how many reviews FSRS-6 has scheduled for the
 * next days, and a daily new-vs-review curve. All numbers come from local `revlogs` and card due
 * dates, aggregated off the main thread by `StudyStatsCalculator`.
 */
@Composable
fun StatsScreen(controller: FicheController) {
    val colors = MaterialTheme.colorScheme
    val ui = controller.stats
    val stats = ui.stats

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "统计",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
            )
        }
        Spacer(Modifier.height(6.dp))
        when {
            stats == null && ui.loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }

            stats == null -> Box(
                Modifier.fillMaxWidth().weight(1f).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("读不到统计", style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = ui.error ?: "未知错误",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { controller.refreshStats() }, shape = RoundedCornerShape(14.dp)) { Text("重试") }
                }
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { StatsSectionLabel("今日") }
                item { TodayCard(stats) }
                item { StatsSectionLabel("未来复习预测") }
                item { ForecastCard(stats) }
                item { StatsSectionLabel("学习曲线") }
                item { HistoryCard(stats) }
                item {
                    Text(
                        text = "统计只根据本机的复习记录与 FSRS-6 排程时间在本机计算，不会上传任何数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.outline,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayCard(stats: StudyStats) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                BigStat("新学", stats.todayNew, "词", Modifier.weight(1f))
                BigStat("复习", stats.todayReviewed, "词", Modifier.weight(1f))
                BigStat("连续", stats.streakDays, "天", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "今日评分 ${stats.todayReps} 次 · 现在待复习 ${stats.dueNow} 张 · 待学新卡 ${stats.newAvailable} 张",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "累计已学 ${stats.totalLearned} 词 · 累计评分 ${stats.totalReviews} 次",
                style = MaterialTheme.typography.bodySmall,
                color = colors.outline,
            )
        }
    }
}

@Composable
private fun BigStat(label: String, value: Int, unit: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun ForecastCard(stats: StudyStats) {
    val colors = MaterialTheme.colorScheme
    var range by remember { mutableStateOf(7) }
    val days = stats.forecast.take(range)
    val total = days.sumOf { it.count }
    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "未来 $range 天",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "预计复习 $total 张",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in listOf(7, 14, 30)) {
                    FilterChip(
                        selected = range == option,
                        onClick = { range = option },
                        label = { Text("$option 天") },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            ForecastBars(days, showValues = range <= 14)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("今天", style = MaterialTheme.typography.bodySmall, color = colors.outline)
                Spacer(Modifier.weight(1f))
                Text("+${range - 1} 天", style = MaterialTheme.typography.bodySmall, color = colors.outline)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "按已学卡片的下次到期时间统计，已经过期的算在今天；待学新卡（${stats.newAvailable} 张）开始学习后才会进入预测。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.outline,
            )
        }
    }
}

@Composable
private fun ForecastBars(days: List<ForecastDay>, showValues: Boolean) {
    val colors = MaterialTheme.colorScheme
    val max = (days.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val barArea = 108.dp
    Row(
        modifier = Modifier.fillMaxWidth().height(146.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(if (showValues) 4.dp else 2.dp),
    ) {
        days.forEachIndexed { index, day ->
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                if (showValues) {
                    Text(
                        text = day.count.toString(),
                        fontSize = 10.sp,
                        color = if (day.count > 0) colors.onSurfaceVariant else colors.outline,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                val barHeight = if (day.count == 0) 3.dp else (barArea * (day.count.toFloat() / max)).coerceAtLeast(6.dp)
                val barColor = when {
                    day.count == 0 -> colors.outlineVariant
                    index == 0 -> colors.primary
                    else -> colors.primary.copy(alpha = 0.42f)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(barColor),
                )
            }
        }
    }
}

@Composable
private fun HistoryCard(stats: StudyStats) {
    val colors = MaterialTheme.colorScheme
    var range by remember { mutableStateOf(30) }
    val days = stats.activity.takeLast(range)
    val newTotal = days.sumOf { it.newLearned }
    val reviewTotal = days.sumOf { it.reviewed }
    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "近 $range 天",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "新学 $newTotal · 复习 $reviewTotal",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in listOf(7, 14, 30)) {
                    FilterChip(
                        selected = range == option,
                        onClick = { range = option },
                        label = { Text("$option 天") },
                    )
                }
            }
            if (stats.totalReviews == 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "还没有复习记录。去卡组学几张，曲线就会在这里长出来。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendDot(colors.primary, "新学")
                    LegendDot(colors.tertiary, "复习")
                    Spacer(Modifier.weight(1f))
                    val peak = days.maxOfOrNull { maxOf(it.newLearned, it.reviewed) } ?: 0
                    Text("单日最高 $peak 词", style = MaterialTheme.typography.bodySmall, color = colors.outline)
                }
                Spacer(Modifier.height(6.dp))
                HistoryChart(days)
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("-${range - 1} 天", style = MaterialTheme.typography.bodySmall, color = colors.outline)
                    Spacer(Modifier.weight(1f))
                    Text("今天", style = MaterialTheme.typography.bodySmall, color = colors.outline)
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HistoryChart(days: List<DayActivity>) {
    val colors = MaterialTheme.colorScheme
    val newColor = colors.primary
    val reviewColor = colors.tertiary
    val gridColor = colors.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        if (days.isEmpty()) return@Canvas
        val maxValue = days.maxOf { maxOf(it.newLearned, it.reviewed) }.coerceAtLeast(1)
        val top = 10.dp.toPx()
        val bottom = size.height - 4.dp.toPx()
        val usable = bottom - top
        fun y(value: Int): Float = bottom - usable * value / maxValue
        fun x(index: Int): Float = if (days.size == 1) size.width / 2f else size.width * index / (days.size - 1)

        // Three faint reference lines: last, halfway, top of the scale.
        for (i in 0..2) {
            val gy = top + usable * i / 2f
            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
        }

        fun drawSeries(values: List<Int>, color: Color) {
            val path = Path()
            values.forEachIndexed { i, value ->
                val px = x(i)
                val py = y(value)
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            values.forEachIndexed { i, value ->
                if (value > 0 || days.size <= 14) {
                    drawCircle(color, radius = (if (days.size <= 14) 2.5.dp else 2.dp).toPx(), center = Offset(x(i), y(value)))
                }
            }
        }

        drawSeries(days.map { it.newLearned }, newColor)
        drawSeries(days.map { it.reviewed }, reviewColor)
    }
}

@Composable
private fun StatsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
    )
}
