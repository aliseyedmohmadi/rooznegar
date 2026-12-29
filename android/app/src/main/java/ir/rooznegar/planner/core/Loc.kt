package ir.rooznegar.planner.core

import androidx.compose.ui.unit.LayoutDirection

object Loc {
    fun isRtl(lang: String): Boolean = lang != "en"

    fun layoutDirection(lang: String): LayoutDirection =
        if (isRtl(lang)) LayoutDirection.Rtl else LayoutDirection.Ltr

    fun t(lang: String, fa: String, en: String): String =
        if (isRtl(lang)) fa else en

    fun digits(lang: String, value: Int): String =
        if (isRtl(lang)) Jalali.toPersianDigits(value) else value.toString()

    fun digits(lang: String, value: String): String =
        if (isRtl(lang)) Jalali.toPersianDigits(value) else value

    fun percent(lang: String, value: Int): String =
        if (isRtl(lang)) "\u200F${Jalali.toPersianDigits(value)}٪" else "$value%"

    fun themeName(lang: String, themeId: String): String = when (themeId) {
        "minimal" -> t(lang, "مینیمال مدرن", "Modern Minimal")
        "dark" -> t(lang, "تاریک و تمرکزی", "Dark Focus")
        "colorful" -> t(lang, "کارتی و رنگی", "Colorful Cards")
        else -> t(lang, "دفتر کاغذی گرم", "Warm Paper Journal")
    }

    fun themeDesc(lang: String, themeId: String): String = when (themeId) {
        "minimal" -> t(lang, "سفید، ساده، تمیز و دقیق", "Clean white, airy and focused")
        "dark" -> t(lang, "کم‌فشار برای چشم در شب", "Easy on the eyes at night")
        "colorful" -> t(lang, "کارت‌های مجزا با رنگ‌های شاخص", "Distinct cards with vivid accents")
        else -> t(lang, "کرم، آرام و شبیه دفتر واقعی", "Warm cream, calm notebook feel")
    }
}
