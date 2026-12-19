package com.davlat.schedulewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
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

    private fun targetMillisForDayOffset(daysAhead: Int, hour: Int, minute: Int): Long {
        val target = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, daysAhead)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return target.timeInMillis
    }

    private fun startCountdown(views: RemoteViews, targetWallMs: Long, format: String, colorHex: String) {
        val remainMs = (targetWallMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val base = SystemClock.elapsedRealtime() + remainMs
        views.setTextColor(R.id.tv_timer, Color.parseColor(colorHex))
        views.setChronometerCountDown(R.id.tv_timer, true)
        views.setChronometer(R.id.tv_timer, base, format, true)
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

        when (dow) {
            Calendar.SATURDAY -> {
                val targetMs = targetMillisForDayOffset(2, 8, 0)
                views.setTextViewText(R.id.tv_badge, "СУББОТА • ВЫХОДНОЙ")
                views.setTextColor(R.id.tv_badge, Color.parseColor("#C4B5FD"))
                views.setTextViewText(R.id.tv_title, "Сидим дома, чилим 😎")
                startCountdown(views, targetMs, "До Пн: %s", "#E9D5FF")
                views.setTextViewText(R.id.tv_next, "В Пн 1-й урок: Классный час (08:00)")
            }
            Calendar.SUNDAY -> {
                val targetMs = targetMillisForDayOffset(1, 8, 0)
                views.setTextViewText(R.id.tv_badge, "ВОСКРЕСЕНЬЕ • ВЫХОДНОЙ")
                views.setTextColor(R.id.tv_badge, Color.parseColor("#FDE047"))
                views.setTextViewText(R.id.tv_title, "Чилим, но завтра уроки!")
                startCountdown(views, targetMs, "До школы: %s", "#FEF08A")
                views.setTextViewText(R.id.tv_next, "Завтра в 08:00: Классный час")
            }
            else -> {
                val todayLessons = lessons!!
                val activeBells = bells.take(todayLessons.size)
                val nextDow = if (dow == Calendar.FRIDAY) Calendar.MONDAY else dow + 1
                val nextDayFirst = schedule[nextDow]?.firstOrNull() ?: "Классный час"
                val daysToNext = if (dow == Calendar.FRIDAY) 3 else 1

                var badge = "ВСЁ, ДОМОЙ! 🏠"
                var badgeColor = "#4ADE80"
                var title = if (dow == Calendar.FRIDAY) "Пятница — отдых!" else "Уроки закончились"
                var targetMs = targetMillisForDayOffset(daysToNext, 8, 0)
                var timerFormat = if (dow == Calendar.FRIDAY) "До Пн: %s" else "До завтра: %s"
                var timerColor = "#86EFAC"
                var next = if (dow == Calendar.FRIDAY) {
                    "В Пн 1-й урок: $nextDayFirst (08:00)"
                } else {
                    "Завтра в 08:00: 1. $nextDayFirst"
                }

                var found = false

                if (nowMin in (7 * 60)..(7 * 60 + 50)) {
                    badge = "СБОРЫ В ШКОЛУ 🔥"
                    badgeColor = "#FB923C"
                    title = "На уроки быстро!"
                    targetMs = targetMillisForDayOffset(0, 8, 0)
                    timerFormat = "%s"
                    timerColor = "#FDBA74"
                    next = "1. ${todayLessons[0]} (08:00) • домой в ${activeBells.last().e}"
                    found = true
                } else if (nowMin in (7 * 60 + 51) until 8 * 60) {
                    badge = "ПОЧТИ НАЧАЛО ⚡"
                    badgeColor = "#F43F5E"
                    title = "Сейчас 1-й урок!"
                    targetMs = targetMillisForDayOffset(0, 8, 0)
                    timerFormat = "%s"
                    timerColor = "#FDA4AF"
                    next = "1. ${todayLessons[0]} (до ${activeBells[0].e})"
                    found = true
                } else if (nowMin < 7 * 60) {
                    badge = "УТРО ДО ШКОЛЫ"
                    badgeColor = "#38BDF8"
                    title = "Пока отдыхаем"
                    targetMs = targetMillisForDayOffset(0, 8, 0)
                    timerFormat = "%s"
                    timerColor = "#7DD3FC"
                    next = "В 08:00: 1. ${todayLessons[0]}"
                    found = true
                }

                if (!found) {
                    for (i in activeBells.indices) {
                        val b = activeBells[i]
                        if (nowMin in b.startMin until b.endMin) {
                            badge = "${b.n}-Й УРОК СЕЙЧАС"
                            badgeColor = "#38BDF8"
                            title = todayLessons[i]
                            targetMs = targetMillisForDayOffset(0, b.endMin / 60, b.endMin % 60)
                            timerFormat = "%s"
                            timerColor = "#7DD3FC"
                            next = if (i + 1 < activeBells.size) {
                                "Дальше: ${todayLessons[i + 1]} (${activeBells[i + 1].s}) • домой в ${activeBells.last().e}"
                            } else {
                                "Последний урок! Домой в ${b.e} 🎉"
                            }
                            found = true
                            break
                        }
                        if (i + 1 < activeBells.size) {
                            val ns = activeBells[i + 1].startMin
                            if (nowMin in b.endMin until ns) {
                                badge = "ПЕРЕМЕНА (${ns - b.endMin} МИН)"
                                badgeColor = "#4ADE80"
                                title = "Чилим до звонка"
                                targetMs = targetMillisForDayOffset(0, ns / 60, ns % 60)
                                timerFormat = "%s"
                                timerColor = "#86EFAC"
                                next = "Дальше: ${activeBells[i + 1].n}. ${todayLessons[i + 1]} (${activeBells[i + 1].s})"
                                found = true
                                break
                            }
                        }
                    }
                }

                views.setTextViewText(R.id.tv_badge, badge)
                views.setTextColor(R.id.tv_badge, Color.parseColor(badgeColor))
                views.setTextViewText(R.id.tv_title, title)
                startCountdown(views, targetMs, timerFormat, timerColor)
                views.setTextViewText(R.id.tv_next, next)
            }
        }

        manager.updateAppWidget(id, views)
    }

    companion object {
        private const val ACTION_TICK = "com.davlat.schedulewidget.ACTION_TICK"
    }
}
