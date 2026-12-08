package com.receiptsense.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic colours the Material palette has no slot for. Warning and success carry
 * protection status; they are always paired with an icon and a text label so status is
 * never conveyed by colour alone.
 */
@Immutable
data class ExtendedColors(
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val attention: Color,
    val onAttention: Color,
    val attentionContainer: Color,
    val onAttentionContainer: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val urgentContainer: Color,
    val onUrgentContainer: Color,
    val accentSurface: Color,
    val onAccentSurface: Color,
)

val LightExtendedColors = ExtendedColors(
    warning = LightWarning,
    onWarning = LightOnWarning,
    warningContainer = LightWarningContainer,
    onWarningContainer = LightOnWarningContainer,
    attention = LightAttention,
    onAttention = LightOnAttention,
    attentionContainer = LightAttentionContainer,
    onAttentionContainer = LightOnAttentionContainer,
    success = LightSuccess,
    onSuccess = LightOnSuccess,
    successContainer = LightSuccessContainer,
    onSuccessContainer = LightOnSuccessContainer,
    urgentContainer = LightErrorContainer,
    onUrgentContainer = LightOnErrorContainer,
    accentSurface = LightAccentSurface,
    onAccentSurface = LightOnAccentSurface,
)

val DarkExtendedColors = ExtendedColors(
    warning = DarkWarning,
    onWarning = DarkOnWarning,
    warningContainer = DarkWarningContainer,
    onWarningContainer = DarkOnWarningContainer,
    attention = DarkAttention,
    onAttention = DarkOnAttention,
    attentionContainer = DarkAttentionContainer,
    onAttentionContainer = DarkOnAttentionContainer,
    success = DarkSuccess,
    onSuccess = DarkOnSuccess,
    successContainer = DarkSuccessContainer,
    onSuccessContainer = DarkOnSuccessContainer,
    urgentContainer = DarkErrorContainer,
    onUrgentContainer = DarkOnErrorContainer,
    accentSurface = DarkAccentSurface,
    onAccentSurface = DarkOnAccentSurface,
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/** True when the dark scheme is in force, for the few surfaces that flip between tonal roles. */
val LocalDarkTheme = staticCompositionLocalOf { false }

/** High-contrast borders and sharpened secondary labels for accessibility. */
val LocalHighContrast = staticCompositionLocalOf { false }

/** Larger touch targets and extra breathing room for one-handed accessibility. */
val LocalComfortableMode = staticCompositionLocalOf { false }
