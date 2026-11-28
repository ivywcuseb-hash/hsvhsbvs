package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class AppThemeStyle(
    val labelAr: String,
    val descAr: String,
    val previewBg: Color,
    val previewSurface: Color,
    val previewAccent: Color,
    val previewSecondary: Color
) {
    CLASSIC(
        labelAr = "أزرق حديث",
        descAr = "تصميم نقي ومتوازن",
        previewBg = Color(0xFF000000),
        previewSurface = Color(0xFF1C1C1E),
        previewAccent = Color(0xFF0A84FF),
        previewSecondary = Color(0xFF64D2FF)
    ),
    ROYAL_BAGHDAD(
        labelAr = "بغداد الذهبي",
        descAr = "فخامة ذهبية وتراث عصري",
        previewBg = Color(0xFF0B0907),
        previewSurface = Color(0xFF1A1611),
        previewAccent = Color(0xFFE5B84B),
        previewSecondary = Color(0xFF2CB6A8)
    ),
    EMERALD_OASIS(
        labelAr = "الواحة الزمردية",
        descAr = "هدوء طبيعي بدرجات الزمرد",
        previewBg = Color(0xFF06130D),
        previewSurface = Color(0xFF10241B),
        previewAccent = Color(0xFF22C55E),
        previewSecondary = Color(0xFF2DD4BF)
    ),
    CRIMSON_PULSE(
        labelAr = "الياقوت الملكي",
        descAr = "طابع جريء بلون الياقوت",
        previewBg = Color(0xFF12070C),
        previewSurface = Color(0xFF231119),
        previewAccent = Color(0xFFF43F5E),
        previewSecondary = Color(0xFFFB923C)
    ),
    CYBER_NEON(
        labelAr = "سايبر نيون",
        descAr = "طابع تقني بزوايا حادة",
        previewBg = Color(0xFF050714),
        previewSurface = Color(0xFF11152B),
        previewAccent = Color(0xFFA855F7),
        previewSecondary = Color(0xFF22D3EE)
    ),
    SUNSET_AMBER(
        labelAr = "الغروب الدافئ",
        descAr = "أجواء دافئة وحواف ناعمة",
        previewBg = Color(0xFF140D08),
        previewSurface = Color(0xFF241912),
        previewAccent = Color(0xFFF59E0B),
        previewSecondary = Color(0xFFFB7185)
    )
}

val LocalAppThemeStyle = staticCompositionLocalOf { AppThemeStyle.CLASSIC }

private val SirajDarkColorScheme = darkColorScheme(
    primary = IosBlueDark,
    onPrimary = Color.White,
    primaryContainer = IosBlueBubbleDark,
    onPrimaryContainer = Color.White,
    secondary = IosCyanDark,
    onSecondary = Color(0xFF041C2B),
    secondaryContainer = IosCyanContainerDark,
    onSecondaryContainer = IosCyanOnContainerDark,
    tertiary = IosGreenDark,
    onTertiary = Color(0xFF04210D),
    tertiaryContainer = IosGreenContainerDark,
    onTertiaryContainer = Color(0xFFAEF6C3),
    background = IosDarkBg,
    onBackground = IosLabelDark,
    surface = IosDarkSurface,
    onSurface = IosLabelDark,
    surfaceVariant = IosDarkSurfaceVariant,
    onSurfaceVariant = IosSecondaryLabelDark,
    outline = IosDarkOutline,
    error = IosRedDark,
    onError = Color.White,
    errorContainer = IosRedContainerDark,
    onErrorContainer = Color(0xFFFFB4AF)
)

private val SirajLightColorScheme = lightColorScheme(
    primary = IosBlueLight,
    onPrimary = Color.White,
    primaryContainer = IosBlueBubbleLight,
    onPrimaryContainer = Color.White,
    secondary = IosIndigoLight,
    onSecondary = Color.White,
    secondaryContainer = IosIndigoContainerLight,
    onSecondaryContainer = IosIndigoOnContainerLight,
    tertiary = IosGreenLight,
    onTertiary = Color.White,
    tertiaryContainer = IosGreenContainerLight,
    onTertiaryContainer = Color(0xFF0A4D1D),
    background = IosLightBg,
    onBackground = IosLabelLight,
    surface = IosLightSurface,
    onSurface = IosLabelLight,
    surfaceVariant = IosLightSurfaceVariant,
    onSurfaceVariant = IosSecondaryLabelLight,
    outline = IosLightOutline,
    error = IosRedLight,
    onError = Color.White,
    errorContainer = IosRedContainerLight,
    onErrorContainer = Color(0xFF8C1510)
)

