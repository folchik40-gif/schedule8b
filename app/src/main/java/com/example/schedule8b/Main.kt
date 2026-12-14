package com.example.schedule8b

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import java.util.Calendar
import kotlin.math.min

data class Bell(val num: Int, val start: String, val end: String)
data class Lesson(val num: Int, val subject: String)

object ScheduleData {
    val bells = listOf(
        Bell(0, "08:15", "08:55"),
        Bell(1, "09:00", "09:40"),
        Bell(2, "09:45", "10:25"),
        Bell(3, "10:40", "11:20"),
        Bell(4, "11:30", "12:10"),
        Bell(5, "12:20", "13:00"),
        Bell(6, "13:05", "13:45"),
        Bell(7, "13:55", "14:35")
    )

    val schedule: Map<Int, List<Lesson>> = mapOf(
        1 to listOf(
            Lesson(0, "Вероятность и статистика"),
            Lesson(1, "История"),
            Lesson(2, "Труд"),
            Lesson(3, "Русский язык"),
            Lesson(4, "Английский язык"),
            Lesson(5, "Алгебра")
        ),
        2 to listOf(
            Lesson(1, "Химия"),
            Lesson(2, "Русский язык"),
            Lesson(3, "География"),
            Lesson(4, "Литература"),
            Lesson(5, "ОБЗР"),
            Lesson(6, "Геометрия"),
            Lesson(7, "Физкультура")
        ),
        3 to listOf(
            Lesson(1, "Русский язык"),
            Lesson(2, "Литература"),
            Lesson(3, "Английский язык"),
            Lesson(4, "История"),
            Lesson(5, "Алгебра"),
            Lesson(6, "Химия"),
            Lesson(7, "Информатика")
        ),
        4 to listOf(
            Lesson(0, "Россия — мои горизонты"),
            Lesson(1, "Биология"),
            Lesson(2, "География"),
            Lesson(3, "Родной язык"),
            Lesson(4, "Геометрия"),
            Lesson(5, "История"),
            Lesson(6, "Музыка"),
            Lesson(7, "Физика")
        ),
        5 to listOf(
            Lesson(1, "Информатика"),
            Lesson(2, "Биология"),
            Lesson(3, "Английский язык"),
            Lesson(4, "Физкультура"),
            Lesson(5, "Физика"),
            Lesson(6, "Алгебра")
        )
    )

    val dayNames = listOf("Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")
    val emojis = mapOf(
        "Вероятность и статистика" to "🎲", "История" to "🏛️", "Труд" to "🛠️",
        "Русский язык" to "📖", "Английский язык" to "🇬🇧", "Алгебра" to "🧮",
        "Химия" to "🧪", "География" to "🌍", "Литература" to "📚", "ОБЗР" to "🛡️",
        "Геометрия" to "📏", "Физкультура" to "🏃", "Информатика" to "💻",
        "Россия — мои горизонты" to "🇷🇺", "Биология" to "🧬", "Родной язык" to "🗣️",
        "Музыка" to "🎵", "Физика" to "⚛️"
    )

    fun bell(num: Int): Bell? = bells.find { it.num == num }
    fun parseTime(str: String): Int {
        val (h, m) = str.split(":").map { it.toInt() }
        return h * 60 + m
    }
    fun nextSchoolDay(fromDay: Int): Int {
        var d = fromDay + 1
        repeat(7) {
            val norm = ((d - 1) % 7) + 1
            if (!schedule[norm].isNullOrEmpty()) return norm
            d++
        }
        return 1
    }
}

