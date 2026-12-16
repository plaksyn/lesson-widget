package com.example.lessonwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import org.json.JSONArray
import java.util.Calendar

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val PREFS_NAME = "lesson_widget_prefs"
        const val KEY_THEME = "widget_theme" // "dark" | "light"
        const val KEY_TEXT_COLOR = "widget_text_color" // hex string, e.g. "#FFFFFF"
        const val KEY_BELLS_JSON = "bells_json"
        const val KEY_LESSONS_PREFIX = "lessons_day_"

        private val DAY_KEYS = listOf("MON", "TUE", "WED", "THU", "FRI")
        private val DAY_SHORT_UA = mapOf(
            "MON" to "ПН",
            "TUE" to "ВТ",
            "WED" to "СР",
            "THU" to "ЧТ",
            "FRI" to "ПТ"
        )
        private val DAY_NEXT_UA = mapOf(
            "MON" to "У понеділок",
            "TUE" to "У вівторок",
            "WED" to "У середу",
            "THU" to "У четвер",
            "FRI" to "У п'ятницю"
        )

        fun defaultBells(): List<Pair<String, String>> = listOf(
            "08:30" to "09:15",
            "09:25" to "10:10",
            "10:20" to "11:05",
            "11:25" to "12:10",
            "12:20" to "13:05",
            "13:15" to "14:00",
            "14:10" to "14:55",
            "15:05" to "15:50"
        )

        fun loadBells(context: Context): List<Pair<String, String>> {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_BELLS_JSON, null) ?: return defaultBells()
            return try {
                val arr = JSONArray(raw)
                val list = mutableListOf<Pair<String, String>>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    list.add(obj.optString("start", "08:30") to obj.optString("end", "09:15"))
                }
                if (list.isEmpty()) defaultBells() else list
            } catch (_: Exception) {
                defaultBells()
            }
        }

        fun saveBells(context: Context, bells: List<Pair<String, String>>) {
            val arr = JSONArray()
            for ((start, end) in bells) {
                val obj = org.json.JSONObject()
                obj.put("start", start.trim())
                obj.put("end", end.trim())
                arr.put(obj)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_BELLS_JSON, arr.toString())
                .apply()
        }

        fun loadLessonsForDay(context: Context, dayKey: String): List<String> {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_LESSONS_PREFIX + dayKey, null)
            if (raw != null) {
                return try {
                    val arr = JSONArray(raw)
                    val list = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i, "").trim()
                        if (item.isNotEmpty()) list.add(item)
                    }
                    list
                } catch (_: Exception) {
                    emptyList()
                }
            }
            // Стартовий розклад за замовчуванням (можна змінити в додатку)
            return when (dayKey) {
                "MON" -> listOf("Українська мова", "Алгебра", "Фізика", "Історія України", "Англійська мова", "Фізкультура")
                "TUE" -> listOf("Геометрія", "Біологія", "Українська література", "Інформатика", "Англійська мова", "Хімія")
                "WED" -> listOf("Алгебра", "Географія", "Зарубіжна література", "Українська мова", "Мистецтво", "Фізкультура")
                "THU" -> listOf("Фізика", "Всесвітня історія", "Геометрія", "Англійська мова", "Трудове навчання", "Основи здоров'я")
                "FRI" -> listOf("Українська мова", "Алгебра", "Біологія", "Географія", "Фізкультура")
                else -> emptyList()
            }
        }

        fun saveLessonsForDay(context: Context, dayKey: String, lessons: List<String>) {
            val arr = JSONArray()
            for (lesson in lessons) {
                val clean = lesson.trim()
                if (clean.isNotEmpty()) arr.put(clean)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LESSONS_PREFIX + dayKey, arr.toString())
                .apply()
        }

        private fun parseMinutes(hhmm: String): Int? {
            val parts = hhmm.trim().split(":")
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return h * 60 + m
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val theme = prefs.getString(KEY_THEME, "dark") ?: "dark"
            val textColorHex = prefs.getString(KEY_TEXT_COLOR, "#FFFFFF") ?: "#FFFFFF"
            val primaryColor = try {
                Color.parseColor(textColorHex)
            } catch (_: Exception) {
                if (theme == "light") Color.parseColor("#111318") else Color.WHITE
            }
            val secondaryColor = if (theme == "light") {
                Color.parseColor("#4B5565")
            } else {
                Color.parseColor("#C2CAD6")
            }

            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (theme == "light") R.drawable.widget_bg_light else R.drawable.widget_bg_dark
            )

            val cal = Calendar.getInstance()
            val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)

            val currentDayIndex = when (dayOfWeek) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                else -> -1
            }

            val displayDayIndex = if (currentDayIndex >= 0) currentDayIndex else 0
            val displayDayKey = DAY_KEYS[displayDayIndex]
            val lessons = loadLessonsForDay(context, displayDayKey)
            val bells = loadBells(context)

            var activeLesson: String? = null
            var nextLesson: String? = null
            var nextTimeText = ""

            if (currentDayIndex >= 0 && lessons.isNotEmpty()) {
                for (i in lessons.indices) {
                    val bell = bells.getOrNull(i)
                    val startMin = bell?.let { parseMinutes(it.first) }
                    val endMin = bell?.let { parseMinutes(it.second) }
                    if (startMin != null && endMin != null) {
                        if (nowMinutes in startMin until endMin) {
                            activeLesson = lessons[i]
                            if (i + 1 < lessons.size) {
                                nextLesson = lessons[i + 1]
                                val nextStart = bells.getOrNull(i + 1)?.first ?: ""
                                nextTimeText = if (nextStart.isNotEmpty()) "Наступний о $nextStart:" else "Далі:"
                            }
                            break
                        } else if (nowMinutes < startMin && nextLesson == null) {
                            nextLesson = lessons[i]
                            nextTimeText = "О ${bell.first}:"
                        }
                    }
                }
            }

            if (activeLesson != null) {
                views.setTextViewText(R.id.widget_status_label, "ЗАРАЗ УРОК")
                views.setTextViewText(R.id.widget_current_lesson, activeLesson)
                if (nextLesson != null) {
                    views.setTextViewText(R.id.widget_next_label, nextTimeText)
                    views.setTextViewText(R.id.widget_next_lesson, nextLesson)
                } else {
                    views.setTextViewText(R.id.widget_next_label, "Останній урок")
                    views.setTextViewText(R.id.widget_next_lesson, "Після — додому")
                }
            } else {
                views.setTextViewText(R.id.widget_status_label, "УРОКИ ЗАКІНЧИЛИСЬ")
                views.setTextViewText(R.id.widget_current_lesson, "|| Уроків немає")

                if (currentDayIndex >= 0 && nextLesson != null) {
                    views.setTextViewText(R.id.widget_next_label, nextTimeText)
                    views.setTextViewText(R.id.widget_next_lesson, nextLesson)
                } else {
                    val nextDayIndex = (displayDayIndex + 1) % DAY_KEYS.size
                    val nextDayKey = DAY_KEYS[nextDayIndex]
                    val nextDayLessons = loadLessonsForDay(context, nextDayKey)
                    val firstBell = bells.firstOrNull()?.first ?: "08:30"
                    val prefix = if (currentDayIndex == 4 || currentDayIndex == -1) {
                        "ПН о $firstBell:"
                    } else {
                        "Завтра о $firstBell:"
                    }
                    views.setTextViewText(R.id.widget_next_label, prefix)
                    views.setTextViewText(
                        R.id.widget_next_lesson,
                        nextDayLessons.firstOrNull() ?: DAY_NEXT_UA[nextDayKey].orEmpty()
                    )
                }
            }

            views.setTextViewText(R.id.widget_day_badge, DAY_SHORT_UA[displayDayKey] ?: "СР")
            val numbered = if (lessons.isEmpty()) {
                "Уроків не додано"
            } else {
                lessons.mapIndexed { idx, title -> "${idx + 1}. $title" }.joinToString("\n")
            }
            views.setTextViewText(R.id.widget_lessons_list, numbered)

            // Застосовуємо вибраний колір тексту та тему
            views.setTextColor(R.id.widget_status_label, secondaryColor)
            views.setTextColor(R.id.widget_current_lesson, primaryColor)
            views.setTextColor(R.id.widget_check_icon, primaryColor)
            views.setTextColor(R.id.widget_next_label, secondaryColor)
            views.setTextColor(R.id.widget_next_lesson, primaryColor)
            views.setTextColor(R.id.widget_day_badge, primaryColor)
            views.setTextColor(R.id.widget_lessons_list, primaryColor)

            // Клік по віджету відкриває налаштування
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

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(android.content.ComponentName(context, ScheduleWidgetProvider::class.java))
            for (id in ids) {
                updateAppWidget(context, mgr, id)
            }
        }
    }
}package com.example.lessonwidget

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