private val RoyalBaghdadDarkScheme = darkColorScheme(
    primary = Color(0xFFE5B84B),
    onPrimary = Color(0xFF231904),
    primaryContainer = Color(0xFF8A6518),
    onPrimaryContainer = Color(0xFFFFF6DC),
    secondary = Color(0xFF2CB6A8),
    onSecondary = Color(0xFF03211E),
    secondaryContainer = Color(0xFF10332F),
    onSecondaryContainer = Color(0xFFA7F3EA),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052410),
    tertiaryContainer = Color(0xFF13361F),
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = Color(0xFF0B0907),
    onBackground = Color(0xFFF7F1E3),
    surface = Color(0xFF18140F),
    onSurface = Color(0xFFF7F1E3),
    surfaceVariant = Color(0xFF262018),
    onSurfaceVariant = Color(0xFFB5A992),
    outline = Color(0xFF453A2B),
    error = Color(0xFFFF6B6B),
    onError = Color.White,
    errorContainer = Color(0xFF3E1618),
    onErrorContainer = Color(0xFFFFC2C2)
)

private val RoyalBaghdadLightScheme = lightColorScheme(
    primary = Color(0xFFB57C14),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB57C14),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF134E4A),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF14532D),
    background = Color(0xFFFAF6EE),
    onBackground = Color(0xFF1D170E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1D170E),
    surfaceVariant = Color(0xFFF0E7D5),
    onSurfaceVariant = Color(0xFF6B5D47),
    outline = Color(0xFFD6C7AE),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val EmeraldOasisDarkScheme = darkColorScheme(
    primary = Color(0xFF22C55E),
    onPrimary = Color(0xFF03210E),
    primaryContainer = Color(0xFF15803D),
    onPrimaryContainer = Color(0xFFE9FFF0),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF04221E),
    secondaryContainer = Color(0xFF0D332E),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFF86EFAC),
    onTertiary = Color(0xFF062612),
    tertiaryContainer = Color(0xFF133B22),
    onTertiaryContainer = Color(0xFFDCFCE7),
    background = Color(0xFF06130D),
    onBackground = Color(0xFFECFDF5),
    surface = Color(0xFF0E2118),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF183225),
    onSurfaceVariant = Color(0xFF8FB8A2),
    outline = Color(0xFF284F3B),
    error = Color(0xFFFF6B6B),
    onError = Color.White,
    errorContainer = Color(0xFF3B1518),
    onErrorContainer = Color(0xFFFFC4C4)
)

private val EmeraldOasisLightScheme = lightColorScheme(
    primary = Color(0xFF15803D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF15803D),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = Color(0xFF16A34A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF14532D),
    background = Color(0xFFEEF7F2),
    onBackground = Color(0xFF092215),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF092215),
    surfaceVariant = Color(0xFFDCEEE4),
    onSurfaceVariant = Color(0xFF3E634F),
    outline = Color(0xFFB5D6C3),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val CrimsonPulseDarkScheme = darkColorScheme(
    primary = Color(0xFFF43F5E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBE123C),
    onPrimaryContainer = Color(0xFFFFF0F3),
    secondary = Color(0xFFFB923C),
    onSecondary = Color(0xFF291203),
    secondaryContainer = Color(0xFF3E1F0F),
    onSecondaryContainer = Color(0xFFFFDFC7),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF042419),
    tertiaryContainer = Color(0xFF103828),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = Color(0xFF12070C),
    onBackground = Color(0xFFFFF1F5),
    surface = Color(0xFF201017),
    onSurface = Color(0xFFFFF1F5),
    surfaceVariant = Color(0xFF311924),
    onSurfaceVariant = Color(0xFFC49AA8),
    outline = Color(0xFF4D2938),
    error = Color(0xFFFF7A8A),
    onError = Color.White,
    errorContainer = Color(0xFF45121D),
    onErrorContainer = Color(0xFFFFC9D0)
)

