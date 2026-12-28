package com.eatsoon.app.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.eatsoon.app.domain.expiry.ExpiryBucket

@Immutable
data class EatSoonPalette(
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val cardSecondary: Color,
    val barSurface: Color,
    val pill: Color,
    val pillStrong: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val blue: Color,
    val blueBg: Color,
    val red: Color,
    val redBg: Color,
    val orange: Color,
    val orangeText: Color,
    val orangeBg: Color,
    val yellow: Color,
    val yellowText: Color,
    val yellowBg: Color,
    val green: Color,
    val greenText: Color,
    val greenBg: Color,
    val switchOff: Color,
    val wheelBand: Color,
    val segActive: Color,
    val toastBg: Color,
    val toastText: Color,
    val backdrop: Color
) {
    fun accentFor(bucket: ExpiryBucket): Color = when (bucket) {
        ExpiryBucket.EXPIRED -> red
        ExpiryBucket.THIS_MONTH -> orange
        ExpiryBucket.NEXT_MONTH -> yellow
        ExpiryBucket.SAFE -> green
    }

    fun badgeTextFor(bucket: ExpiryBucket): Color = when (bucket) {
        ExpiryBucket.EXPIRED -> red
        ExpiryBucket.THIS_MONTH -> orangeText
        ExpiryBucket.NEXT_MONTH -> yellowText
        ExpiryBucket.SAFE -> greenText
    }

    fun badgeBgFor(bucket: ExpiryBucket): Color = when (bucket) {
        ExpiryBucket.EXPIRED -> redBg
        ExpiryBucket.THIS_MONTH -> orangeBg
        ExpiryBucket.NEXT_MONTH -> yellowBg
        ExpiryBucket.SAFE -> greenBg
    }

    fun onSolidFor(bucket: ExpiryBucket): Color = when (bucket) {
        ExpiryBucket.NEXT_MONTH -> Color(0xFF1C1C1E)
        else -> Color.White
    }
}

val LightEatSoonPalette = EatSoonPalette(
    isDark = false,
    background = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    cardSecondary = Color(0xFFE5E5EA),
    barSurface = Color(0xF2F9F9F9),
    pill = Color(0x1F767680),
    pillStrong = Color(0x33767680),
    divider = Color(0x263C3C43),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xA63C3C43),
    textTertiary = Color(0x613C3C43),
    blue = Color(0xFF007AFF),
    blueBg = Color(0x1F007AFF),
    red = Color(0xFFFF3B30),
    redBg = Color(0x1FFF3B30),
    orange = Color(0xFFFF9500),
    orangeText = Color(0xFFC96A00),
    orangeBg = Color(0x24FF9500),
    yellow = Color(0xFFFFCC00),
    yellowText = Color(0xFF8A6800),
    yellowBg = Color(0x33FFCC00),
    green = Color(0xFF34C759),
    greenText = Color(0xFF1E8A3A),
    greenBg = Color(0x2434C759),
    switchOff = Color(0x2E787880),
    wheelBand = Color(0x1F767680),
    segActive = Color(0xFFFFFFFF),
    toastBg = Color(0xEB1C1C1E),
    toastText = Color(0xFFFFFFFF),
    backdrop = Color(0x52000000)
)

val DarkEatSoonPalette = EatSoonPalette(
    isDark = true,
    background = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    cardSecondary = Color(0xFF2C2C2E),
    barSurface = Color(0xEB161618),
    pill = Color(0x42767680),
    pillStrong = Color(0x61767680),
    divider = Color(0x73545458),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0x9EEBEBF5),
    textTertiary = Color(0x59EBEBF5),
    blue = Color(0xFF0A84FF),
    blueBg = Color(0x330A84FF),
    red = Color(0xFFFF453A),
    redBg = Color(0x33FF453A),
    orange = Color(0xFFFF9F0A),
    orangeText = Color(0xFFFFB340),
    orangeBg = Color(0x33FF9F0A),
    yellow = Color(0xFFFFD60A),
    yellowText = Color(0xFFFFE14D),
    yellowBg = Color(0x2EFFD60A),
    green = Color(0xFF30D158),
    greenText = Color(0xFF4CE071),
    greenBg = Color(0x2E30D158),
    switchOff = Color(0x5C787880),
    wheelBand = Color(0x42767680),
    segActive = Color(0xFF636366),
    toastBg = Color(0xF22C2C2E),
    toastText = Color(0xFFFFFFFF),
    backdrop = Color(0x94000000)
)

val LocalEatSoonPalette = staticCompositionLocalOf { LightEatSoonPalette }

object EatSoonTheme {
    val palette: EatSoonPalette
        @Composable get() = LocalEatSoonPalette.current
}

@Composable
fun EatSoonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkEatSoonPalette else LightEatSoonPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.blue,
            background = palette.background,
            surface = palette.card,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.red
        )
    } else {
        lightColorScheme(
            primary = palette.blue,
            background = palette.background,
            surface = palette.card,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.red
        )
    }

    CompositionLocalProvider(LocalEatSoonPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

/**
 * Subtle iOS-like damped spring press feedback without Material ink ripples.
 */
fun Modifier.iosPressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.97f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleDown else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "iosPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}
