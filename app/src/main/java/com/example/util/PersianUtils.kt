package com.example.util

import java.util.Calendar
import java.util.concurrent.TimeUnit

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    fun monthName(): String = jalaliMonthNames.getOrElse(month - 1) { "" }

    fun formattedShort(): String =
        "${toPersianDigits(year.toString())}/${toPersianDigits(month.toString().padStart(2, '0'))}/${toPersianDigits(day.toString().padStart(2, '0'))}"

    fun formattedLong(): String =
        "${toPersianDigits(day.toString())} ${monthName()} ${toPersianDigits(year.toString())}"

    fun formattedDayMonth(): String =
        "${toPersianDigits(day.toString())} ${monthName()}"
}

private val jalaliMonthNames = listOf(
    "فروردین", "اردیبهشت", "خرداد",
    "تیر", "مرداد", "شهریور",
    "مهر", "آبان", "آذر",
    "دی", "بهمن", "اسفند",
)

private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

fun toPersianDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
        if (ch in '0'..'9') {
            sb.append(persianDigits[ch - '0'])
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

fun toEnglishDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            in '۰'..'۹' -> sb.append((ch - '۰' + '0'.code).toChar())
            in '٠'..'٩' -> sb.append((ch - '٠' + '0'.code).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun formatPersianNumber(value: Long): String {
    val raw = value.toString()
    val neg = raw.startsWith("-")
    val digits = if (neg) raw.substring(1) else raw
    val grouped = StringBuilder()
    var count = 0
    for (i in digits.length - 1 downTo 0) {
        if (count > 0 && count % 3 == 0) grouped.append('٬')
        grouped.append(digits[i])
        count++
    }
    val res = grouped.reverse().toString()
    return toPersianDigits(if (neg) "-$res" else res)
}

fun formatPersianTime(hour: Int, minute: Int): String {
    val h = hour.coerceIn(0, 23).toString().padStart(2, '0')
    val m = minute.coerceIn(0, 59).toString().padStart(2, '0')
    return toPersianDigits("$h:$m")
}

fun persianWeekdayName(epochMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> "شنبه"
        Calendar.SUNDAY -> "یکشنبه"
        Calendar.MONDAY -> "دوشنبه"
        Calendar.TUESDAY -> "سه‌شنبه"
        Calendar.WEDNESDAY -> "چهارشنبه"
        Calendar.THURSDAY -> "پنجشنبه"
        Calendar.FRIDAY -> "جمعه"
        else -> ""
    }
}

fun formatFullPersianDate(epochMillis: Long): String {
    val weekday = persianWeekdayName(epochMillis)
    val jalali = epochMillisToJalali(epochMillis)
    return "$weekday ${jalali.formattedLong()}"
}

fun epochMillisToJalali(epochMillis: Long): JalaliDate {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return gregorianToJalali(
        gy = cal.get(Calendar.YEAR),
        gm = cal.get(Calendar.MONTH) + 1,
        gd = cal.get(Calendar.DAY_OF_MONTH),
    )
}

// Standard Kazimierz M. Borkowski / jalaali conversion algorithm
fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
    val gDM = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
        ((gy2 + 399) / 400) + gd + gDM[gm - 1]
    var jy = -1595 + 33 * (days / 12053)
    days %= 12053
    jy += 4 * (days / 1461)
    days %= 1461
    if (days > 365) {
        jy += (days - 1) / 365
        days = (days - 1) % 365
    }
    val jm: Int
    val jd: Int
    if (days < 186) {
        jm = 1 + (days / 31)
        jd = 1 + (days % 31)
    } else {
        jm = 7 + ((days - 186) / 30)
        jd = 1 + ((days - 186) % 30)
    }
    return JalaliDate(year = jy, month = jm, day = jd)
}

fun daysUntilEpoch(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Long {
    val startOfNow = startOfDayMillis(nowMillis)
    val startOfTarget = startOfDayMillis(targetMillis)
    return TimeUnit.MILLISECONDS.toDays(startOfTarget - startOfNow)
}

fun startOfDayMillis(epochMillis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = epochMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun relativeDueLabel(dueDateMillis: Long, nowMillis: Long = System.currentTimeMillis()): Pair<String, Boolean> {
    if (dueDateMillis <= 0L) return "بدون سررسید" to false
    val diff = daysUntilEpoch(dueDateMillis, nowMillis)
    return when {
        diff < 0L -> "${formatPersianNumber(-diff)} روز از موعد گذشته" to true
        diff == 0L -> "سررسید امروز است" to true
        diff == 1L -> "فردا" to false
        diff <= 7L -> "${formatPersianNumber(diff)} روز مانده" to false
        else -> epochMillisToJalali(dueDateMillis).formattedLong() to false
    }
}

fun addDaysToToday(days: Int): Long {
    val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, days)
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun getPersianGreeting(nowMillis: Long = System.currentTimeMillis()): String {
    val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "صبح بخیر"
        in 12..16 -> "ظهر بخیر"
        in 17..20 -> "عصر بخیر"
        else -> "شب بخیر"
    }
}
