package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppThemeMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val ManropeFontFamily = FontFamily(
    Font(R.font.manrope, FontWeight.Normal),
    Font(R.font.manrope, FontWeight.Medium),
    Font(R.font.manrope, FontWeight.SemiBold),
    Font(R.font.manrope, FontWeight.Bold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val TgpTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-1.1).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.7).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = ManropeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.15).sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.05).sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.1).sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Immutable
data class TgpExtendedColors(
    val panel: Color,
    val soft: Color,
    val border: Color,
    val hairline: Color,
    val tint: Color,
    val accent: Color,
    val accentBg: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val good: Color,
    val goodBg: Color,
    val bad: Color,
    val badBg: Color,
    val warn: Color,
    val warnBg: Color,
    val navChrome: Color,
    val isDark: Boolean,
    val isGlass: Boolean,
    val glassSpot1: Color,
    val glassSpot2: Color,
    val glassSpot3: Color
)

private val LightExtended = TgpExtendedColors(
    panel = Color(0xFFFFFFFF),
    soft = Color(0xFFF2F2F6),
    border = Color(0xFFE5E5EC),
    hairline = Color(0xFFECECF2),
    tint = Color(0xFFEFF3FF),
    accent = Color(0xFF2563EB),
    accentBg = Color(0xFFEFF4FF),
    heroStart = Color(0xFFFFFFFF),
    heroEnd = Color(0xFFF5F7FC),
    good = Color(0xFF15803D),
    goodBg = Color(0xFFECFDF3),
    bad = Color(0xFFBE123C),
    badBg = Color(0xFFFFF1F2),
    warn = Color(0xFFB45309),
    warnBg = Color(0xFFFFFBEB),
    navChrome = Color(0xEBFFFFFF),
    isDark = false,
    isGlass = false,
    glassSpot1 = Color(0x524F7CFF),
    glassSpot2 = Color(0x4710B981),
    glassSpot3 = Color(0x47A855F7)
)

private val DarkExtended = TgpExtendedColors(
    panel = Color(0xFF16161B),
    soft = Color(0xFF202027),
    border = Color(0xFF2B2B34),
    hairline = Color(0xFF24242D),
    tint = Color(0xFF1E263D),
    accent = Color(0xFF60A5FA),
    accentBg = Color(0xFF17233B),
    heroStart = Color(0xFF1A1A22),
    heroEnd = Color(0xFF131318),
    good = Color(0xFF4ADE80),
    goodBg = Color(0xFF112A1D),
    bad = Color(0xFFFB7185),
    badBg = Color(0xFF33141E),
    warn = Color(0xFFFBBF24),
    warnBg = Color(0xFF2E2210),
    navChrome = Color(0xE816161C),
    isDark = true,
    isGlass = false,
    glassSpot1 = Color(0x4D3B82F6),
    glassSpot2 = Color(0x4210B981),
    glassSpot3 = Color(0x3D8B5CF6)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0D0D12),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEFF4FF),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF63636E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF2F2F6),
    onSecondaryContainer = Color(0xFF0D0D12),
    background = Color(0xFFF5F5F8),
    onBackground = Color(0xFF0D0D12),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0D0D12),
    surfaceVariant = Color(0xFFF2F2F6),
    onSurfaceVariant = Color(0xFF686873),
    outline = Color(0xFFE2E2EA),
    outlineVariant = Color(0xFFECECF2),
    error = Color(0xFFBE123C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFF1F2),
    onErrorContainer = Color(0xFFBE123C)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFF5F5F7),
    onPrimary = Color(0xFF0C0C0E),
    primaryContainer = Color(0xFF1F2B46),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF9898A3),
    onSecondary = Color(0xFF0C0C0E),
    secondaryContainer = Color(0xFF202027),
    onSecondaryContainer = Color(0xFFF5F5F7),
    background = Color(0xFF0B0B0E),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF16161B),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF202027),
    onSurfaceVariant = Color(0xFF9898A3),
    outline = Color(0xFF2D2D36),
    outlineVariant = Color(0xFF24242D),
    error = Color(0xFFFB7185),
    onError = Color(0xFF33141E),
    errorContainer = Color(0xFF33141E),
    onErrorContainer = Color(0xFFFB7185)
)

