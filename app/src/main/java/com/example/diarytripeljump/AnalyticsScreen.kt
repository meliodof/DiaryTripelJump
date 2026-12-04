package com.example.diarytripeljump

import com.example.diarytripeljump.ui.components.ExpandableTextField
import com.example.diarytripeljump.ui.components.coachTarget
import com.example.diarytripeljump.ui.components.LocalConfirm
import com.example.diarytripeljump.data.HelpTopic
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.drawText
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.ui.text.rememberTextMeasurer
import com.example.diarytripeljump.ui.components.Camera3D
import com.example.diarytripeljump.ui.components.V3
import com.example.diarytripeljump.ui.components.box
import com.example.diarytripeljump.ui.components.drawFaces
import com.example.diarytripeljump.ui.components.floorQuad
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.diarytripeljump.data.datedAttempts
import com.example.diarytripeljump.data.Aggregation
import com.example.diarytripeljump.data.AnalyticsSeries
import com.example.diarytripeljump.data.ChartConfig
import com.example.diarytripeljump.data.ChartData
import com.example.diarytripeljump.data.ChartMode
import com.example.diarytripeljump.data.ChartPoint
import com.example.diarytripeljump.data.ChartRange
import com.example.diarytripeljump.data.LineStyle
import com.example.diarytripeljump.data.ChartKind
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.diarytripeljump.data.RunUpTarget
import com.example.diarytripeljump.data.RunUpScope
import androidx.compose.material.icons.filled.GpsFixed
import com.example.diarytripeljump.data.runUpShots
import androidx.compose.ui.geometry.Size
import com.example.diarytripeljump.data.RecordInsights
import com.example.diarytripeljump.data.RecordsEngine
import com.example.diarytripeljump.data.SeriesGroup
import com.example.diarytripeljump.data.SeriesStyle
import com.example.diarytripeljump.data.VisualizationConfig
import com.example.diarytripeljump.data.formatNumber
import com.example.diarytripeljump.ui.components.AppCard
import com.example.diarytripeljump.ui.components.pluralRu
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import com.example.diarytripeljump.ui.components.ChartWindow
import com.example.diarytripeljump.ui.components.pinchZoom
import com.example.diarytripeljump.ui.components.AppScreenScaffold
import com.example.diarytripeljump.ui.components.IconBadge
import com.example.diarytripeljump.ui.components.SegmentedControl
import com.example.diarytripeljump.ui.components.ToggleChip
import com.example.diarytripeljump.ui.components.screenContentPadding
import com.example.diarytripeljump.ui.theme.extraColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Цвета на выбор; по умолчанию показатель берёт цвет из темы приложения. */
private val SeriesColors = listOf(
    0xFF3B82F6, 0xFFF97316, 0xFF10B981, 0xFFE11D48, 0xFF8B5CF6, 0xFFEAB308,
    0xFF06B6D4, 0xFFEC4899, 0xFF84CC16, 0xFF64748B, 0xFFB45309, 0xFF14B8A6
).map { Color(it) }

/** Новый график без своего названия: при первом показателе получает его название. */
private const val DEFAULT_TITLE_PREFIX = "График"

private fun shortDate(millis: Long): String = SimpleDateFormat("d MMM yy", Locale("ru")).format(Date(millis))

/** Цвета темы по порядку показателя: так графики следуют выбранной расцветке. */
@Composable
private fun themeColors(): List<Color> {
    val cs = MaterialTheme.colorScheme
    return listOf(cs.primary, cs.secondary, cs.tertiary, MaterialTheme.extraColors.gold, cs.error)
}

private fun colorOf(style: SeriesStyle, index: Int, theme: List<Color>): Color =
    if (style.color == SeriesStyle.AUTO_COLOR) theme[index % theme.size] else Color(style.color)

/** Линия на графике: показатель, его оформление, готовые точки и цвет. */
private class Plot(val series: AnalyticsSeries, val style: SeriesStyle, val points: List<ChartPoint>, val color: Color)

