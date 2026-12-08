package com.apkscode.neontranslate.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import com.apkscode.neontranslate.R

data class NeonPalette(
    val background: Color,
    val panel: Color,
    val panelAlt: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val text: Color,
    val dim: Color,
    val outline: Color,
    val danger: Color,
)

enum class NeonAppearance(val id: String, val labelRes: Int) {
    SYSTEM("system", R.string.appearance_system),
    LIGHT("light", R.string.appearance_light),
    DARK("dark", R.string.appearance_dark),
    ;

    companion object {
        fun from(id: String?): NeonAppearance =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class NeonColorTheme(
    val id: String,
    val labelRes: Int,
    val light: NeonPalette,
    val dark: NeonPalette,
) {
    CYBER(
        "cyber", R.string.theme_cyber,
        light = NeonPalette(
            background = Color(0xFFF1FAFF), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFDCF1FB),
            primary = Color(0xFF007C8C), secondary = Color(0xFFB0008F), tertiary = Color(0xFF1E8400),
            text = Color(0xFF07131B), dim = Color(0xFF4A6076), outline = Color(0xFF9DB4C8),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF04060D), panel = Color(0xFF0A1020), panelAlt = Color(0xFF111A30),
            primary = Color(0xFF00F0FF), secondary = Color(0xFFFF2BD6), tertiary = Color(0xFF39FF14),
            text = Color(0xFFE6F7FF), dim = Color(0xFF7C93B4), outline = Color(0xFF43566F),
            danger = Color(0xFFFF3B5C),
        ),
    ),
    SAKURA(
        "sakura", R.string.theme_sakura,
        light = NeonPalette(
            background = Color(0xFFFFF3FA), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFFFE1F1),
            primary = Color(0xFFB5006E), secondary = Color(0xFF7A1FB0), tertiary = Color(0xFF007C82),
            text = Color(0xFF1C0512), dim = Color(0xFF7A5266), outline = Color(0xFFD6A9C4),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF120710), panel = Color(0xFF1C0F1A), panelAlt = Color(0xFF2A1626),
            primary = Color(0xFFFF8FD0), secondary = Color(0xFFC77DFF), tertiary = Color(0xFF5CE1E6),
            text = Color(0xFFFFEAF6), dim = Color(0xFFB48CA8), outline = Color(0xFF6E4560),
            danger = Color(0xFFFF5470),
        ),
    ),
    MATRIX(
        "matrix", R.string.theme_matrix,
        light = NeonPalette(
            background = Color(0xFFF0FFF5), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFD8FBE4),
            primary = Color(0xFF0A7A33), secondary = Color(0xFF007A55), tertiary = Color(0xFF4A7A00),
            text = Color(0xFF05140A), dim = Color(0xFF456B52), outline = Color(0xFFA9D6B9),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF010A03), panel = Color(0xFF06140A), panelAlt = Color(0xFF0B2213),
            primary = Color(0xFF33FF66), secondary = Color(0xFF00E5A0), tertiary = Color(0xFFB6FF3B),
            text = Color(0xFFD9FFE6), dim = Color(0xFF5E9E72), outline = Color(0xFF2F6B43),
            danger = Color(0xFFFF4B5C),
        ),
    ),
    OCEAN(
        "ocean", R.string.theme_ocean,
        light = NeonPalette(
            background = Color(0xFFF0F7FF), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFD6E9FF),
            primary = Color(0xFF0A5CC4), secondary = Color(0xFF007A72), tertiary = Color(0xFF1E6FA8),
            text = Color(0xFF06101E), dim = Color(0xFF46618A), outline = Color(0xFFA6C1E0),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF020814), panel = Color(0xFF061427), panelAlt = Color(0xFF0B2140),
            primary = Color(0xFF3FA9FF), secondary = Color(0xFF00E0D0), tertiary = Color(0xFF7CC4FF),
            text = Color(0xFFE6F2FF), dim = Color(0xFF6C8AB0), outline = Color(0xFF2E4C73),
            danger = Color(0xFFFF5470),
        ),
    ),
    SUNSET(
        "sunset", R.string.theme_sunset,
        light = NeonPalette(
            background = Color(0xFFFFF5EF), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFFFE2D1),
            primary = Color(0xFFC24A00), secondary = Color(0xFFC4004F), tertiary = Color(0xFFB07C00),
            text = Color(0xFF1C0B05), dim = Color(0xFF7A5A4A), outline = Color(0xFFE0B49E),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF12070A), panel = Color(0xFF1E0D10), panelAlt = Color(0xFF2E161A),
            primary = Color(0xFFFF8A3D), secondary = Color(0xFFFF3D7F), tertiary = Color(0xFFFFD23D),
            text = Color(0xFFFFEDE2), dim = Color(0xFFB8897A), outline = Color(0xFF74413A),
            danger = Color(0xFFFF4B5C),
        ),
    ),
    GOLD(
        "gold", R.string.theme_gold,
        light = NeonPalette(
            background = Color(0xFFFFFBF0), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFFBEBC2),
            primary = Color(0xFF8A6100), secondary = Color(0xFFA85A00), tertiary = Color(0xFF6B5A00),
            text = Color(0xFF14100A), dim = Color(0xFF6E5F3A), outline = Color(0xFFD8C690),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF0B0902), panel = Color(0xFF161102), panelAlt = Color(0xFF241C05),
            primary = Color(0xFFFFC93C), secondary = Color(0xFFFF9E2C), tertiary = Color(0xFFFFE9A8),
            text = Color(0xFFFFF6DC), dim = Color(0xFFA8955E), outline = Color(0xFF6B5A2A),
            danger = Color(0xFFFF5470),
        ),
    ),
    VAPOR(
        "vapor", R.string.theme_vapor,
        light = NeonPalette(
            background = Color(0xFFF6F2FF), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFE7DEFF),
            primary = Color(0xFF5B2ED6), secondary = Color(0xFF2A5BD0), tertiary = Color(0xFFB0008F),
            text = Color(0xFF0E081C), dim = Color(0xFF5E5280), outline = Color(0xFFC2B5E0),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF0A0714), panel = Color(0xFF130E24), panelAlt = Color(0xFF1F1740),
            primary = Color(0xFFB388FF), secondary = Color(0xFF6C9BFF), tertiary = Color(0xFFFF7CE0),
            text = Color(0xFFEDE6FF), dim = Color(0xFF8C7FB0), outline = Color(0xFF4A3E73),
            danger = Color(0xFFFF5470),
        ),
    ),
    CANDY(
        "candy", R.string.theme_candy,
        light = NeonPalette(
            background = Color(0xFFFFF4F9), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFFFE0EE),
            primary = Color(0xFFB5005F), secondary = Color(0xFF6A1FCC), tertiary = Color(0xFF007A55),
            text = Color(0xFF1A0710), dim = Color(0xFF7A566E), outline = Color(0xFFDDA9C6),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF0D0710), panel = Color(0xFF170E1B), panelAlt = Color(0xFF24162B),
            primary = Color(0xFFFF7CB3), secondary = Color(0xFFB07CFF), tertiary = Color(0xFF6CFFC2),
            text = Color(0xFFFFE9F4), dim = Color(0xFFA98BB0), outline = Color(0xFF5C3E63),
            danger = Color(0xFFFF5470),
        ),
    ),
    LAVA(
        "lava", R.string.theme_lava,
        light = NeonPalette(
            background = Color(0xFFFFF4F1), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFFFDDD6),
            primary = Color(0xFFC41E1E), secondary = Color(0xFFC24A00), tertiary = Color(0xFFB07C00),
            text = Color(0xFF1C0605), dim = Color(0xFF7A4E48), outline = Color(0xFFE0ADA4),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF100404), panel = Color(0xFF1C0908), panelAlt = Color(0xFF2C1210),
            primary = Color(0xFFFF4D4D), secondary = Color(0xFFFF8A3D), tertiary = Color(0xFFFFC93C),
            text = Color(0xFFFFE7E2), dim = Color(0xFFB07872), outline = Color(0xFF74352F),
            danger = Color(0xFFFF2D55),
        ),
    ),
    MONO(
        "mono", R.string.theme_mono,
        light = NeonPalette(
            background = Color(0xFFF7F7F9), panel = Color(0xFFFFFFFF), panelAlt = Color(0xFFECECEF),
            primary = Color(0xFF2A2A30), secondary = Color(0xFF4A4A54), tertiary = Color(0xFF6A6A76),
            text = Color(0xFF141416), dim = Color(0xFF5E5E68), outline = Color(0xFFC2C2CA),
            danger = Color(0xFFC4123A),
        ),
        dark = NeonPalette(
            background = Color(0xFF0B0B0D), panel = Color(0xFF151517), panelAlt = Color(0xFF202024),
            primary = Color(0xFFE8E8EC), secondary = Color(0xFFB8B8C2), tertiary = Color(0xFF8E8E9A),
            text = Color(0xFFF2F2F5), dim = Color(0xFF8A8A94), outline = Color(0xFF3A3A42),
            danger = Color(0xFFFF5470),
        ),
    ),
    ;

    fun palette(isDark: Boolean): NeonPalette = if (isDark) dark else light

    companion object {
        fun from(id: String?): NeonColorTheme =
            entries.firstOrNull { it.id == id } ?: CYBER
    }
}

