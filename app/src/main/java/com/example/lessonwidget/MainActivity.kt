package com.example.lessonwidget

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.time.DayOfWeek

class MainActivity : AppCompatActivity() {

    private val days = DayOfWeek.entries

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val spinner = findViewById<Spinner>(R.id.sp_day)
        val etLessons = findViewById<EditText>(R.id.et_lessons)
        val btnSave = findViewById<Button>(R.id.btn_save)

        val labels = days.map { "${ScheduleWidgetProvider.getDayShortName(it)} (${it.name})" }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)

        val initialIndex = days.indexOf(DayOfWeek.THURSDAY).takeIf { it >= 0 } ?: 0
        spinner.setSelection(initialIndex)

        fun loadSelectedDay() {
            val selectedDay = days[spinner.selectedItemPosition]
            val existing = ScheduleWidgetProvider.getLessonsForDay(this, selectedDay)
            etLessons.setText(existing.joinToString("\n"))
        }

        loadSelectedDay()

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                loadSelectedDay()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        btnSave.setOnClickListener {
            val selectedDay = days[spinner.selectedItemPosition]
            val lines = etLessons.text.toString()
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            ScheduleWidgetProvider.saveLessonsForDay(this, selectedDay, lines)
            ScheduleWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "Розклад збережено та віджет оновлено", Toast.LENGTH_SHORT).show()
        }
    }
}
