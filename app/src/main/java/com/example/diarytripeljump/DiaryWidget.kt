package com.example.diarytripeljump

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.diarytripeljump.data.AppPreferences
import com.example.diarytripeljump.ui.theme.WidgetColors
import com.example.diarytripeljump.ui.theme.diaryColorScheme
import com.example.diarytripeljump.data.TripleJumpDatabase
import com.example.diarytripeljump.data.WidgetSnapshot
import com.example.diarytripeljump.data.WidgetStart
import com.example.diarytripeljump.navigation.Routes
import com.example.diarytripeljump.ui.components.pluralRu
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/** Размеры передаёт лаунчер. При растягивании пересчитываем число строк без открытия дневника. */
class DiaryWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context, manager, ids)
    }

    private fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Читаем именно личную базу, даже когда в приложении открыт демо-дневник.
                val schedule = runCatching {
                    withTimeoutOrNull(5_000L) {
                        val competitions = TripleJumpDatabase.getDatabase(context)
                            .competitionDao().getAllCompetitions().first()
                        WidgetSnapshot.schedule(competitions, System.currentTimeMillis())
                    }
                }.getOrNull()
                DiaryWidget.update(context, manager, ids, schedule)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        refresh(context, appWidgetManager, intArrayOf(appWidgetId))
    }
}

object DiaryWidget {
    private const val PREFS = "widget_prefs"
    private const val KEY_SCHEDULE = "start_schedule"
    private const val KEY_LAST_START = "last_start"
    private const val KEY_RECORD = "competition_record"