object WidgetRenderer {
    fun render(context: Context, w: Int = 960, h: Int = 440): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111115") }
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 40f, 40f, bgPaint)

        val cal = Calendar.getInstance()
        val isoDay = if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) 7 else cal.get(Calendar.DAY_OF_WEEK) - 1
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val today = ScheduleData.schedule[isoDay].orEmpty()
        var mode = "done"
        var displayDay = isoDay
        var nextLesson: Lesson? = null
        var countdown = 0
        var header = "На сегодня всё"
        var rightList: List<Lesson> = emptyList()

        val last = today.lastOrNull()
        if (last != null) {
            val lastBell = ScheduleData.bell(last.num)
            if (lastBell != null && nowMin < ScheduleData.parseTime(lastBell.end)) {
                mode = "active"
                displayDay = isoDay
                rightList = today
                for (l in today) {
                    val b = ScheduleData.bell(l.num) ?: continue
                    val s = ScheduleData.parseTime(b.start)
                    val e = ScheduleData.parseTime(b.end)
                    if (nowMin < s) {
                        nextLesson = l; countdown = s - nowMin; header = "Скоро начнётся"; break
                    } else if (nowMin in s..e) {
                        nextLesson = l; countdown = e - nowMin; header = "Идёт сейчас"; break
                    }
                }
            }
        }

        var progress = 0.05f
        if (mode == "done") {
            displayDay = ScheduleData.nextSchoolDay(isoDay)
            rightList = ScheduleData.schedule[displayDay].orEmpty()
            val first = rightList.firstOrNull()
            val firstBell = first?.let { ScheduleData.bell(it.num) }
            if (first != null && firstBell != null) {
                nextLesson = first
                var daysDiff = displayDay - isoDay
                if (daysDiff <= 0) daysDiff += 7
                countdown = (daysDiff - 1) * 1440 + (1440 - nowMin) + ScheduleData.parseTime(firstBell.start)
                progress = min(1f, countdown / (12f * 60f))
            }
        } else if (nextLesson != null) {
            val b = ScheduleData.bell(nextLesson.num)
            if (b != null) {
                val s = ScheduleData.parseTime(b.start)
                val e = ScheduleData.parseTime(b.end)
                progress = if (nowMin in s..e) {
                    ((nowMin - s).toFloat() / (e - s)).coerceIn(0.05f, 1f)
                } else min(1f, countdown / 60f)
            }
        }

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF9F0A"); textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val suffix = if (mode == "done") "СЛЕДУЮЩИЙ ДЕНЬ" else "СЕГОДНЯ"
        c.drawText("${ScheduleData.dayNames[displayDay].uppercase()} • $suffix", 40f, 52f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(header, 40f, 116f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#98989F"); textSize = 24f
        }
        val subText = when {
            nextLesson == null -> ""
            mode == "active" -> "Сейчас/Далее: ${nextLesson.subject}"
            else -> "Следующий: ${nextLesson.subject}"
        }
        c.drawText(ellipsize(subText, 38), 40f, 156f, subPaint)

        val cx = 125f; val cy = 310f; val radius = 58f; val stroke = 14f
        val ringBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = Color.parseColor("#2C2C2E"); strokeWidth = stroke
        }
        c.drawCircle(cx, cy, radius, ringBg)

        val ringFg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = Color.parseColor("#34C759")
            strokeWidth = stroke; strokeCap = Paint.Cap.ROUND
        }
        c.drawArc(RectF(cx - radius, cy - radius, cx + radius, cy + radius),
            -90f, 360f * progress.coerceIn(0.03f, 1f), false, ringFg)

        val ringText = if (countdown >= 60) "${countdown / 60}ч" else "${countdown}м"
        val ringTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 32f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(ringText, cx, cy + 11f, ringTextPaint)

        val cdLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#98989F"); textSize = 22f
        }
        c.drawText(if (mode == "active") "До конца/начала" else "До начала", 210f, 290f, cdLabel)

        val cdVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(formatDuration(countdown), 210f, 334f, cdVal)

        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1D1D6"); textSize = 26f
        }
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#34C759"); textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        var y = 85f
        rightList.take(7).forEach { lesson ->
            val emoji = ScheduleData.emojis[lesson.subject] ?: "📘"
            val b = ScheduleData.bell(lesson.num)
            val time = b?.start ?: ""
            val isHighlight = lesson == nextLesson
            val line = "$emoji ${ellipsize(lesson.subject, 20)}  $time"
            c.drawText(line, 520f, y, if (isHighlight) activePaint else itemPaint)
            y += 48f
        }
        return bmp
    }

    private fun ellipsize(s: String, max: Int): String =
        if (s.length <= max) s else s.take(max - 1) + "…"

    private fun formatDuration(mins: Int): String {
        val m = mins.coerceAtLeast(0)
        val h = m / 60; val rem = m % 60
        return if (h > 0) "${h}ч ${rem}м" else "${rem}м"
    }
}

class ScheduleWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
        scheduleAlarm(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH || intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            ids.forEach { updateWidget(context, manager, it) }
            scheduleAlarm(context)
        }
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_layout)
        views.setImageViewBitmap(R.id.widget_image, WidgetRenderer.render(context))
        val refreshIntent = Intent(context, ScheduleWidgetProvider::class.java).apply {
            action = ACTION_REFRESH
        }
        val pi = PendingIntent.getBroadcast(context, 0, refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.widget_image, pi)
        manager.updateAppWidget(id, views)
    }

    private fun scheduleAlarm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
            action = ACTION_REFRESH
        }
        val pi = PendingIntent.getBroadcast(context, 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.setInexactRepeating(AlarmManager.RTC,
            System.currentTimeMillis() + 60_000, 60_000, pi)
    }

    companion object {
        const val ACTION_REFRESH = "com.example.schedule8b.ACTION_REFRESH"
    }
}

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111115"))
            setPadding(48, 64, 48, 48)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        root.addView(TextView(this).apply {
            text = "Виджет расписания 8 «Б»"
            textSize = 22f
            setTextColor(Color.WHITE)
        })

        root.addView(ImageView(this).apply {
            setImageBitmap(WidgetRenderer.render(this@MainActivity))
            adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        })

        root.addView(TextView(this).apply {
            text = "Добавь виджет на рабочий стол:\nЗажми пустое место → Виджеты → «Расписание 8Б» (4×2).\n\nНажми на виджет на экране, чтобы обновить время."
            textSize = 15f
            setTextColor(Color.parseColor("#98989F"))
            setPadding(0, 24, 0, 24)
        })

        root.addView(Button(this).apply {
            text = "Обновить виджет"
            setOnClickListener {
                sendBroadcast(Intent(this@MainActivity, ScheduleWidgetProvider::class.java).apply {
                    action = ScheduleWidgetProvider.ACTION_REFRESH
                })
                Toast.makeText(this@MainActivity, "Виджет обновлён", Toast.LENGTH_SHORT).show()
            }
        })

        setContentView(root)
    }
}