val LocalTgpColors = staticCompositionLocalOf { LightExtended }

@Composable
fun TgpTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM, AppThemeMode.GLASS -> systemDark
    }
    val isGlass = themeMode == AppThemeMode.GLASS

    val baseScheme = if (useDark) DarkColorScheme else LightColorScheme
    val targetBg = when {
        isGlass && useDark -> Color(0xFF0C101C)
        isGlass -> Color(0xFFEBF0FA)
        else -> baseScheme.background
    }
    val targetSurface = when {
        isGlass && useDark -> Color(0xBA181D2E)
        isGlass -> Color(0xC7FFFFFF)
        else -> baseScheme.surface
    }

    val animatedBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 320),
        label = "theme_bg"
    )
    val animatedSurface by animateColorAsState(
        targetValue = targetSurface,
        animationSpec = tween(durationMillis = 320),
        label = "theme_surface"
    )

    val colorScheme = baseScheme.copy(
        background = animatedBg,
        surface = animatedSurface
    )

    val extended = if (useDark) {
        if (isGlass) DarkExtended.copy(
            panel = Color(0xC4181C2B),
            soft = Color(0x9923293D),
            border = Color(0x36DCE6FF),
            hairline = Color(0x26DCE6FF),
            heroStart = Color(0xCC1E2640),
            heroEnd = Color(0xBA161B2B),
            navChrome = Color(0xD9161B2B),
            isGlass = true
        ) else DarkExtended
    } else {
        if (isGlass) LightExtended.copy(
            panel = Color(0xD4FFFFFF),
            soft = Color(0xA6F1F4FC),
            border = Color(0xE6FFFFFF),
            hairline = Color(0xB3DCE3F2),
            heroStart = Color(0xDBFFFFFF),
            heroEnd = Color(0xC2EEF3FF),
            navChrome = Color(0xE0FFFFFF),
            isGlass = true
        ) else LightExtended
    }

    CompositionLocalProvider(LocalTgpColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TgpTypography,
            content = content
        )
    }
}

@Composable
fun TgpBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalTgpColors.current
    val bgColor = MaterialTheme.colorScheme.background

    val phase = if (colors.isGlass) {
        val infiniteTransition = rememberInfiniteTransition(label = "aurora_drift")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aurora_phase"
        )
        angle
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                if (colors.isGlass) {
                    val driftX = cos(phase) * size.width * 0.06f
                    val driftY = sin(phase) * size.height * 0.04f
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.glassSpot1, Color.Transparent),
                            center = Offset(size.width * 0.14f + driftX, size.height * 0.08f + driftY),
                            radius = size.maxDimension * 0.62f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.glassSpot2, Color.Transparent),
                            center = Offset(size.width * 0.88f - driftX, size.height * 0.22f - driftY),
                            radius = size.maxDimension * 0.56f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.glassSpot3, Color.Transparent),
                            center = Offset(size.width * 0.45f + driftY, size.height * 0.86f - driftX * 0.5f),
                            radius = size.maxDimension * 0.64f
                        )
                    )
                } else {
                    // Subtle flagship top-edge ambient illumination (barely perceptible depth)
                    val subtleGlow = if (colors.isDark) {
                        colors.accent.copy(alpha = 0.055f)
                    } else {
                        colors.accent.copy(alpha = 0.045f)
                    }
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(subtleGlow, Color.Transparent),
                            center = Offset(size.width * 0.5f, -size.height * 0.06f),
                            radius = size.maxDimension * 0.58f
                        )
                    )
                }
            },
        content = content
    )
}