/** Вкладка «Аналитика»: разделы модуля. Первый раздел — визуализация показателей. */
@Composable
fun AnalyticsScreen(
    viewModel: DiaryViewModel,
    onOpenProfile: () -> Unit,
    onOpenVisualization: () -> Unit,
    onOpenPeriodTotals: () -> Unit,
    onOpenPreparation: () -> Unit = {},
    onOpenAssistant: () -> Unit = {},
    onOpenRunUp: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val athleteProfile by viewModel.athleteProfile.collectAsState()
    val trainings by viewModel.allTrainingsWithExercises.collectAsState()
    val competitions by viewModel.allCompetitions.collectAsState()
    val now = remember { System.currentTimeMillis() }
    // кратко о разбеге на карточке раздела: последняя тренировка с отметками
    val lastRunUp = remember(trainings, competitions) { RunUpTarget.build(runUpShots(trainings, competitions), RunUpScope.Last, now) }
    val listState = rememberLazyListState()
    AppScreenScaffold(
        title = "Аналитика",
        avatarUri = athleteProfile?.avatarUriString,
        onOpenProfile = onOpenProfile,
        onHelp = rememberHelp(HelpTopic.ANALYTICS)
    ) { inner ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = screenContentPadding(inner),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "period_totals") {
                AppCard(onClick = onOpenPeriodTotals) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Default.EmojiEvents, tint = cs.primary, size = 48.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Итоги периода", style = MaterialTheme.typography.titleMedium)
                            Text("Текстовый отчёт за месяц или год", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
            item(key = "visualization") {
                AppCard(modifier = Modifier.coachTarget("analytics.visualization"), onClick = onOpenVisualization) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        IconBadge(icon = Icons.AutoMirrored.Filled.ShowChart, tint = cs.primary, size = 48.dp, iconSize = 26.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Визуализация", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text(
                                "Попытки, итоги тренировок и недель, вес и разбег на графиках со своими настройками",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item(key = "preparation") {
                val last = remember(competitions) { com.example.diarytripeljump.data.PrepAnalysis.starts(competitions, now).firstOrNull() }
                AppCard(modifier = Modifier.coachTarget("analytics.preparation"), onClick = onOpenPreparation) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        IconBadge(icon = Icons.Default.EmojiEvents, tint = cs.tertiary, size = 48.dp, iconSize = 26.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Подготовка к старту", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text(
                                last?.let { "Что было в подготовке к «${it.competition.name}» и чем она отличалась от подготовки к лучшему старту" }
                                    ?: "Нагрузка, разбег и показатели перед стартом; сравнение подготовок",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item(key = "runup") {
                AppCard(modifier = Modifier.coachTarget("analytics.runup"), onClick = onOpenRunUp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        IconBadge(icon = Icons.Default.GpsFixed, tint = MaterialTheme.extraColors.gold, size = 48.dp, iconSize = 26.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Попадания на разбеге", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text(
                                lastRunUp?.let { "Последняя тренировка: точно ${it.hits}, заступов ${it.fouls}, недоступов ${it.shorts}" }
                                    ?: "Где попытки с разбега легли относительно бруска",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item(key = "assistant") {
                AppCard(modifier = Modifier.coachTarget("analytics.assistant"), onClick = onOpenAssistant) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        IconBadge(icon = Icons.Default.Lightbulb, tint = cs.secondary, size = 48.dp, iconSize = 26.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Спросить дневник", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text(
                                "Итоги недели, рекорды, упражнение, нагрузка, заметки — ответ по вашим данным",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Визуализация: графики с одним показателем по умолчанию, у каждого свой масштаб и способ подсчёта. */
@Composable
fun VisualizationScreen(viewModel: DiaryViewModel, onBack: () -> Unit) {
    val confirm = LocalConfirm.current
    val allSeries by viewModel.analyticsSeries.collectAsState()
    val config by viewModel.visualization.collectAsState()
    val favoriteExercises by viewModel.favoriteExercises.collectAsState()
    // null — окно закрыто, NEW_CHART — новый график, иначе id графика, в который добавляется показатель
    var pickerFor by remember { mutableStateOf<Long?>(null) }
    var editingStyle by remember { mutableStateOf<Pair<Long, SeriesStyle>?>(null) }
    var editingChart by remember { mutableStateOf<ChartConfig?>(null) }
    val byId = remember(allSeries) { allSeries.associateBy { it.id } }
    val favorites = remember(favoriteExercises) {
        favoriteExercises.map { ex ->
            "rec:" + RecordsEngine.exerciseRecordKey(
                ex.name.trim(), ex.isSingleLeg, ex.legSide, ex.defaultUnit, ex.inSpikes,
                RecordsEngine.recordInventory(ex.inventoryName, ex.inventoryUnit, ex.inventoryValue, ex.defaultUnit)
            )
        }.toSet()
    }
    val now = remember { System.currentTimeMillis() }

    fun update(change: VisualizationConfig.() -> VisualizationConfig) = viewModel.updateVisualization { it.change() }
    fun updateChart(id: Long, change: ChartConfig.() -> ChartConfig) =
        update { copy(charts = charts.map { if (it.id == id) it.change() else it }) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
            Text(text = "Визуализация", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            HelpIconButton(onClick = rememberHelp(HelpTopic.F_VISUALIZATION), id = "viz.help")
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SegmentedControl(
                    modifier = Modifier.coachTarget("viz.range"),
                    options = ChartRange.entries.map { it.label },
                    selectedIndex = config.range.ordinal,
                    onSelect = { i -> update { copy(range = ChartRange.entries[i]) } }
                )
            }
            item {
                OutlinedButton(onClick = { pickerFor = NEW_CHART }, modifier = Modifier.fillMaxWidth().coachTarget("viz.add")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Добавить график")
                }
            }
            items(config.charts, key = { "chart:" + it.id }) { chart ->
                ChartCard(
                    chart = chart,
                    byId = byId,
                    range = config.range,
                    now = now,
                    onSettings = { editingChart = chart },
                    onAddSeries = { pickerFor = chart.id },
                    onToggle = { id -> updateChart(chart.id) { copy(series = series.map { if (it.id == id) it.copy(visible = !it.visible) else it }) } },
                    onEditStyle = { editingStyle = chart.id to it }
                )
            }

        }
    }

    pickerFor?.let { target ->
        val chart = config.charts.firstOrNull { it.id == target }
        if (target == NEW_CHART) {
            // новый график: один показатель, название — как у показателя
            SeriesPicker(
                all = allSeries,
                chosen = emptySet(),
                favorites = favorites,
                onToggle = { id ->
                    val title = byId[id]?.title ?: "$DEFAULT_TITLE_PREFIX ${config.charts.size + 1}"
                    update {
                        val newId = (charts.maxOfOrNull { it.id } ?: 0) + 1
                        copy(charts = charts + ChartConfig(id = newId, title = title, series = listOf(SeriesStyle(id, SeriesStyle.AUTO_COLOR))))
                    }
                    pickerFor = null
                },
                onDismiss = { pickerFor = null }
            )
        } else if (chart != null) {
            SeriesPicker(
                all = allSeries,
                chosen = chart.series.map { it.id }.toSet(),
                favorites = favorites,
                onToggle = { id ->
                    updateChart(target) {
                        if (series.any { it.id == id }) copy(series = series.filterNot { it.id == id })
                        else copy(
                            series = series + SeriesStyle(id, SeriesStyle.AUTO_COLOR),
                            // график без своего названия называется по первому показателю
                            title = if (series.isEmpty() && title.startsWith(DEFAULT_TITLE_PREFIX)) byId[id]?.title ?: title else title
                        )
                    }
                },
                onDismiss = { pickerFor = null }
            )
        }
    }

    editingStyle?.let { (chartId, style) ->
        SeriesStyleDialog(
            title = byId[style.id]?.title ?: "",
            initial = style,
            onDismiss = { editingStyle = null },
            onSave = { changed ->
                updateChart(chartId) { copy(series = series.map { if (it.id == changed.id) changed else it }) }
                editingStyle = null
            },
            onRemove = {
                confirm.delete("показатель с графика", "«${byId[style.id]?.title ?: ""}» исчезнет с этого графика. Данные не изменятся.") {
                    updateChart(chartId) { copy(series = series.filterNot { it.id == style.id }) }
                    editingStyle = null
                }
            }
        )
    }

    editingChart?.let { chart ->
        ChartSettingsDialog(
            initial = chart,
            canDelete = config.charts.size > 1,
            onDismiss = { editingChart = null },
            onSave = { changed ->
                updateChart(chart.id) { changed }
                editingChart = null
            },
            onDelete = {
                confirm.delete("график", "График «${chart.title}» будет удалён. Данные не изменятся.") {
                    update { copy(charts = charts.filterNot { it.id == chart.id }) }
                    editingChart = null
                }
            }
        )
    }
}

private const val NEW_CHART = -1L

/** Карточка одного графика: заголовок, график, масштаб и показатели. */
@Composable
private fun ChartCard(
    chart: ChartConfig,
    byId: Map<String, AnalyticsSeries>,
    range: ChartRange,
    now: Long,
    onSettings: () -> Unit,
    onAddSeries: () -> Unit,
    onToggle: (String) -> Unit,
    onEditStyle: (SeriesStyle) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val theme = themeColors()
    val chosen = chart.series.filter { it.id in byId }
    val plots = remember(chart, byId, range, theme) {
        chosen.mapIndexedNotNull { index, style ->
            if (!style.visible) return@mapIndexedNotNull null
            val series = byId.getValue(style.id)
            val aggregation = if (series.group == SeriesGroup.TRAINING) Aggregation.SESSION_BEST else chart.aggregation
            val points = RecordInsights.inRange(ChartData.aggregate(series.samples, aggregation, series.lowerIsBetter), range, now)
            Plot(series, style, ChartData.transform(points, chart.mode, chart.smoothing), colorOf(style, index, theme))
                .takeIf { it.points.isNotEmpty() }
        }
    }
    val unitOverride = if (chart.aggregation == Aggregation.WEEK_COUNT && plots.none { it.series.group == SeriesGroup.TRAINING }) "попыток" else null
    // на весь экран: состояние переживает поворот экрана
    var expanded by rememberSaveable(chart.id) { mutableStateOf(true) }
    var fullscreen by rememberSaveable(chart.id) { mutableStateOf(false) }
    val draw: @Composable (Dp) -> Unit = { height ->
        MultiSeriesChart(plots, chart.mode, chart.fromZero, chart.byOrder || chart.aggregation == Aggregation.EACH, unitOverride, chart.kind, height)
    }

    AppCard(modifier = Modifier.coachTarget("viz.chart")) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(chart.title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${chart.kind.label} · ${chart.aggregation.label} · ${chart.mode.label}" + if (chart.smoothing) " · сглаживание" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Свернуть" else "Раскрыть")
                }
                if (expanded && plots.isNotEmpty()) {
                    IconButton(onClick = { fullscreen = true }, modifier = Modifier.coachTarget("viz.fullscreen")) {
                        Icon(Icons.Default.OpenInFull, contentDescription = "На весь экран", tint = cs.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onSettings) { Icon(Icons.Default.Tune, contentDescription = "Настроить график", tint = cs.onSurfaceVariant) }
            }
            if (expanded) {
                // итог за период по первому показателю: последнее значение и изменение, зелёным — к лучшему
                plots.firstOrNull()?.let { SummaryLine(it, unitOverride) }
                Column(modifier = Modifier.padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        chosen.isEmpty() -> Text(
                            "Добавьте показатель: упражнение, старты, вес или разбег",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                        plots.isEmpty() -> Text(
                            "За этот период данных нет",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                        else -> draw(220.dp)
                    }
                    // при одном показателе название уже в заголовке, отдельная строка нужна только для нескольких
                    chosen.forEachIndexed { index, style ->
                        val series = byId.getValue(style.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEditStyle(style) }
                                .padding(start = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(colorOf(style, index, theme)))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (chosen.size > 1 || series.title != chart.title) {
                                    Text(series.title, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    listOfNotNull(series.last?.let { "последний ${ChartData.formatTrim(it, ChartData.maxDecimals(series.unit))} ${series.unit}" }, "${series.attempts} попыток").joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onToggle(style.id) }) {
                                Icon(
                                    if (style.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (style.visible) "Скрыть" else "Показать",
                                    tint = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                    TextButton(onClick = onAddSeries) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Показатель")
                    }
                }
            }
        }
    }

    if (fullscreen && plots.isNotEmpty()) {
        FullscreenChart(title = chart.title, plots = plots, unitOverride = unitOverride, onClose = { fullscreen = false }, draw = draw)
    }
}

/** Итог показателя за период: последнее значение и изменение от первой точки — зелёным к лучшему, красным к худшему. */
@Composable
private fun SummaryLine(plot: Plot, unitOverride: String?) {
    val cs = MaterialTheme.colorScheme
    val s = ChartData.summary(plot.points.map { it.raw }, plot.series.lowerIsBetter) ?: return
    val unit = unitOverride ?: plot.series.unit
    val dec = if (unitOverride != null) 0 else ChartData.maxDecimals(plot.series.unit)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${ChartData.formatTrim(s.last, dec)} $unit", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
        if (s.improved != null) {
            val good = s.improved
            val color = if (good) Color(0xFF1F9D61) else cs.error
            val sign = if (s.change > 0) "+" else "−"
            val pct = s.changePercent?.let { " (${if (it > 0) "+" else "−"}${ChartData.formatTrim(abs(it), 1)} %)" } ?: ""
            Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f), modifier = Modifier.padding(bottom = 4.dp)) {
                Text(
                    "${if (good) "▲" else "▼"} $sign${ChartData.formatTrim(abs(s.change), dec)} $unit$pct",
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Text("за период", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
    }
}

/**
 * График на весь экран: тот же график крупно, со всеми показателями и итогами. Кнопка поворота переводит экран
 * в альбомную ориентацию (длинная история читается лучше), при закрытии ориентация возвращается.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullscreenChart(title: String, plots: List<Plot>, unitOverride: String?, onClose: () -> Unit, draw: @Composable (Dp) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    var landscape by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(landscape) {
        val activity = context.findActivity()
        val before = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose { if (landscape) activity?.requestedOrientation = before }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = cs.surface) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Закрыть") }
                    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { landscape = !landscape }) {
                        Icon(Icons.Default.ScreenRotation, contentDescription = if (landscape) "Вертикально" else "Горизонтально")
                    }
                }
                plots.firstOrNull()?.let { SummaryLine(it, unitOverride) }
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // график занимает всё место, кроме луп внизу
                    draw((maxHeight - 56.dp).coerceAtLeast(160.dp))
                }
                // легенда: цвет, показатель, лучший и средний за период
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    plots.forEach { plot ->
                        val s = ChartData.summary(plot.points.map { it.raw }, plot.series.lowerIsBetter)
                        val dec = if (unitOverride != null) 0 else ChartData.maxDecimals(plot.series.unit)
                        val unit = unitOverride ?: plot.series.unit
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(plot.color))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                plot.series.title + (s?.let { " · лучший ${ChartData.formatTrim(it.best, dec)} $unit · средний ${ChartData.formatTrim(it.average, dec)} $unit" } ?: ""),
                                style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * График нескольких показателей в современном виде: плавные линии с градиентной заливкой, «круглые» деления
 * шкалы прямо на сетке, несколько дат по оси времени, отметка последнего значения и плавающая подсказка
 * у пальца со значениями всех показателей. Масштаб — двумя пальцами или лупами, ползунок двигает окно.
 * [chartHeight] — высота области графика (на весь экран она больше), [compact] убирает лупы и ползунок.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MultiSeriesChart(
    plots: List<Plot>,
    mode: ChartMode,
    fromZero: Boolean,
    byOrder: Boolean,
    unitOverride: String?,
    kind: ChartKind = ChartKind.LINE,
    chartHeight: Dp = 220.dp,
    compact: Boolean = false
) {
    if (kind == ChartKind.THREE_D) {
        Chart3D(plots, mode, unitOverride, chartHeight + 40.dp)
        return
    }
    val cs = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val reveal = remember(plots) { Animatable(0f) }
    LaunchedEffect(plots) { reveal.animateTo(1f, tween(durationMillis = 750, easing = FastOutSlowInEasing)) }
    var scrub by remember(plots) { mutableStateOf<Float?>(null) }
    val window = remember { ChartWindow() }
    var boxWidth by remember { mutableStateOf(0) }
    var tipWidth by remember { mutableStateOf(0) }

    val positions = remember(plots, byOrder) { ChartData.positions(plots.flatMap { p -> p.points.map { it.date } }, byOrder) }
    fun screenOf(date: Long): Float = window.screen(positions[date] ?: 0f)
    // шкала по точкам, которые видны в окне: при приближении график растягивается и по высоте
    val inWindow = plots.flatMap { p -> p.points.filter { screenOf(it.date) in -0.001f..1.001f } }.ifEmpty { plots.flatMap { it.points } }
    val (low, high) = ChartData.yBounds(inWindow.map { it.value }, mode, fromZero)
    val padShare = 0.10
    val lowP = low - (high - low) * padShare
    val highP = high + (high - low) * padShare
    val ticks = ChartData.niceTicks(lowP, highP, if (chartHeight > 300.dp) 7 else 5)
    val tickStep = if (ticks.size > 1) ticks[1] - ticks[0] else high - low
    val unitDecimals = if (unitOverride != null) 0 else plots.maxOf { ChartData.maxDecimals(it.series.unit) }
    val decimals = ChartData.axisDecimals(tickStep * 4, if (mode == ChartMode.ABSOLUTE) unitDecimals else 1)

    fun valueLabel(v: Double): String = when (mode) {
        ChartMode.ABSOLUTE -> ChartData.formatFixed(v, decimals)
        ChartMode.NORMALIZED -> "${ChartData.formatFixed(v, decimals)} %"
        ChartMode.CHANGE -> (if (v > 0) "+" else "") + "${ChartData.formatFixed(v, decimals)} %"
    }
    fun nearest(points: List<ChartPoint>, screen: Float): ChartPoint? = points.minByOrNull { abs(screenOf(it.date) - screen) }

    val dates = positions.keys.sorted()
    val windowDates = dates.filter { screenOf(it) in -0.001f..1.001f }.ifEmpty { dates }
    val axisStyle = TextStyle(fontSize = 10.sp, color = cs.onSurfaceVariant)
    // поле слева под подписи шкалы — по самой широкой подписи
    val labelWidth = remember(ticks, decimals, mode) { ticks.maxOfOrNull { measurer.measure(valueLabel(it), axisStyle).size.width } ?: 0 }
    val leftPad = with(density) { labelWidth.toDp() } + 8.dp
    val bottomPad = 20.dp
    val inset = 8.dp

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.fillMaxWidth().height(chartHeight).onSizeChanged { boxWidth = it.width }) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pinchZoom(window, inset = inset + leftPad, onZoom = { scrub = null })
                    .pointerInput(plots, leftPad) {
                        val l = (leftPad + inset).toPx(); val r = inset.toPx()
                        detectTapGestures(onDoubleTap = { window.reset(); scrub = null }) { offset ->
                            val s = ((offset.x - l) / (size.width - l - r)).coerceIn(0f, 1f)
                            scrub = if (scrub != null && abs(scrub!! - s) < 0.02f) null else s
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    .pointerInput(plots, leftPad) {
                        val l = (leftPad + inset).toPx(); val r = inset.toPx()
                        // только горизонтальное движение: вертикальное остаётся прокруткой экрана
                        detectHorizontalDragGestures { change, _ ->
                            scrub = ((change.position.x - l) / (size.width - l - r)).coerceIn(0f, 1f)
                        }
                    }
            ) {
                val left = leftPad.toPx()
                val top = 6.dp.toPx()
                val plotW = size.width - left
                val plotH = size.height - bottomPad.toPx() - top
                val ins = inset.toPx()
                fun x(date: Long) = left + ins + screenOf(date) * (plotW - 2 * ins)
                fun y(v: Double) = top + ((1 - (v - lowP) / (highP - lowP)) * plotH).toFloat()

                // сетка: тонкие сплошные линии на «круглых» значениях, подписи у самих линий
                ticks.forEach { v ->
                    val gy = y(v)
                    drawLine(cs.outlineVariant.copy(alpha = 0.55f), Offset(left, gy), Offset(size.width, gy), strokeWidth = 1f)
                    val t = measurer.measure(valueLabel(v), axisStyle)
                    drawText(t, topLeft = Offset(left - 6.dp.toPx() - t.size.width, gy - t.size.height / 2))
                }
                if (mode == ChartMode.CHANGE && low < 0 && high > 0) {
                    drawLine(cs.outline, Offset(left, y(0.0)), Offset(size.width, y(0.0)), strokeWidth = 1.5f)
                }
                // ось времени: несколько дат равномерно
                val dateLabels = ChartData.dateTicks(windowDates, if (size.width > 900f) 5 else 3)
                dateLabels.forEach { d ->
                    val t = measurer.measure(shortDate(d), axisStyle)
                    val px = x(d).coerceIn(left + t.size.width / 2f, size.width - t.size.width / 2f)
                    drawText(t, topLeft = Offset(px - t.size.width / 2f, size.height - t.size.height))
                }

                val baseY = if (lowP <= 0.0 && highP >= 0.0) y(0.0) else top + plotH
                clipRect(left = left, top = 0f, right = left + (size.width - left) * reveal.value, bottom = size.height) {
                    when (kind) {
                        ChartKind.BAR -> {
                            // столбцы показателей одного дня стоят рядом; ширина — по самому узкому промежутку между датами
                            val xs = plots.flatMap { p -> p.points.map { x(it.date) } }.distinct().sorted()
                            val gap = xs.zipWithNext { a, b -> b - a }.filter { it > 0.5f }.minOrNull() ?: (plotW - 2 * ins)
                            val slot = (gap * 0.75f).coerceIn(3.dp.toPx(), 34.dp.toPx())
                            val bw = slot / plots.size
                            val radius = (bw * 0.35f).coerceAtMost(6.dp.toPx())
                            plots.forEachIndexed { k, plot ->
                                plot.points.forEach { p ->
                                    val l = x(p.date) - slot / 2 + k * bw
                                    val topY = minOf(y(p.value), baseY)
                                    val h = abs(baseY - y(p.value)).coerceAtLeast(1f)
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(listOf(plot.color, plot.color.copy(alpha = 0.55f)), startY = topY, endY = topY + h),
                                        topLeft = Offset(l, topY), size = Size(bw * 0.86f, h), cornerRadius = CornerRadius(radius, radius)
                                    )
                                }
                            }
                        }
                        else -> plots.forEach { plot ->
                            val style = plot.style
                            val pts = plot.points
                            val xs = FloatArray(pts.size) { x(pts[it].date) }
                            val ys = FloatArray(pts.size) { y(pts[it].value) }
                            // плавная линия через точки без «выбросов»; ступенька — как раньше, значение держится до следующей точки
                            val slopes = if (kind == ChartKind.STEP) null else ChartData.monotoneSlopes(xs, ys)
                            fun trace(path: Path) {
                                path.moveTo(xs[0], ys[0])
                                for (i in 1 until pts.size) {
                                    val dx = xs[i] - xs[i - 1]
                                    when {
                                        kind == ChartKind.STEP -> { path.lineTo(xs[i], ys[i - 1]); path.lineTo(xs[i], ys[i]) }
                                        slopes == null || dx <= 0.5f -> path.lineTo(xs[i], ys[i])
                                        else -> path.cubicTo(
                                            xs[i - 1] + dx / 3, ys[i - 1] + slopes[i - 1] * dx / 3,
                                            xs[i] - dx / 3, ys[i] - slopes[i] * dx / 3,
                                            xs[i], ys[i]
                                        )
                                    }
                                }
                            }
                            val drawLineToo = kind != ChartKind.LINE || style.style != LineStyle.POINTS
                            if (pts.size > 1 && drawLineToo) {
                                val line = Path().also { trace(it) }
                                // мягкая заливка под линией: у «областей» ярче, у одной линии — лёгкая
                                val fillAlpha = when {
                                    kind == ChartKind.AREA -> 0.32f
                                    plots.size == 1 -> 0.16f
                                    else -> 0f
                                }
                                if (fillAlpha > 0f) {
                                    val area = Path().also { trace(it) }
                                    area.lineTo(xs.last(), baseY); area.lineTo(xs.first(), baseY); area.close()
                                    drawPath(area, Brush.verticalGradient(listOf(plot.color.copy(alpha = fillAlpha), plot.color.copy(alpha = 0f)), startY = ys.min(), endY = baseY))
                                }
                                drawPath(line, plot.color, style = Stroke(width = style.width.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                            // точки: если так выбрано, если их немного или точка одна
                            val showDots = (kind == ChartKind.LINE && style.style != LineStyle.LINE) || pts.size == 1 || (pts.size <= 24 && kind != ChartKind.STEP)
                            if (showDots) pts.indices.forEach { i ->
                                drawCircle(cs.surface, radius = (style.width + 1.6f).dp.toPx(), center = Offset(xs[i], ys[i]))
                                drawCircle(plot.color, radius = (style.width + 0.6f).dp.toPx(), center = Offset(xs[i], ys[i]))
                            }
                            // последнее значение — точка с ореолом
                            val lastC = Offset(xs.last(), ys.last())
                            drawCircle(plot.color.copy(alpha = 0.22f), radius = 9.dp.toPx(), center = lastC)
                            drawCircle(cs.surface, radius = 5.dp.toPx(), center = lastC)
                            drawCircle(plot.color, radius = 3.5.dp.toPx(), center = lastC)
                        }
                    }
                }

                scrub?.let { s ->
                    val sx = left + ins + s * (plotW - 2 * ins)
                    drawLine(cs.onSurfaceVariant.copy(alpha = 0.7f), Offset(sx, top), Offset(sx, top + plotH), strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    plots.forEach { plot ->
                        nearest(plot.points, s)?.let { p ->
                            val c = Offset(x(p.date), y(p.value))
                            drawCircle(plot.color.copy(alpha = 0.25f), radius = 11.dp.toPx(), center = c)
                            drawCircle(cs.surface, radius = 6.dp.toPx(), center = c)
                            drawCircle(plot.color, radius = 4.dp.toPx(), center = c)
                        }
                    }
                }
            }
            // плавающая подсказка: дата и значения всех показателей у вертикальной линии
            val picked = scrub?.let { s -> plots.mapNotNull { p -> nearest(p.points, s)?.let { p to it } } }
            if (!picked.isNullOrEmpty()) {
                val s = scrub ?: 0f
                val leftPx = with(density) { (leftPad + inset).toPx() }
                val sx = leftPx + s * (boxWidth - leftPx - with(density) { inset.toPx() })
                val tipX = (sx - tipWidth / 2f).coerceIn(with(density) { leftPad.toPx() }, (boxWidth - tipWidth).toFloat().coerceAtLeast(0f))
                Surface(
                    modifier = Modifier
                        .offset { IntOffset(tipX.toInt(), 0) }
                        .onSizeChanged { tipWidth = it.width },
                    shape = RoundedCornerShape(10.dp),
                    color = cs.inverseSurface.copy(alpha = 0.92f),
                    shadowElevation = 4.dp
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(shortDate(picked.first().second.date), style = MaterialTheme.typography.labelSmall, color = cs.inverseOnSurface.copy(alpha = 0.8f))
                        picked.forEach { (plot, point) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(plot.color))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "${ChartData.formatTrim(point.raw, if (unitOverride != null) 0 else ChartData.maxDecimals(plot.series.unit))} ${unitOverride ?: plot.series.unit}",
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.inverseOnSurface
                                )
                                if (plots.size > 1) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(plot.series.title, style = MaterialTheme.typography.labelSmall, color = cs.inverseOnSurface.copy(alpha = 0.75f),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 140.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        // масштаб: пальцы или лупы меняют приближение, ползунок двигает окно по времени
        if (!compact || window.isZoomed) Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { window.zoomBy(0.5f, focus = 1f); scrub = null }, enabled = window.isZoomed) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Отдалить")
            }
            Text(window.label, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            IconButton(onClick = { window.zoomBy(2f, focus = 1f); scrub = null }, enabled = window.zoom < 64f) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Приблизить")
            }
            if (window.isZoomed) {
                Slider(value = window.slider, onValueChange = { window.slider = it; scrub = null }, modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * Объёмный график: каждый показатель — ряд столбцов в глубину, высота — значение, по ширине — даты по порядку.
 * Поворачивается пальцем (влево-вправо и наклон), двойное нажатие возвращает исходный вид.
 */
@Composable
private fun Chart3D(plots: List<Plot>, mode: ChartMode, unitOverride: String?, chartHeight: Dp = 260.dp) {
    val cs = MaterialTheme.colorScheme
    var yaw by remember { mutableFloatStateOf(-35f) }
    var pitch by remember { mutableFloatStateOf(26f) }
    val grow = remember(plots) { Animatable(0f) }
    LaunchedEffect(plots) { grow.animateTo(1f, tween(durationMillis = 800, easing = FastOutSlowInEasing)) }
    val measurer = rememberTextMeasurer()
    val dates = remember(plots) { plots.flatMap { p -> p.points.map { it.date } }.distinct().sorted() }
    val positions = remember(dates) { ChartData.positions(dates, byOrder = true) }
    val values = plots.flatMap { p -> p.points.map { it.value } }
    val (low, high) = ChartData.yBounds(values, mode, false)
    val decimals = if (unitOverride != null) 0 else plots.maxOf { ChartData.maxDecimals(it.series.unit) }
    fun label(v: Double): String = when (mode) {
        ChartMode.ABSOLUTE -> ChartData.formatTrim(v, decimals)
        ChartMode.NORMALIZED -> "${ChartData.formatTrim(v, 0)} %"
        ChartMode.CHANGE -> (if (v > 0) "+" else "") + "${ChartData.formatTrim(v, 1)} %"
    }
    val small = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, color = cs.onSurfaceVariant)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        yaw = (yaw + drag.x * 0.35f).coerceIn(-80f, 80f)
                        pitch = (pitch - drag.y * 0.25f).coerceIn(5f, 80f)
                    }
                }
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { yaw = -35f; pitch = 26f }) }
        ) {
            val wide = 10f
            val tall = 4f
            val step = 1.4f
            val rows = plots.size
            val z0 = -(rows - 1) * step / 2
            val back = z0 + (rows - 1) * step + 0.9f
            val cam = Camera3D(yaw, pitch, 15f + rows * 1.2f, size.minDimension * 1.25f, Offset(size.width / 2, size.height * 0.62f))
            // пол и сетка на задней стенке
            drawFaces(cam, listOf(floorQuad(-wide / 2 - 0.6f, z0 - 1f, wide / 2 + 0.6f, back, 0f, cs.surfaceContainerHighest)), shaded = false)
            repeat(5) { k ->
                val y = tall * k / 4f
                drawLine(cs.outlineVariant, cam.project(V3(-wide / 2 - 0.6f, y, back)), cam.project(V3(wide / 2 + 0.6f, y, back)), strokeWidth = 1f)
            }
            val bw = (wide / dates.size.coerceAtLeast(1) * 0.7f).coerceIn(0.05f, 0.8f)
            // столбцы: дальние рисуются раньше ближних
            val bars = plots.flatMapIndexed { r, plot ->
                val z = z0 + r * step
                plot.points.map { p ->
                    val x = -wide / 2 + (positions[p.date] ?: 0f) * wide
                    val share = if (high - low < 1e-9) 0.5 else (p.value - low) / (high - low)
                    val h = ((0.08 + 0.92 * share) * tall * grow.value).toFloat().coerceAtLeast(0.03f)
                    box(V3(x - bw / 2, 0f, z - 0.45f), V3(x + bw / 2, h, z + 0.45f), plot.color)
                }
            }
            bars.sortedByDescending { faces -> cam.depth(faces.first().center) }.forEach { drawFaces(cam, it) }
            // подписи шкалы на задней стенке
            listOf(0f, 0.5f, 1f).forEach { k ->
                val v = low + (high - low) * ((k - 0.08f) / 0.92f).coerceAtLeast(0f)
                val t = measurer.measure(label(v), small)
                val at = cam.project(V3(wide / 2 + 0.8f, tall * k, back))
                drawText(t, topLeft = Offset(at.x.coerceIn(0f, size.width - t.size.width), (at.y - t.size.height / 2).coerceIn(0f, size.height - t.size.height)))
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(shortDate(dates.first()), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(shortDate(dates.last()), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
    }
}

/** Настройки графика: название, что считать точкой, шкала, ось и сглаживание. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartSettingsDialog(
    initial: ChartConfig,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (ChartConfig) -> Unit,
    onDelete: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var chart by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_CHART_SETTINGS) { Text("Настройки графика") } },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpandableTextField(
                    value = chart.title,
                    onValueChange = { chart = chart.copy(title = it.take(60)) },
                    label = { Text("Название") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Вид графика", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ChartKind.entries.forEach { k ->
                        ToggleChip(label = k.label, selected = chart.kind == k, onClick = { chart = chart.copy(kind = k) })
                    }
                }
                Text("Что показывать", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Aggregation.entries.forEach { a ->
                        ToggleChip(label = a.label, selected = chart.aggregation == a, onClick = { chart = chart.copy(aggregation = a) })
                    }
                }
                Text("Шкала", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                SegmentedControl(
                    options = ChartMode.entries.map { it.label },
                    selectedIndex = chart.mode.ordinal,
                    onSelect = { chart = chart.copy(mode = ChartMode.entries[it]) }
                )
                if (chart.aggregation != Aggregation.EACH) {
                    SwitchRow("Точки через равные промежутки", "По порядку, а не по датам", chart.byOrder) {
                        chart = chart.copy(byOrder = it)
                    }
                }
                SwitchRow("Сглаживание", "Среднее по трём соседним точкам", chart.smoothing) { chart = chart.copy(smoothing = it) }
                if (chart.mode == ChartMode.ABSOLUTE) {
                    SwitchRow("Шкала от нуля", "Иначе шкала подстраивается под данные", chart.fromZero) { chart = chart.copy(fromZero = it) }
                }
                if (canDelete) {
                    HorizontalDivider(color = cs.outlineVariant)
                    TextButton(onClick = onDelete) { Text("Удалить график", color = cs.error) }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(chart.copy(title = chart.title.ifBlank { initial.title })) }) { Text("Готово") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Выбор показателей: поиск, вид, избранное и сортировка по алфавиту. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesPicker(
    all: List<AnalyticsSeries>,
    chosen: Set<String>,
    favorites: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<SeriesGroup?>(null) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var ascending by remember { mutableStateOf(true) }
    ExercisePickerScreen(title = "Показатели", doneLabel = "Готово", onDismiss = onDismiss) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Поиск показателя") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ToggleChip(label = "Все", selected = group == null, onClick = { group = null })
            SeriesGroup.entries.forEach { g ->
                ToggleChip(label = g.label, selected = group == g, onClick = { group = if (group == g) null else g })
            }
            ToggleChip(label = "Избранное", selected = onlyFavorites, onClick = { onlyFavorites = !onlyFavorites })
            ToggleChip(label = if (ascending) "А → Я" else "Я → А", selected = false, onClick = { ascending = !ascending })
        }
        val filtered = all
            .filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
            .filter { group == null || it.group == group }
            .filter { !onlyFavorites || it.id in favorites }
            .let { list -> if (ascending) list.sortedBy { it.title.lowercase() } else list.sortedByDescending { it.title.lowercase() } }
        if (filtered.isEmpty()) {
            Text(
                if (onlyFavorites) "Среди избранных упражнений ничего нет. Отметьте упражнения звёздочкой в каталоге." else "Ничего не найдено",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant
            )
        }
        filtered.forEach { s ->
            val selected = s.id in chosen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) cs.primaryContainer else cs.surfaceContainerLow)
                    .clickable { onToggle(s.id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.title, style = MaterialTheme.typography.bodyMedium, color = if (selected) cs.onPrimaryContainer else cs.onSurface)
                    Text(
                        "${s.group.label} · ${s.samples.size} дней · ${s.attempts} попыток",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                if (selected) Icon(Icons.Default.Check, contentDescription = "Выбрано", tint = cs.onPrimaryContainer)
            }
        }
    }
}

/** Настройка показателя: цвет (по умолчанию из темы), вид линии и толщина. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesStyleDialog(
    title: String,
    initial: SeriesStyle,
    onDismiss: () -> Unit,
    onSave: (SeriesStyle) -> Unit,
    onRemove: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var style by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FormHelpRow(HelpTopic.F_CHART_SETTINGS) { Text(title, style = MaterialTheme.typography.titleMedium) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Цвет", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // первый вариант — цвет темы: меняется вместе с расцветкой приложения
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(cs.primaryContainer)
                            .border(3.dp, if (style.color == SeriesStyle.AUTO_COLOR) cs.onSurface else Color.Transparent, CircleShape)
                            .clickable { style = style.copy(color = SeriesStyle.AUTO_COLOR) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Цвет темы", tint = cs.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    }
                    SeriesColors.forEach { color ->
                        val selected = style.color == color.toArgb()
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(3.dp, if (selected) cs.onSurface else Color.Transparent, CircleShape)
                                .clickable { style = style.copy(color = color.toArgb()) }
                        )
                    }
                }
                Text("Вид", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                SegmentedControl(
                    options = LineStyle.entries.map { it.label },
                    selectedIndex = style.style.ordinal,
                    onSelect = { style = style.copy(style = LineStyle.entries[it]) }
                )
                Text("Толщина: ${style.width.toInt()}", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                Slider(value = style.width, onValueChange = { style = style.copy(width = it) }, valueRange = 1f..6f, steps = 4)
                HorizontalDivider(color = cs.outlineVariant)
                TextButton(onClick = onRemove) { Text("Убрать с графика", color = cs.error) }
            }
        },
        confirmButton = { Button(onClick = { onSave(style) }) { Text("Готово") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}


@Composable
fun PeriodTotalsScreen(viewModel: DiaryViewModel, onBack: () -> Unit) {
    val trainings by viewModel.allTrainingsWithExercises.collectAsState()
    val competitions by viewModel.allCompetitions.collectAsState()
    val today = com.example.diarytripeljump.ui.components.rememberTodayStart()
    var annual by rememberSaveable { mutableStateOf(false) }
    val calendar = remember(today, annual) {
        java.util.Calendar.getInstance().apply {
            timeInMillis = today
            set(if (annual) java.util.Calendar.DAY_OF_YEAR else java.util.Calendar.DAY_OF_MONTH, 1)
        }
    }
    val from = calendar.timeInMillis
    val now = System.currentTimeMillis()
    val summary = remember(trainings, from, now) {
        com.example.diarytripeljump.data.trainingSummary(trainings, from, now)
    }
    val starts = remember(competitions, from, today) {
        competitions.mapNotNull { competition ->
            competition.datedAttempts(today).filter { it.date >= from }.maxByOrNull { it.value }
                ?.let { competition.name to it }
        }
    }
    val best = starts.maxByOrNull { it.second.value }
    val dateFormat = remember { SimpleDateFormat("d MMMM yyyy", Locale("ru")) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
            Text("Итоги периода", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            HelpIconButton(onClick = rememberHelp(HelpTopic.PERIOD_TOTALS), id = "period.help")
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SegmentedControl(listOf("Этот месяц", "Этот год"), if (annual) 1 else 0, { annual = it == 1 })
                Text("${dateFormat.format(Date(from))} — ${dateFormat.format(Date(today))}",
                    modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
            item {
                PeriodReportSection("Регулярность") {
                    val completed = summary.sessions
                    val days = summary.activeDays
                    Text(if (completed == 0) "За этот период нет тренировок с отметкой о выполнении."
                        else "Выполнено $completed ${pluralRu(completed, "занятие", "занятия", "занятий")} за $days ${pluralRu(days, "день", "дня", "дней")}.")
                    Text("Пропусков: ${summary.skipped}. Запланировано в прошедшей части периода: ${summary.planned}. Без отметки: ${summary.unmarked}.")
                }
            }
            item {
                PeriodReportSection("Тренировочная нагрузка") {
                    if (summary.sessions > 0) {
                        Text("В выполненных тренировках записано упражнений: ${summary.exercises}, подходов: ${summary.sets}. Среднее число упражнений за занятие — ${ChartData.formatTrim(summary.averageExercises, 1)}.")
                    }
                    if (summary.durationCount == 0) Text("Длительность выполненных занятий пока не указана.")
                    else Text("Записано ${summary.minutes} мин нагрузки. Средняя длительность — ${ChartData.formatTrim(summary.minutes.toDouble() / summary.durationCount, 1)} мин по ${summary.durationCount} из ${summary.sessions} занятий.")
                }
            }
            item {
                PeriodReportSection("Частые упражнения") {
                    if (summary.frequencies.isEmpty()) Text("В выполненных тренировках пока нет записей об упражнениях.")
                    else summary.frequencies.take(5).forEach { exercise ->
                        Text("${exercise.title} — записей: ${exercise.entries}, тренировок: ${exercise.sessions}.")
                    }
                }
            }
            item {
                PeriodReportSection("Выступления") {
                    if (best == null) Text("За этот период в карточках стартов нет действительных попыток классического тройного прыжка.")
                    else {
                        val (name, attempt) = best
                        val stage = if (attempt.qualification) "квалификация" else "финал или основной этап"
                        Text("Соревнований с результатом: ${starts.size}. Лучший прыжок — ${ChartData.formatTrim(attempt.value, 2)} м.")
                        Text("$name · $stage · ${dateFormat.format(Date(attempt.date))}")
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodReportSection(title: String, content: @Composable () -> Unit) {
    AppCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
