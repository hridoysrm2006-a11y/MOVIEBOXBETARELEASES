package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class CineBoxThemeStyle(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
    val previewPrimary: Color,
    val previewBg: Color,
    val previewCard: Color,
) {
    GLASSY_CRIMSON(
        id = "glassy_crimson",
        displayName = "Crimson Glass",
        subtitle = "Red & black translucent glass",
        isDark = true,
        previewPrimary = CrimsonPrimary,
        previewBg = ObsidianVoid,
        previewCard = Color(0xFF1A1013),
    ),
    ONE_UI_OBSIDIAN(
        id = "one_ui_obsidian",
        displayName = "One UI Dark",
        subtitle = "Soft rounded midnight cards",
        isDark = true,
        previewPrimary = OneUiBlueAccent,
        previewBg = OneUiDarkBg,
        previewCard = OneUiDarkSurface,
    ),
    ONE_UI_PEARL(
        id = "one_ui_pearl",
        displayName = "One UI Light",
        subtitle = "Airy crisp daylight layout",
        isDark = false,
        previewPrimary = OneUiLightAccent,
        previewBg = OneUiLightBg,
        previewCard = OneUiLightSurface,
    ),
    ONE_UI_CRIMSON(
        id = "one_ui_crimson",
        displayName = "One UI Ruby",
        subtitle = "Warm velvet One UI curves",
        isDark = true,
        previewPrimary = OneUiRedAccent,
        previewBg = OneUiRedBg,
        previewCard = OneUiRedSurface,
    );

    companion object {
        fun fromId(id: String?): CineBoxThemeStyle =
            entries.firstOrNull { it.id == id } ?: GLASSY_CRIMSON
    }
}

@Immutable
data class CineBoxDesignTokens(
    val style: CineBoxThemeStyle,
    val isGlassy: Boolean,
    val isOneUi: Boolean,
    val isDark: Boolean,
    val cardRadius: Dp,
    val bannerRadius: Dp,
    val pillRadius: Dp,
    val glassSurface: Color,
    val headerSurface: Color,
    val footerSurface: Color,
    val glassBorder: Color,
    val activeBorder: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val accentGlow: Color,
    val backdropBrush: Brush,
)

private val DefaultGlassTokens = CineBoxDesignTokens(
    style = CineBoxThemeStyle.GLASSY_CRIMSON,
    isGlassy = true,
    isOneUi = false,
    isDark = true,
    cardRadius = 16.dp,
    bannerRadius = 20.dp,
    pillRadius = 14.dp,
    glassSurface = Color(0xCC140E11),
    headerSurface = Color(0xE00A0608),
    footerSurface = Color(0xE60B0608),
    glassBorder = Color(0x2EFFFFFF),
    activeBorder = Color(0x88E50914),
    shimmerBase = Color(0xFF191214),
    shimmerHighlight = Color(0xFF2B181C),
    accentGlow = Color(0x55E50914),
    backdropBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF1B060A), ObsidianVoid, Color(0xFF0A0406)),
    ),
)

val LocalCineBoxTokens = staticCompositionLocalOf { DefaultGlassTokens }

private val GlassyCrimsonColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF42060B),
    onPrimaryContainer = Color(0xFFFFD8DB),
    secondary = CrimsonBright,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1014),
    onSecondaryContainer = Color(0xFFFFC5C9),
    tertiary = GoldStar,
    onTertiary = Color(0xFF1C1300),
    background = ObsidianVoid,
    onBackground = GlassTextPrimary,
    surface = ObsidianSurface,
    onSurface = GlassTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = GlassTextSecondary,
    outline = GlassSubtleBorder,
    outlineVariant = Color(0x1FFFFFFF),
)

private val OneUiDarkColorScheme = darkColorScheme(
    primary = OneUiBlueAccent,
    onPrimary = Color.White,
    primaryContainer = OneUiBlueSoft,
    onPrimaryContainer = Color(0xFFD6E7FF),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF081427),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFDCE8FA),
    tertiary = GoldStar,
    onTertiary = Color(0xFF1C1300),
    background = OneUiDarkBg,
    onBackground = OneUiDarkText,
    surface = OneUiDarkSurface,
    onSurface = OneUiDarkText,
    surfaceVariant = OneUiDarkSurfaceHigh,
    onSurfaceVariant = OneUiDarkTextSub,
    outline = Color(0x28FFFFFF),
    outlineVariant = Color(0x16FFFFFF),
)

private val OneUiLightColorScheme = lightColorScheme(
    primary = OneUiLightAccent,
    onPrimary = Color.White,
    primaryContainer = OneUiLightAccentSoft,
    onPrimaryContainer = Color(0xFF5D0011),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0ECFF),
    onSecondaryContainer = Color(0xFF0F2D6B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = OneUiLightBg,
    onBackground = OneUiLightText,
    surface = OneUiLightSurface,
    onSurface = OneUiLightText,
    surfaceVariant = OneUiLightSurfaceHigh,
    onSurfaceVariant = OneUiLightTextSub,
    outline = Color(0x24000000),
    outlineVariant = Color(0x14000000),
)

