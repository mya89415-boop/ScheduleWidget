package com.davlat.schedulewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import java.util.Calendar

class ScheduleWidgetProvider : AppWidgetProvider() {

    private data class Bell(val n: Int, val startMin: Int, val endMin: Int, val s: String, val e: String)

    private val bells = listOf(
        Bell(1, 8 * 60 + 0,   8 * 60 + 45,  "08:00", "08:45"),
        Bell(2, 8 * 60 + 50,  9 * 60 + 35,  "08:50", "09:35"),
        Bell(3, 9 * 60 + 40,  10 * 60 + 25, "09:40", "10:25"),
        Bell(4, 10 * 60 + 35, 11 * 60 + 20, "10:35", "11:20"),
        Bell(5, 11 * 60 + 25, 12 * 60 + 10, "11:25", "12:10"),
        Bell(6, 12 * 60 + 15, 13 * 60 + 0,  "12:15", "13:00"),
        Bell(7, 13 * 60 + 5,  13 * 60 + 50, "13:05", "13:50")
    )

    private val schedule = mapOf(
        Calendar.MONDAY to listOf("Классный час", "Алгебра", "Иностранный язык", "История Казахстана", "Узбекский язык", "Биология", "Физическая культура"),
        Calendar.TUESDAY to listOf("Казахский язык и литература", "Геометрия", "География", "Биология", "Узбекская литература", "Иностранный язык", "Закон и Порядок"),
        Calendar.WEDNESDAY to listOf("Русский язык и литература", "Химия", "История Казахстана", "Геометрия", "География", "Физическая культура", "Узбекский язык"),
        Calendar.THURSDAY to listOf("Русский язык и литература", "Информатика и ИИ", "Физика", "Казахский язык и литература", "Алгебра", "Основы права", "Физическая культура"),
        Calendar.FRIDAY to listOf("Алгебра", "Казахский язык и литература", "Узбекская литература", "Химия", "Физика", "Всемирная история", "Художественный труд")
    )

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) updateWidget(context, manager, id)
        scheduleNextTick(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TICK || intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            for (id in ids) updateWidget(context, manager, id)
            scheduleNextTick(context)
        }
    }

    private fun scheduleNextTick(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ScheduleWidgetProvider::class.java).apply { action = ACTION_TICK }
        val pi = PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextMin = (System.currentTimeMillis() / 60_000L + 1) * 60_000L
        am.set(AlarmManager.RTC, nextMin, pi)
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_schedule)
        val cal = Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val lessons = schedule[dow]

        val clickIntent = Intent(context, ScheduleWidgetProvider::class.java).apply { action = ACTION_TICK }
        val clickPi = PendingIntent.getBroadcast(
            context, 1, clickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, clickPi)

        if (lessons == null) {
            views.setTextViewText(R.id.tv_badge, "ВЫХОДНОЙ")
            views.setTextColor(R.id.tv_badge, Color.parseColor("#94A3B8"))
            views.setTextViewText(R.id.tv_title, "Уроков нет")
            views.setTextViewText(R.id.tv_timer, "Отдых")
            views.setTextColor(R.id.tv_timer, Color.parseColor("#94A3B8"))
            views.setTextViewText(R.id.tv_next, "Следующий: Пн, 1. Классный час (08:00)")
        } else {
            var badge = "УРОКИ ОКОНЧЕНЫ"
            var badgeColor = "#94A3B8"
            var title = "На сегодня всё"
            var timer = "✓"
            var timerColor = "#94A3B8"
            val nextDow = if (dow == Calendar.FRIDAY) Calendar.MONDAY else dow + 1
            val nextDayFirst = schedule[nextDow]?.firstOrNull() ?: "Классный час"
            var next = "Завтра 1. $nextDayFirst (08:00)"

            var found = false
            for (i in bells.indices) {
                val b = bells[i]
                if (nowMin in b.startMin until b.endMin) {
                    badge = "${b.n}-Й УРОК СЕЙЧАС"
                    badgeColor = "#38BDF8"
                    title = lessons[i]
                    timer = "До конца: ${b.endMin - nowMin} мин"
                    timerColor = "#38BDF8"
                    next = if (i + 1 < bells.size) {
                        val untilNext = bells[i + 1].startMin - nowMin
                        "Следующий: ${lessons[i + 1]} через $untilNext мин (${bells[i + 1].s})"
                    } else {
                        "Это последний урок на сегодня!"
                    }
                    found = true
                    break
                }
                if (i + 1 < bells.size) {
                    val ns = bells[i + 1].startMin
                    if (nowMin in b.endMin until ns) {
                        val untilNext = ns - nowMin
                        badge = "ПЕРЕМЕНА (${ns - b.endMin} МИН)"
                        badgeColor = "#4ADE80"
                        title = "Отдых"
                        timer = "Через $untilNext мин"
                        timerColor = "#4ADE80"
                        next = "Следующий: ${bells[i + 1].n}. ${lessons[i + 1]} (${bells[i + 1].s})"
                        found = true
                        break
                    }
                }
            }
            if (!found && nowMin < bells.first().startMin) {
                val left = bells.first().startMin - nowMin
                badge = "ДО УРОКОВ"
                badgeColor = "#FB923C"
                title = "1. ${lessons[0]}"
                timer = "Через $left мин"
                timerColor = "#FB923C"
                next = "Начало в 08:00"
            }

            views.setTextViewText(R.id.tv_badge, badge)
            views.setTextColor(R.id.tv_badge, Color.parseColor(badgeColor))
            views.setTextViewText(R.id.tv_title, title)
            views.setTextViewText(R.id.tv_timer, timer)
            views.setTextColor(R.id.tv_timer, Color.parseColor(timerColor))
            views.setTextViewText(R.id.tv_next, next)
        }

        manager.updateAppWidget(id, views)
    }

    companion object {
        private const val ACTION_TICK = "com.davlat.schedulewidget.ACTION_TICK"
    }
}