private val CrimsonPulseLightScheme = lightColorScheme(
    primary = Color(0xFFE11D48),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE11D48),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFEA580C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEDD5),
    onSecondaryContainer = Color(0xFF7C2D12),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = Color(0xFFFCF2F5),
    onBackground = Color(0xFF280A15),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF280A15),
    surfaceVariant = Color(0xFFF6E0E7),
    onSurfaceVariant = Color(0xFF7A4959),
    outline = Color(0xFFE3BAC7),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val CyberNeonDarkScheme = darkColorScheme(
    primary = Color(0xFFA855F7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7E22CE),
    onPrimaryContainer = Color(0xFFF5E8FF),
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF032026),
    secondaryContainer = Color(0xFF0F2E3D),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF032116),
    tertiaryContainer = Color(0xFF0F3629),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = Color(0xFF050714),
    onBackground = Color(0xFFEEF2FF),
    surface = Color(0xFF0F1329),
    onSurface = Color(0xFFEEF2FF),
    surfaceVariant = Color(0xFF1B2142),
    onSurfaceVariant = Color(0xFF96A0CF),
    outline = Color(0xFF2F3A6B),
    error = Color(0xFFFF5C8A),
    onError = Color.White,
    errorContainer = Color(0xFF3E1124),
    onErrorContainer = Color(0xFFFFC4D6)
)

private val CyberNeonLightScheme = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7C3AED),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = Color(0xFFEFF4FF),
    onBackground = Color(0xFF0E1233),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E1233),
    surfaceVariant = Color(0xFFDFE6FC),
    onSurfaceVariant = Color(0xFF475185),
    outline = Color(0xFFBEC8F0),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val SunsetAmberDarkScheme = darkColorScheme(
    primary = Color(0xFFF59E0B),
    onPrimary = Color(0xFF261602),
    primaryContainer = Color(0xFFB45309),
    onPrimaryContainer = Color(0xFFFFF4DE),
    secondary = Color(0xFFFB7185),
    onSecondary = Color(0xFF2E0710),
    secondaryContainer = Color(0xFF3F1821),
    onSecondaryContainer = Color(0xFFFFD6DD),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052410),
    tertiaryContainer = Color(0xFF143821),
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = Color(0xFF140D08),
    onBackground = Color(0xFFFFF5EA),
    surface = Color(0xFF211710),
    onSurface = Color(0xFFFFF5EA),
    surfaceVariant = Color(0xFF322319),
    onSurfaceVariant = Color(0xFFC7AD97),
    outline = Color(0xFF4D3729),
    error = Color(0xFFFF6B6B),
    onError = Color.White,
    errorContainer = Color(0xFF3F1617),
    onErrorContainer = Color(0xFFFFC7C7)
)

private val SunsetAmberLightScheme = lightColorScheme(
    primary = Color(0xFFD97706),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD97706),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFE11D48),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE4E6),
    onSecondaryContainer = Color(0xFF881337),
    tertiary = Color(0xFF16A34A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF14532D),
    background = Color(0xFFFDF5EC),
    onBackground = Color(0xFF261608),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF261608),
    surfaceVariant = Color(0xFFF7E6D4),
    onSurfaceVariant = Color(0xFF78583B),
    outline = Color(0xFFE5C9AD),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val SirajEyeComfortColorScheme = darkColorScheme(
    primary = EyeComfortPrimary,
    onPrimary = EyeComfortOnPrimary,
    primaryContainer = EyeComfortPrimaryContainer,
    onPrimaryContainer = EyeComfortOnPrimaryContainer,
    secondary = EyeComfortSecondary,
    onSecondary = Color(0xFF261E16),
    secondaryContainer = EyeComfortSecondaryContainer,
    onSecondaryContainer = EyeComfortText,
    tertiary = EyeComfortTertiary,
    onTertiary = Color(0xFF102213),
    tertiaryContainer = EyeComfortTertiaryContainer,
    onTertiaryContainer = Color(0xFFCDE9D1),
    background = EyeComfortBg,
    onBackground = EyeComfortText,
    surface = EyeComfortSurface,
    onSurface = EyeComfortText,
    surfaceVariant = EyeComfortSurfaceVariant,
    onSurfaceVariant = EyeComfortSecondaryText,
    outline = EyeComfortOutline,
    error = EyeComfortError,
    onError = Color(0xFF2B0B09),
    errorContainer = EyeComfortErrorContainer,
    onErrorContainer = Color(0xFFFFCFC9)
)

val SirajShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private fun shapesForTheme(style: AppThemeStyle): Shapes = when (style) {
    AppThemeStyle.CLASSIC -> SirajShapes
    AppThemeStyle.ROYAL_BAGHDAD -> Shapes(
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(26.dp)
    )
    AppThemeStyle.EMERALD_OASIS -> Shapes(
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(34.dp)
    )
    AppThemeStyle.CRIMSON_PULSE -> Shapes(
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(26.dp),
        extraLarge = RoundedCornerShape(32.dp)
    )
    AppThemeStyle.CYBER_NEON -> Shapes(
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(14.dp),
        extraLarge = RoundedCornerShape(18.dp)
    )
    AppThemeStyle.SUNSET_AMBER -> Shapes(
        small = RoundedCornerShape(18.dp),
        medium = RoundedCornerShape(24.dp),
        large = RoundedCornerShape(30.dp),
        extraLarge = RoundedCornerShape(36.dp)
    )
}

private fun resolveTargetScheme(
    style: AppThemeStyle,
    darkTheme: Boolean,
    eyeComfortMode: Boolean
): ColorScheme {
    if (eyeComfortMode) return SirajEyeComfortColorScheme
    return when (style) {
        AppThemeStyle.CLASSIC -> if (darkTheme) SirajDarkColorScheme else SirajLightColorScheme
        AppThemeStyle.ROYAL_BAGHDAD -> if (darkTheme) RoyalBaghdadDarkScheme else RoyalBaghdadLightScheme
        AppThemeStyle.EMERALD_OASIS -> if (darkTheme) EmeraldOasisDarkScheme else EmeraldOasisLightScheme
        AppThemeStyle.CRIMSON_PULSE -> if (darkTheme) CrimsonPulseDarkScheme else CrimsonPulseLightScheme
        AppThemeStyle.CYBER_NEON -> if (darkTheme) CyberNeonDarkScheme else CyberNeonLightScheme
        AppThemeStyle.SUNSET_AMBER -> if (darkTheme) SunsetAmberDarkScheme else SunsetAmberLightScheme
    }
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val animSpec = tween<Color>(durationMillis = 280)
    return target.copy(
        primary = animateColorAsState(target.primary, animSpec, label = "primary").value,
        onPrimary = animateColorAsState(target.onPrimary, animSpec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(target.primaryContainer, animSpec, label = "primaryContainer").value,
        onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, animSpec, label = "onPrimaryContainer").value,
        secondary = animateColorAsState(target.secondary, animSpec, label = "secondary").value,
        onSecondary = animateColorAsState(target.onSecondary, animSpec, label = "onSecondary").value,
        secondaryContainer = animateColorAsState(target.secondaryContainer, animSpec, label = "secondaryContainer").value,
        onSecondaryContainer = animateColorAsState(target.onSecondaryContainer, animSpec, label = "onSecondaryContainer").value,
        tertiary = animateColorAsState(target.tertiary, animSpec, label = "tertiary").value,
        tertiaryContainer = animateColorAsState(target.tertiaryContainer, animSpec, label = "tertiaryContainer").value,
        onTertiaryContainer = animateColorAsState(target.onTertiaryContainer, animSpec, label = "onTertiaryContainer").value,
        background = animateColorAsState(target.background, animSpec, label = "background").value,
        onBackground = animateColorAsState(target.onBackground, animSpec, label = "onBackground").value,
        surface = animateColorAsState(target.surface, animSpec, label = "surface").value,
        onSurface = animateColorAsState(target.onSurface, animSpec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(target.surfaceVariant, animSpec, label = "surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, animSpec, label = "onSurfaceVariant").value,
        outline = animateColorAsState(target.outline, animSpec, label = "outline").value,
        error = animateColorAsState(target.error, animSpec, label = "error").value,
        errorContainer = animateColorAsState(target.errorContainer, animSpec, label = "errorContainer").value,
        onErrorContainer = animateColorAsState(target.onErrorContainer, animSpec, label = "onErrorContainer").value
    )
}

@Composable
fun SirajTheme(
    darkTheme: Boolean = true,
    eyeComfortMode: Boolean = false,
    themeStyle: AppThemeStyle = AppThemeStyle.CLASSIC,
    uiScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val targetScheme = resolveTargetScheme(
        style = themeStyle,
        darkTheme = darkTheme,
        eyeComfortMode = eyeComfortMode
    )
    val colorScheme = animateColorScheme(targetScheme)
    val baseDensity = LocalDensity.current
    val clampedScale = uiScale.coerceIn(0.85f, 1.25f)
    val scaledDensity = Density(
        density = baseDensity.density * clampedScale,
        fontScale = baseDensity.fontScale * clampedScale
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides scaledDensity,
        LocalAppThemeStyle provides themeStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SirajTypography,
            shapes = shapesForTheme(themeStyle),
            content = content
        )
    }
}