private val OneUiCrimsonColorScheme = darkColorScheme(
    primary = OneUiRedAccent,
    onPrimary = Color.White,
    primaryContainer = OneUiRedAccentSoft,
    onPrimaryContainer = Color(0xFFFFD6DF),
    secondary = Color(0xFFFF7A90),
    onSecondary = Color(0xFF2B060F),
    secondaryContainer = Color(0xFF33141C),
    onSecondaryContainer = Color(0xFFFFCED8),
    tertiary = GoldStar,
    onTertiary = Color(0xFF1C1300),
    background = OneUiRedBg,
    onBackground = OneUiRedText,
    surface = OneUiRedSurface,
    onSurface = OneUiRedText,
    surfaceVariant = OneUiRedSurfaceHigh,
    onSurfaceVariant = OneUiRedTextSub,
    outline = Color(0x32FF6B85),
    outlineVariant = Color(0x1EFF6B85),
)

@Composable
fun CineBoxTheme(
    style: CineBoxThemeStyle = CineBoxThemeStyle.GLASSY_CRIMSON,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (style) {
        CineBoxThemeStyle.GLASSY_CRIMSON -> GlassyCrimsonColorScheme
        CineBoxThemeStyle.ONE_UI_OBSIDIAN -> OneUiDarkColorScheme
        CineBoxThemeStyle.ONE_UI_PEARL -> OneUiLightColorScheme
        CineBoxThemeStyle.ONE_UI_CRIMSON -> OneUiCrimsonColorScheme
    }

    val tokens = when (style) {
        CineBoxThemeStyle.GLASSY_CRIMSON -> DefaultGlassTokens
        CineBoxThemeStyle.ONE_UI_OBSIDIAN -> CineBoxDesignTokens(
            style = style,
            isGlassy = false,
            isOneUi = true,
            isDark = true,
            cardRadius = 22.dp,
            bannerRadius = 28.dp,
            pillRadius = 24.dp,
            glassSurface = OneUiDarkSurface,
            headerSurface = Color(0xF50A0A0D),
            footerSurface = Color(0xFA141418),
            glassBorder = Color(0x1FFFFFFF),
            activeBorder = Color(0x803D8BFF),
            shimmerBase = Color(0xFF18181D),
            shimmerHighlight = Color(0xFF282832),
            accentGlow = Color(0x333D8BFF),
            backdropBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0A0D14), OneUiDarkBg, OneUiDarkBg),
            ),
        )
        CineBoxThemeStyle.ONE_UI_PEARL -> CineBoxDesignTokens(
            style = style,
            isGlassy = false,
            isOneUi = true,
            isDark = false,
            cardRadius = 22.dp,
            bannerRadius = 28.dp,
            pillRadius = 24.dp,
            glassSurface = OneUiLightSurface,
            headerSurface = Color(0xF2F7F8FC),
            footerSurface = Color(0xFAFFFFFF),
            glassBorder = Color(0x18000000),
            activeBorder = Color(0x88D90429),
            shimmerBase = Color(0xFFE3E6ED),
            shimmerHighlight = Color(0xFFF4F6FA),
            accentGlow = Color(0x28D90429),
            backdropBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFFF9EFF1), OneUiLightBg, Color(0xFFEDF0F6)),
            ),
        )
        CineBoxThemeStyle.ONE_UI_CRIMSON -> CineBoxDesignTokens(
            style = style,
            isGlassy = false,
            isOneUi = true,
            isDark = true,
            cardRadius = 24.dp,
            bannerRadius = 28.dp,
            pillRadius = 24.dp,
            glassSurface = OneUiRedSurface,
            headerSurface = Color(0xF514070B),
            footerSurface = Color(0xFA1B0C11),
            glassBorder = Color(0x26FF6B85),
            activeBorder = Color(0x88FF385C),
            shimmerBase = Color(0xFF221015),
            shimmerHighlight = Color(0xFF351921),
            accentGlow = Color(0x44FF385C),
            backdropBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFF240910), OneUiRedBg, Color(0xFF0A0305)),
            ),
        )
    }

    val shapes = Shapes(
        small = RoundedCornerShape(tokens.pillRadius / 2),
        medium = RoundedCornerShape(tokens.cardRadius),
        large = RoundedCornerShape(tokens.bannerRadius),
        extraLarge = RoundedCornerShape(28.dp),
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !style.isDark
                controller.isAppearanceLightNavigationBars = !style.isDark
            }
        }
    }

    CompositionLocalProvider(LocalCineBoxTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CineBoxTypography,
            shapes = shapes,
            content = content,
        )
    }
}
