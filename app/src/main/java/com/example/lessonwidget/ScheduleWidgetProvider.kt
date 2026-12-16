package com.example.lessonwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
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
        const val KEY_TEXT_COLOR = "widget_text_color"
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
                val obj = JSONObject()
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

            views.setTextColor(R.id.widget_status_label, secondaryColor)
            views.setTextColor(R.id.widget_current_lesson, primaryColor)
            views.setTextColor(R.id.widget_check_icon, primaryColor)
            views.setTextColor(R.id.widget_next_label, secondaryColor)
            views.setTextColor(R.id.widget_next_lesson, primaryColor)
            views.setTextColor(R.id.widget_day_badge, secondaryColor)
            views.setTextColor(R.id.widget_lessons_list, primaryColor)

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
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            for (id in ids) {
                updateAppWidget(context, mgr, id)
            }
        }
    }
}
