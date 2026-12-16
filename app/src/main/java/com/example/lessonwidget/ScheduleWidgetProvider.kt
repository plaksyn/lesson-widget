package com.example.lessonwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

data class LessonSlot(
    val number: Int,
    val subject: String,
    val start: LocalTime,
    val end: LocalTime
)

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val PREFS_NAME = "lesson_widget_prefs"
        private const val KEY_SCHEDULE_JSON = "schedule_json"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ScheduleWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                ids.forEach { id -> updateSingleWidget(context, manager, id) }
            }
        }

        fun getDayShortName(day: DayOfWeek): String = when (day) {
            DayOfWeek.MONDAY -> "ПН"
            DayOfWeek.TUESDAY -> "ВТ"
            DayOfWeek.WEDNESDAY -> "СР"
            DayOfWeek.THURSDAY -> "ЧТ"
            DayOfWeek.FRIDAY -> "ПТ"
            DayOfWeek.SATURDAY -> "СБ"
            DayOfWeek.SUNDAY -> "НД"
        }

        fun getLessonsForDay(context: Context, day: DayOfWeek): List<String> {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val rawJson = prefs.getString(KEY_SCHEDULE_JSON, null)
            if (rawJson != null) {
                runCatching {
                    val obj = JSONObject(rawJson)
                    val arr = obj.optJSONArray(day.name)
                    if (arr != null) {
                        return List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
                    }
                }
            }
            return defaultSchedule()[day].orEmpty()
        }

        fun saveLessonsForDay(context: Context, day: DayOfWeek, lessons: List<String>) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val rawJson = prefs.getString(KEY_SCHEDULE_JSON, null)
            val root = if (rawJson != null) {
                runCatching { JSONObject(rawJson) }.getOrElse { JSONObject() }
            } else {
                JSONObject()
            }
            root.put(day.name, JSONArray(lessons.map { it.trim() }.filter { it.isNotEmpty() }))
            prefs.edit().putString(KEY_SCHEDULE_JSON, root.toString()).apply()
        }

        private fun defaultSchedule(): Map<DayOfWeek, List<String>> = mapOf(
            DayOfWeek.MONDAY to listOf("Українська мова", "Алгебра", "Історія України", "Англійська мова", "Біологія", "Фізкультура"),
            DayOfWeek.TUESDAY to listOf("Геометрія", "Фізика", "Українська література", "Інформатика", "Англійська мова", "Хімія"),
            DayOfWeek.WEDNESDAY to listOf("Алгебра", "Географія", "Зарубіжна література", "Українська мова", "Мистецтво", "Фізкультура"),
            DayOfWeek.THURSDAY to listOf("Англійська мова", "Геометрія", "Фізкультура", "Українська мова", "Українська література", "Історія України", "Хімія"),
            DayOfWeek.FRIDAY to listOf("Алгебра", "Фізика", "Інформатика", "Англійська мова", "Зарубіжна література", "Географія"),
            DayOfWeek.SATURDAY to emptyList(),
            DayOfWeek.SUNDAY to emptyList()
        )

        private val bellSchedule = listOf(
            LocalTime.of(8, 30) to LocalTime.of(9, 15),
            LocalTime.of(9, 25) to LocalTime.of(10, 10),
            LocalTime.of(10, 25) to LocalTime.of(11, 10),
            LocalTime.of(11, 25) to LocalTime.of(12, 10),
            LocalTime.of(12, 20) to LocalTime.of(13, 5),
            LocalTime.of(13, 15) to LocalTime.of(14, 0),
            LocalTime.of(14, 10) to LocalTime.of(14, 55),
            LocalTime.of(15, 5) to LocalTime.of(15, 50)
        )

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)

            val today = LocalDate.now().dayOfWeek
            val now = LocalTime.now()
            val todaySubjects = getLessonsForDay(context, today)

            val slots = todaySubjects.mapIndexedNotNull { index, subject ->
                bellSchedule.getOrNull(index)?.let { (start, end) ->
                    LessonSlot(index + 1, subject, start, end)
                }
            }

            views.setTextViewText(R.id.tv_day_badge, getDayShortName(today))
            val numberedList = if (todaySubjects.isEmpty()) {
                "Уроків немає"
            } else {
                todaySubjects.mapIndexed { idx, subj -> "${idx + 1}. $subj" }.joinToString("\n")
            }
            views.setTextViewText(R.id.tv_lessons_list, numberedList)

            val activeSlot = slots.firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }
            val upcomingSlot = slots.firstOrNull { now.isBefore(it.start) }

            when {
                activeSlot != null -> {
                    views.setTextViewText(R.id.tv_status_kicker, "${activeSlot.number}-Й УРОК")
                    views.setTextViewText(R.id.tv_status_icon, "▶")
                    views.setTextViewText(R.id.tv_status_title, activeSlot.subject)

                    val nextAfterActive = slots.firstOrNull { it.number == activeSlot.number + 1 }
                    if (nextAfterActive != null) {
                        views.setTextViewText(R.id.tv_next_meta, "Далі о ${nextAfterActive.start}:")
                        views.setTextViewText(R.id.tv_next_subject, nextAfterActive.subject)
                    } else {
                        views.setTextViewText(R.id.tv_next_meta, "Кінець о ${activeSlot.end}:")
                        views.setTextViewText(R.id.tv_next_subject, "Останній урок")
                    }
                }

                upcomingSlot != null -> {
                    views.setTextViewText(R.id.tv_status_kicker, "ПЕРЕРВА / ОЧІКУВАННЯ")
                    views.setTextViewText(R.id.tv_status_icon, "||")
                    views.setTextViewText(R.id.tv_status_title, "До уроку")
                    views.setTextViewText(R.id.tv_next_meta, "Сьогодні о ${upcomingSlot.start}:")
                    views.setTextViewText(R.id.tv_next_subject, upcomingSlot.subject)
                }

                else -> {
                    views.setTextViewText(R.id.tv_status_kicker, "УРОКИ ЗАКІНЧИЛИСЬ")
                    views.setTextViewText(R.id.tv_status_icon, "||")
                    views.setTextViewText(R.id.tv_status_title, "Уроків немає")

                    val nextDay = findNextSchoolDay(context, today)
                    if (nextDay != null) {
                        val prefix = if (nextDay.first == today.plus(1)) "Завтра" else getDayShortName(nextDay.first)
                        views.setTextViewText(R.id.tv_next_meta, "$prefix о 8:30:")
                        views.setTextViewText(R.id.tv_next_subject, nextDay.second)
                    } else {
                        views.setTextViewText(R.id.tv_next_meta, "Розклад порожній")
                        views.setTextViewText(R.id.tv_next_subject, "Додай уроки")
                    }
                }
            }

            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun findNextSchoolDay(context: Context, startDay: DayOfWeek): Pair<DayOfWeek, String>? {
            var cursor = startDay.plus(1)
            repeat(7) {
                val subjects = getLessonsForDay(context, cursor)
                if (subjects.isNotEmpty()) {
                    return cursor to subjects.first()
                }
                cursor = cursor.plus(1)
            }
            return null
        }
    }
}
