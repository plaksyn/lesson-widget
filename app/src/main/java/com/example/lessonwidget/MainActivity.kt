package com.example.lessonwidget

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val days = listOf("MON", "TUE", "WED", "THU", "FRI")
    private val dayLabels = listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ")
    private var selectedDayIndex = 0

    private val lessonInputs = mutableListOf<EditText>()
    private val bellStartInputs = mutableListOf<EditText>()
    private val bellEndInputs = mutableListOf<EditText>()

    private var selectedTheme = "dark"
    private var selectedTextColor = "#FFFFFF"

    private val colorOptions = listOf(
        "Білий" to "#FFFFFF",
        "Блакитний" to "#5CC8FF",
        "Зелений" to "#4CE08A",
        "Жовтий" to "#FFD166",
        "Червоний" to "#FF6B6B",
        "Фіолетовий" to "#C792EA",
        "Темний (для світлої теми)" to "#111318"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(ScheduleWidgetProvider.PREFS_NAME, MODE_PRIVATE)
        selectedTheme = prefs.getString(ScheduleWidgetProvider.KEY_THEME, "dark") ?: "dark"
        selectedTextColor = prefs.getString(ScheduleWidgetProvider.KEY_TEXT_COLOR, "#FFFFFF") ?: "#FFFFFF"

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0D0F12"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 80)
        }

        fun sectionTitle(text: String) = TextView(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 32, 0, 14)
        }

        fun styledEdit(hintText: String): EditText = EditText(this).apply {
            hint = hintText
            setHintTextColor(Color.parseColor("#6E7787"))
            setTextColor(Color.WHITE)
            textSize = 15f
            setBackgroundColor(Color.parseColor("#181C22"))
            setPadding(28, 22, 28, 22)
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = 14
            layoutParams = lp
        }

        root.addView(TextView(this).apply {
            text = "Налаштування розкладу та віджета"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })

        // 1. Вибір теми та кольору тексту
        root.addView(sectionTitle("Оформлення віджета"))

        val themeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = 16
            layoutParams = lp
        }

        val darkBtn = Button(this).apply {
            text = "Чорна тема"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 10
            }
        }
        val lightBtn = Button(this).apply {
            text = "Біла тема"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 10
            }
        }

        fun refreshThemeButtons() {
            val isDark = selectedTheme == "dark"
            darkBtn.setBackgroundColor(Color.parseColor(if (isDark) "#2B6CB0" else "#1E242D"))
            darkBtn.setTextColor(Color.WHITE)
            lightBtn.setBackgroundColor(Color.parseColor(if (!isDark) "#2B6CB0" else "#1E242D"))
            lightBtn.setTextColor(Color.WHITE)
        }

        darkBtn.setOnClickListener {
            selectedTheme = "dark"
            if (selectedTextColor == "#111318") selectedTextColor = "#FFFFFF"
            refreshThemeButtons()
        }
        lightBtn.setOnClickListener {
            selectedTheme = "light"
            if (selectedTextColor == "#FFFFFF") selectedTextColor = "#111318"
            refreshThemeButtons()
        }
        refreshThemeButtons()

        themeRow.addView(darkBtn)
        themeRow.addView(lightBtn)
        root.addView(themeRow)

        val colorBtn = Button(this).apply {
            text = "Колір тексту: ${colorOptions.firstOrNull { it.second.equals(selectedTextColor, true) }?.first ?: selectedTextColor}"
            setBackgroundColor(Color.parseColor("#1E242D"))
            setTextColor(Color.WHITE)
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = 12
            layoutParams = lp
            setOnClickListener {
                val names = colorOptions.map { it.first }.toTypedArray()
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Обери колір тексту")
                    .setItems(names) { _, which ->
                        val chosen = colorOptions[which]
                        selectedTextColor = chosen.second
                        text = "Колір тексту: ${chosen.first}"
                    }
                    .show()
            }
        }
        root.addView(colorBtn)

        // 2. Уроки по днях
        root.addView(sectionTitle("Уроки по днях тижня"))

        val daysRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = 16
            layoutParams = lp
        }

        val dayButtons = mutableListOf<Button>()

        fun loadLessonsIntoFields(dayIdx: Int) {
            val existing = ScheduleWidgetProvider.loadLessonsForDay(this, days[dayIdx])
            for (i in 0 until 8) {
                lessonInputs[i].setText(existing.getOrNull(i) ?: "")
            }
        }

        fun selectDay(idx: Int) {
            selectedDayIndex = idx
            dayButtons.forEachIndexed { i, b ->
                b.setBackgroundColor(Color.parseColor(if (i == idx) "#2B6CB0" else "#1E242D"))
                b.setTextColor(Color.WHITE)
            }
            loadLessonsIntoFields(idx)
        }

        dayLabels.forEachIndexed { idx, label ->
            val btn = Button(this).apply {
                text = label
                minWidth = 0
                minimumWidth = 0
                setPadding(12, 16, 12, 16)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = 8
                }
                setOnClickListener { selectDay(idx) }
            }
            dayButtons.add(btn)
            daysRow.addView(btn)
        }
        root.addView(daysRow)

        for (i in 0 until 8) {
            val ed = styledEdit("${i + 1}-й урок (залиш пустим, якщо нема)")
            lessonInputs.add(ed)
            root.addView(ed)
        }

        // 3. Розклад дзвінків
        root.addView(sectionTitle("Розклад дзвінків (ГГ:ХХ)"))
        val bells = ScheduleWidgetProvider.loadBells(this)

        for (i in 0 until 8) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                lp.bottomMargin = 10
                layoutParams = lp
            }

            val lbl = TextView(this).apply {
                text = "${i + 1}:"
                setTextColor(Color.parseColor("#C2CAD6"))
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(70, ViewGroup.LayoutParams.WRAP_CONTENT)
            }

            val startEd = EditText(this).apply {
                setText(bells.getOrNull(i)?.first ?: "08:30")
                setTextColor(Color.WHITE)
                textSize = 14f
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#181C22"))
                setPadding(16, 16, 16, 16)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val dash = TextView(this).apply {
                text = "—"
                setTextColor(Color.parseColor("#C2CAD6"))
                setPadding(16, 0, 16, 0)
            }

            val endEd = EditText(this).apply {
                setText(bells.getOrNull(i)?.second ?: "09:15")
                setTextColor(Color.WHITE)
                textSize = 14f
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#181C22"))
                setPadding(16, 16, 16, 16)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            bellStartInputs.add(startEd)
            bellEndInputs.add(endEd)

            row.addView(lbl)
            row.addView(startEd)
            row.addView(dash)
            row.addView(endEd)
            root.addView(row)
        }

        // 4. Збереження
        val saveBtn = Button(this).apply {
            text = "Зберегти та оновити віджет"
            setBackgroundColor(Color.parseColor("#2E8540"))
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(24, 28, 24, 28)
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = 28
            layoutParams = lp
            setOnClickListener {
                val lessonsToSave = lessonInputs.map { it.text.toString().trim() }.filter { it.isNotEmpty() }
                ScheduleWidgetProvider.saveLessonsForDay(this@MainActivity, days[selectedDayIndex], lessonsToSave)

                val bellsToSave = (0 until 8).map { idx ->
                    val s = bellStartInputs[idx].text.toString().trim().ifEmpty { "08:30" }
                    val e = bellEndInputs[idx].text.toString().trim().ifEmpty { "09:15" }
                    s to e
                }
                ScheduleWidgetProvider.saveBells(this@MainActivity, bellsToSave)

                prefs.edit()
                    .putString(ScheduleWidgetProvider.KEY_THEME, selectedTheme)
                    .putString(ScheduleWidgetProvider.KEY_TEXT_COLOR, selectedTextColor)
                    .apply()

                ScheduleWidgetProvider.updateAllWidgets(this@MainActivity)
                Toast.makeText(this@MainActivity, "Збережено! Віджет оновлено.", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(saveBtn)

        selectDay(0)
        scroll.addView(root)
        setContentView(scroll)
    }
}
