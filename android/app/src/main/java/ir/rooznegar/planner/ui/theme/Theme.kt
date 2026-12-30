package ir.rooznegar.planner.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import ir.rooznegar.planner.R
import ir.rooznegar.planner.core.Loc

val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold)
)

val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold)
)

data class RoozPalette(
    val id: String,
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentText: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val danger: Color,
    val dangerSoft: Color,
    val hourlyAccent: Color,
    val freeAccent: Color,
    val reportAccent: Color,
    val swatches: List<Color>
)

val PaperPalette = RoozPalette(
    id = "paper",
    isDark = false,
    bg = Color(0xFFF5EFE2),
    surface = Color(0xFFFDF9F1),
    surfaceElevated = Color(0xFFFFFDF8),
    surfaceSubtle = Color(0xFFF1E9D8),
    border = Color(0xFFDFD3BC),
    borderStrong = Color(0xFFCBBA9D),
    text = Color(0xFF2C231A),
    textSecondary = Color(0xFF5C4E3E),
    textMuted = Color(0xFF847460),
    accent = Color(0xFFB45A3C),
    accentSoft = Color(0x1EB45A3C),
    accentText = Color.White,
    success = Color(0xFF3F7D58),
    successSoft = Color(0x1E3F7D58),
    warning = Color(0xFFB7791F),
    danger = Color(0xFFB83B3B),
    dangerSoft = Color(0x1CB83B3B),
    hourlyAccent = Color(0xFFB45A3C),
    freeAccent = Color(0xFF52796F),
    reportAccent = Color(0xFF9C6B30),
    swatches = listOf(Color(0xFFF5EFE2), Color(0xFFFDF9F1), Color(0xFFB45A3C))
)

val MinimalPalette = RoozPalette(
    id = "minimal",
    isDark = false,
    bg = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF3F4F6),
    border = Color(0xFFE5E7EB),
    borderStrong = Color(0xFFD1D5DB),
    text = Color(0xFF111827),
    textSecondary = Color(0xFF374151),
    textMuted = Color(0xFF6B7280),
    accent = Color(0xFF2563EB),
    accentSoft = Color(0x1A2563EB),
    accentText = Color.White,
    success = Color(0xFF059669),
    successSoft = Color(0x1A059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0x18DC2626),
    hourlyAccent = Color(0xFF111827),
    freeAccent = Color(0xFF111827),
    reportAccent = Color(0xFF111827),
    swatches = listOf(Color(0xFFF5F6F8), Color(0xFFFFFFFF), Color(0xFF2563EB))
)

val DarkPalette = RoozPalette(
    id = "dark",
    isDark = true,
    bg = Color(0xFF0F141C),
    surface = Color(0xFF161D28),
    surfaceElevated = Color(0xFF1C2533),
    surfaceSubtle = Color(0xFF111722),
    border = Color(0xFF253042),
    borderStrong = Color(0xFF35455E),
    text = Color(0xFFE6ECF4),
    textSecondary = Color(0xFFB6C2D4),
    textMuted = Color(0xFF7E8DA4),
    accent = Color(0xFF6EA8FE),
    accentSoft = Color(0x266EA8FE),
    accentText = Color(0xFF0B1220),
    success = Color(0xFF4CC38A),
    successSoft = Color(0x244CC38A),
    warning = Color(0xFFEAB354),
    danger = Color(0xFFF06E6E),
    dangerSoft = Color(0x24F06E6E),
    hourlyAccent = Color(0xFF6EA8FE),
    freeAccent = Color(0xFF4CC38A),
    reportAccent = Color(0xFFC4A7F5),
    swatches = listOf(Color(0xFF0F141C), Color(0xFF161D28), Color(0xFF6EA8FE))
)

val ColorfulPalette = RoozPalette(
    id = "colorful",
    isDark = false,
    bg = Color(0xFFEEF2FF),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF4F6FF),
    border = Color(0xFFD8E0F5),
    borderStrong = Color(0xFFC0CCEE),
    text = Color(0xFF1C2238),
    textSecondary = Color(0xFF434C6B),
    textMuted = Color(0xFF6E7898),
    accent = Color(0xFF7C3AED),
    accentSoft = Color(0x1C7C3AED),
    accentText = Color.White,
    success = Color(0xFF0D9488),
    successSoft = Color(0x1C0D9488),
    warning = Color(0xFFEA580C),
    danger = Color(0xFFE11D48),
    dangerSoft = Color(0x1AE11D48),
    hourlyAccent = Color(0xFFEA580C),
    freeAccent = Color(0xFF0D9488),
    reportAccent = Color(0xFF7C3AED),
    swatches = listOf(Color(0xFFEEF2FF), Color(0xFFFFFFFF), Color(0xFF7C3AED))
)

val AllPalettes = listOf(PaperPalette, MinimalPalette, DarkPalette, ColorfulPalette)

fun paletteById(id: String): RoozPalette =
    AllPalettes.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PaperPalette

fun parseHexColor(hex: String?, fallback: Color = Color(0xFF7C3AED)): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex.trim()))
    } catch (_: Exception) {
        fallback
    }
}

val LocalRoozPalette = staticCompositionLocalOf { PaperPalette }

@Composable
fun RooznegarTheme(
    palette: RoozPalette,
    lang: String,
    content: @Composable () -> Unit
) {
    val family = if (Loc.isRtl(lang)) VazirmatnFamily else InterFamily
    val typography = Typography(
        headlineSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 18.sp),
        titleMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        bodyLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.5.sp),
        bodyMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 13.5.sp),
        bodySmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 12.sp),
        labelLarge = TextStyle(fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
        labelMedium = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 12.sp),
        labelSmall = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 10.5.sp)
    )

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentText,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceSubtle,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentText,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceSubtle,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
        }
    }

    CompositionLocalProvider(
        LocalRoozPalette provides palette,
        LocalLayoutDirection provides Loc.layoutDirection(lang)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
