package com.example.util

import com.example.data.model.AppLanguage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    fun currentDayOfWeekZeroBased(): Int {
        // Calendar.SUNDAY == 1 .. Calendar.SATURDAY == 7 -> 0..6
        return (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
    }

    fun dateKey(offsetDays: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(cal.time)
    }

    fun formattedTodayLabel(lang: AppLanguage): String {
        val locale = if (lang == AppLanguage.AR) Locale("ar", "EG") else Locale.US
        val pattern = if (lang == AppLanguage.AR) "EEEE، d MMM" else "EEEE, MMM d"
        return SimpleDateFormat(pattern, locale).format(Date())
    }

    fun formatEta(futureSeconds: Int, lang: AppLanguage): String {
        val locale = if (lang == AppLanguage.AR) Locale("ar", "EG") else Locale.US
        val etaMillis = System.currentTimeMillis() + futureSeconds.coerceAtLeast(0) * 1000L
        return SimpleDateFormat("hh:mm a", locale).format(Date(etaMillis))
    }

    fun formatCountdown(seconds: Int): String {
        val sign = if (seconds < 0) "-" else ""
        val abs = kotlin.math.abs(seconds)
        val mm = abs / 60
        val ss = abs % 60
        return String.format(Locale.US, "%s%02d:%02d", sign, mm, ss)
    }

    fun computeStreak(dateKeys: Set<String>): Int {
        if (dateKeys.isEmpty()) return 0
        var streak = 0
        var offset = if (dateKeys.contains(dateKey(0))) 0 else -1
        while (dateKeys.contains(dateKey(offset))) {
            streak++
            offset--
        }
        return streak
    }
}