val LocalNeon = staticCompositionLocalOf { NeonColorTheme.CYBER.dark }

fun neonColorScheme(palette: NeonPalette, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = palette.primary,
        onPrimary = palette.background,
        primaryContainer = palette.panelAlt,
        onPrimaryContainer = palette.primary,
        secondary = palette.secondary,
        onSecondary = palette.background,
        secondaryContainer = palette.panelAlt,
        onSecondaryContainer = palette.secondary,
        tertiary = palette.tertiary,
        onTertiary = palette.background,
        background = palette.background,
        onBackground = palette.text,
        surface = palette.panel,
        onSurface = palette.text,
        surfaceVariant = palette.panelAlt,
        onSurfaceVariant = palette.dim,
        outline = palette.outline,
        error = palette.danger,
        onError = palette.background,
    )
}

val NeonTypography = Typography(
    bodyLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
    ),
)

data class AppSettings(
    val themeId: String = NeonColorTheme.CYBER.id,
    val appearance: NeonAppearance = NeonAppearance.SYSTEM,
    val language: String = "",
) {
    val theme: NeonColorTheme get() = NeonColorTheme.from(themeId)
}

object SettingsStore {
    private const val FILE = "neontranslate_settings"
    private const val KEY_THEME = "theme"
    private const val KEY_APPEARANCE = "appearance"
    private const val KEY_LANGUAGE = "language"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context): AppSettings {
        val p = prefs(context)
        return AppSettings(
            themeId = NeonColorTheme.from(p.getString(KEY_THEME, null)).id,
            appearance = NeonAppearance.from(p.getString(KEY_APPEARANCE, null)),
            language = p.getString(KEY_LANGUAGE, "") ?: "",
        )
    }

    fun save(context: Context, settings: AppSettings) {
        prefs(context).edit()
            .putString(KEY_THEME, settings.themeId)
            .putString(KEY_APPEARANCE, settings.appearance.id)
            .putString(KEY_LANGUAGE, settings.language)
            .apply()
    }

    fun language(context: Context): String =
        prefs(context).getString(KEY_LANGUAGE, "") ?: ""
}