    /** Кэш содержит личное расписание, чтобы следующий этап появился и при закрытом приложении. */
    fun save(context: Context, snapshot: WidgetSnapshot) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (snapshot != load(context) || !prefs.contains(KEY_SCHEDULE)) {
            val schedule = JSONArray()
            snapshot.starts.forEach { start ->
                schedule.put(JSONObject().apply {
                    put("name", start.name)
                    put("date", start.date)
                    put("time", start.time)
                    put("place", start.place)
                    put("stage", start.stage)
                })
            }
            prefs.edit()
                .putString(KEY_SCHEDULE, schedule.toString())
                .putString(KEY_LAST_START, snapshot.lastStart)
                .putString(KEY_RECORD, snapshot.record)
                .remove("start_name")
                .remove("start_date")
                .apply()
        }
        refreshAppearance(context)
    }

    fun refreshAppearance(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        update(context, manager, manager.getAppWidgetIds(ComponentName(context, DiaryWidgetProvider::class.java)))
    }

    private fun load(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_SCHEDULE, null)
        val starts = if (json == null) {
            // Виджет после обновления приложения, до первого открытия своего дневника.
            val date = prefs.getLong("start_date", -1L)
            val name = prefs.getString("start_name", null)
            if (date >= 0 && name != null) listOf(WidgetStart(name, date, null, null, null)) else emptyList()
        } else {
            val array = runCatching { JSONArray(json) }.getOrNull() ?: JSONArray()
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val date = item.optLong("date", -1L)
                    if (date < 0) continue
                    fun field(key: String) = item.optString(key).takeIf { it.isNotBlank() }
                    add(WidgetStart(field("name") ?: continue, date, field("time"), field("place"), field("stage")))
                }
            }
        }
        return WidgetSnapshot(starts, prefs.getString(KEY_LAST_START, null), prefs.getString(KEY_RECORD, null))
    }

    fun update(
        context: Context, manager: AppWidgetManager, ids: IntArray, schedule: List<WidgetStart>? = null
    ) {
        if (ids.isEmpty()) return
        val prefs = AppPreferences(context)
        val colors = WidgetColors(diaryColorScheme(prefs.isDarkTheme, prefs.customPalette))
        val cached = load(context)
        val snapshot = if (schedule == null) cached else cached.copy(starts = schedule)
        val now = System.currentTimeMillis()
        val start = snapshot.next(now)
        val days = start?.daysLeft(now)
        ids.forEach { id ->
            val options = manager.getAppWidgetOptions(id)
            fun layout(widthKey: String, heightKey: String): RemoteViews {
                val width = options.getInt(widthKey).takeIf { it > 0 } ?: 180
                val height = options.getInt(heightKey).takeIf { it > 0 } ?: 110
                return views(context, snapshot, start, days, width, height, colors)
            }
            val portrait = layout(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            val landscape = layout(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            manager.updateAppWidget(id, RemoteViews(landscape, portrait))
        }
    }

    // Тонируем скруглённые фигуры через ImageView. setBackgroundColor убрал бы скругления.
    private fun RemoteViews.applyColors(context: Context, colors: WidgetColors) {
        fun tint(id: Int, drawable: Int, color: Color) {
            setImageViewIcon(id, Icon.createWithResource(context, drawable).setTint(color.toArgb()))
        }
        tint(R.id.widget_backdrop, R.drawable.widget_background, colors.background)
        tint(R.id.widget_record_fill, R.drawable.widget_record_tile, colors.recordTile)
        tint(R.id.widget_last_fill, R.drawable.widget_last_tile, colors.lastTile)
        tint(R.id.widget_action_fill, R.drawable.widget_action, colors.action)
        tint(R.id.widget_pin, R.drawable.widget_place_pin, colors.accent)
        for (id in intArrayOf(R.id.widget_label, R.id.widget_time, R.id.widget_start, R.id.widget_place)) {
            setTextColor(id, colors.text.toArgb())
        }
        setTextColor(R.id.widget_days, colors.accent.toArgb())
        setTextColor(R.id.widget_action_label, colors.onAction.toArgb())
        setTextColor(R.id.widget_record_label, colors.recordLabel.toArgb())
        setTextColor(R.id.widget_last_label, colors.lastLabel.toArgb())
        setTextColor(R.id.widget_record, colors.record.toArgb())
        setTextColor(R.id.widget_last, colors.last.toArgb())
    }

    private fun views(
        context: Context, snapshot: WidgetSnapshot, start: WidgetStart?, days: Int?, width: Int, height: Int,
        colors: WidgetColors
    ): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_diary)
        v.applyColors(context, colors)
        val scale = context.resources.configuration.fontScale.coerceAtLeast(1f)
        val h = height / scale
        val w = width / scale
        val compact = h < 184
        val narrow = w < 260
        val scheduled = start != null && days != null
        val hasResults = snapshot.record != null || snapshot.lastStart != null
        val withResults = hasResults && h >= (if (scheduled) 154 else 136)
        val detailsHeight = h - (if (withResults) 56 else 0)

        fun visible(id: Int, show: Boolean) = v.setViewVisibility(id, if (show) View.VISIBLE else View.GONE)
        fun font(id: Int, sp: Int) = v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, sp.toFloat())
        fun dp(value: Int) = (value * context.resources.displayMetrics.density + 0.5f).toInt()
        val pad = dp(if (compact) 8 else 14)
        v.setViewPadding(R.id.widget_content, pad, pad, pad, pad)
        font(R.id.widget_label, if (narrow || compact) 12 else 14)
        visible(R.id.widget_start, scheduled)
        visible(R.id.widget_place_row, scheduled)
        visible(R.id.widget_time, scheduled)
        visible(R.id.widget_action, !scheduled)
        visible(R.id.widget_days_row, scheduled || detailsHeight >= 105)

        if (start != null && days != null) {
            val word = pluralRu(days, "день", "дня", "дней")
            val countdown = "$days $word"
            val daySize = when {
                w < 200 || days >= 1000 -> 18
                narrow || compact || days >= 100 -> 23
                else -> 30
            }
            font(R.id.widget_days, daySize)
            v.setTextViewText(R.id.widget_days, countdown)
            val date = when (days) {
                0 -> "Сегодня"
                1 -> "Завтра"
                else -> SimpleDateFormat("d MMM", Locale("ru")).format(Date(start.date))
            }
            val time = start.time ?: context.getString(R.string.widget_time_unknown)
            val whenText = when {
                narrow && start.time == null -> date
                narrow -> time
                start.time == null -> time
                else -> "$date  ·  $time"
            }
            font(R.id.widget_time, if (compact || narrow || start.time == null) 13 else 15)
            v.setTextViewText(R.id.widget_time, whenText)
            v.setContentDescription(R.id.widget_time, "$date, $time")
            val title = listOfNotNull(start.stage, start.name).joinToString(" · ")
            v.setTextViewText(R.id.widget_start, title)
            v.setTextViewText(R.id.widget_place, start.place ?: context.getString(R.string.widget_place_unknown))
            font(R.id.widget_start, if (compact) 14 else 15)
            font(R.id.widget_place, if (compact) 12 else 13)
            v.setInt(R.id.widget_start, "setMaxLines", if (detailsHeight >= (if (compact) 118 else 154)) 2 else 1)
            v.setInt(R.id.widget_place, "setMaxLines", if (detailsHeight >= (if (compact) 136 else 176)) 2 else 1)
        } else {
            font(R.id.widget_days, if (narrow || compact) 17 else 23)
            v.setTextViewText(R.id.widget_days, context.getString(R.string.widget_no_start))
        }

        // У карточек одинаковая высота. На низком виджете оставляем место для расписания.
        val smallTiles = w < 285 || h < 190
        val both = snapshot.record != null && snapshot.lastStart != null
        visible(R.id.widget_results, withResults)
        visible(R.id.widget_record_tile, snapshot.record != null)
        visible(R.id.widget_last_tile, snapshot.lastStart != null)
        val inset = dp(if (smallTiles) 5 else 9)
        for (tile in intArrayOf(R.id.widget_record_content, R.id.widget_last_content)) {
            v.setViewPadding(tile, inset, inset, inset, inset)
        }
        val resultSize = if (smallTiles) 15 else 18
        font(R.id.widget_record, resultSize)
        font(R.id.widget_last, resultSize)
        font(R.id.widget_record_label, if (smallTiles) 11 else 12)
        font(R.id.widget_last_label, if (smallTiles) 11 else 12)
        val lastLabel = if (both && w < 270) R.string.widget_last_short else R.string.widget_last
        v.setTextViewText(R.id.widget_last_label, context.getString(lastLabel))
        v.setTextViewText(R.id.widget_record, snapshot.record.orEmpty())
        v.setTextViewText(R.id.widget_last, snapshot.lastStart.orEmpty())

        fun open(route: String, request: Int) = PendingIntent.getActivity(
            context, request,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_ROUTE, route),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val starts = open(Routes.COMPETITIONS, 1)
        v.setOnClickPendingIntent(R.id.widget_root, starts)
        v.setOnClickPendingIntent(R.id.widget_action, starts)
        v.setOnClickPendingIntent(R.id.widget_results, open(Routes.ANALYTICS, 0))
        return v
    }
}
