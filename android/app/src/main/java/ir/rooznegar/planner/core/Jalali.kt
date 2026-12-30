package ir.rooznegar.planner.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
)

object Jalali {
    private val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097,
        2192, 2262, 2324, 2394, 2456, 3178
    )

    val monthNames = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    val monthNamesEn = arrayOf(
        "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand"
    )

    val weekdayFull = arrayOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه"
    )

    val weekdayFullEn = arrayOf(
        "Saturday", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday"
    )

    val weekdayShort = arrayOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    val weekdayShortEn = arrayOf("Sa", "Su", "Mo", "Tu", "We", "Th", "Fr")

    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    private fun div(a: Int, b: Int): Int = a / b
    private fun mod(a: Int, b: Int): Int = a - (a / b) * b

    private data class JalCalResult(val leap: Int, val gy: Int, val march: Int)

    private fun jalCal(jy: Int): JalCalResult {
        if (jy < -61 || jy >= 3178) {
            throw IllegalArgumentException("Jalali year out of supported range: $jy")
        }
        val bl = breaks.size
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0

        for (i in 1 until bl) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ = leapJ + div(jump, 33) * 8 + div(mod(jump, 33), 4)
            jp = jm
        }
        var n = jy - jp
        leapJ = leapJ + div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) {
            leapJ += 1
        }
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) {
            n = n - jump + div(jump + 4, 33) * 33
        }
        var leap = mod(mod(n + 1, 33) - 1, 4)
        if (leap == -1) leap = 4
        return JalCalResult(leap, gy, march)
    }

    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) +
            div(153 * mod(gm + 9, 12) + 2, 5) +
            gd - 34840408
        d = d - div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) + 752
        return d
    }

    private fun d2g(jdn: Int): Triple<Int, Int, Int> {
        var j = 4 * jdn + 139361631
        j = j + div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908
        val i = div(mod(j, 1461), 4) * 5 + 308
        val gd = div(mod(i, 153), 5) + 1
        val gm = mod(div(i, 153), 12) + 1
        val gy = div(j, 1461) - 100100 + div(8 - gm, 6)
        return Triple(gy, gm, gd)
    }

    private fun j2d(jy: Int, jm: Int, jd: Int): Int {
        val r = jalCal(jy)
        return g2d(r.gy, 3, r.march) + (jm - 1) * 31 - div(jm, 7) * (jm - 7) + jd - 1
    }

    private fun d2j(jdn: Int): JalaliDate {
        val (gy, _, _) = d2g(jdn)
        var jy = gy - 621
        val r = jalCal(jy)
        val jdn1f = g2d(gy, 3, r.march)
        var k = jdn - jdn1f
        if (k >= 0) {
            if (k <= 185) {
                return JalaliDate(jy, 1 + div(k, 31), mod(k, 31) + 1)
            }
            k -= 186
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        return JalaliDate(jy, 7 + div(k, 30), mod(k, 30) + 1)
    }

    fun isLeapYear(jy: Int): Boolean = jalCal(jy).leap == 0

    fun monthLength(jy: Int, jm: Int): Int = when {
        jm <= 6 -> 31
        jm <= 11 -> 30
        isLeapYear(jy) -> 30
        else -> 29
    }

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun parseIso(iso: String): Calendar {
        val fallback = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!isValidIsoDate(iso)) return fallback
        return try {
            val parts = iso.split("-")
            val cal = Calendar.getInstance()
            cal.isLenient = false
            cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), 12, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis // force strict validation
            cal
        } catch (_: Exception) {
            fallback
        }
    }

    fun formatIso(cal: Calendar): String {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    fun isValidIsoDate(iso: String): Boolean {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(iso)) return false
        val parts = iso.split("-")
        val y = parts[0].toIntOrNull() ?: return false
        val m = parts[1].toIntOrNull() ?: return false
        val d = parts[2].toIntOrNull() ?: return false
        if (y !in 600..3700 || m !in 1..12 || d !in 1..31) return false
        return try {
            val cal = Calendar.getInstance()
            cal.isLenient = false
            cal.set(y, m - 1, d, 12, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.get(Calendar.YEAR) == y && cal.get(Calendar.MONTH) == m - 1 && cal.get(Calendar.DAY_OF_MONTH) == d
        } catch (_: Exception) {
            false
        }
    }

    fun addDaysIso(iso: String, days: Int): String {
        val cal = parseIso(iso)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return formatIso(cal)
    }

    fun isoToJalali(iso: String): JalaliDate {
        val cal = parseIso(iso)
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        return d2j(g2d(gy, gm, gd))
    }

    fun jalaliToIso(jy: Int, jm: Int, jd: Int): String {
        val (gy, gm, gd) = d2g(j2d(jy, jm, jd))
        return String.format(Locale.US, "%04d-%02d-%02d", gy, gm, gd)
    }

    /** 0 = Saturday .. 6 = Friday */
    fun getIranianWeekday(iso: String): Int {
        val cal = parseIso(iso)
        // Calendar.SUNDAY=1 .. SATURDAY=7 -> shift so SATURDAY=0
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return dow % 7
    }

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in input) {
            if (c in '0'..'9') sb.append(persianDigits[c - '0']) else sb.append(c)
        }
        return sb.toString()
    }

    fun toPersianDigits(value: Int): String = toPersianDigits(value.toString())

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in input) {
            when (c) {
                in '۰'..'۹' -> sb.append(('0' + (c - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (c - '٠')))
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    fun formatFull(iso: String, isRtl: Boolean): String {
        val j = isoToJalali(iso)
        val wdIdx = getIranianWeekday(iso)
        return if (!isRtl) {
            "${weekdayFullEn[wdIdx]}, ${j.day} ${monthNamesEn[j.month - 1]} ${j.year}"
        } else {
            "${weekdayFull[wdIdx]}، ${toPersianDigits(j.day)} ${monthNames[j.month - 1]} ${toPersianDigits(j.year)}"
        }
    }

    fun formatShort(iso: String, isRtl: Boolean): String {
        val j = isoToJalali(iso)
        return if (!isRtl) {
            "${j.day} ${monthNamesEn[j.month - 1]} ${j.year}"
        } else {
            "${toPersianDigits(j.day)} ${monthNames[j.month - 1]} ${toPersianDigits(j.year)}"
        }
    }

    fun formatMonthTitle(jy: Int, jm: Int, isRtl: Boolean): String {
        return if (!isRtl) "${monthNamesEn[jm - 1]} $jy"
        else "${monthNames[jm - 1]} ${toPersianDigits(jy)}"
    }

    fun getRelativeLabel(iso: String, isRtl: Boolean): String? {
        val today = todayIso()
        return when (iso) {
            today -> if (isRtl) "امروز" else "Today"
            addDaysIso(today, 1) -> if (isRtl) "فردا" else "Tomorrow"
            addDaysIso(today, -1) -> if (isRtl) "دیروز" else "Yesterday"
            else -> null
        }
    }

    fun shiftMonth(jy: Int, jm: Int, delta: Int): Pair<Int, Int> {
        var y = jy
        var m = jm + delta
        while (m > 12) {
            m -= 12
            y += 1
        }
        while (m < 1) {
            m += 12
            y -= 1
        }
        return y to m
    }

    fun buildBackupFileName(): String {
        val j = isoToJalali(todayIso())
        return String.format(Locale.US, "rooznegar-backup-%04d-%02d-%02d.json", j.year, j.month, j.day)
    }

    fun weekStartIso(iso: String): String = addDaysIso(iso, -getIranianWeekday(iso))

    fun jalaliMonthKey(iso: String): String {
        val j = isoToJalali(iso)
        return String.format(Locale.US, "%04d-%02d", j.year, j.month)
    }
}
