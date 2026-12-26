package com.focusgate.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Default = Typography()

val FocusGateTypography = Typography(
    displaySmall = Default.displaySmall.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = Default.headlineLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = Default.headlineMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = Default.headlineSmall.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = Default.titleLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = Default.titleMedium.copy(
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = Default.titleSmall.copy(
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = Default.bodyLarge.copy(
        lineHeight = 23.sp,
    ),
    bodyMedium = Default.bodyMedium.copy(
        lineHeight = 20.sp,
    ),
    bodySmall = Default.bodySmall.copy(
        lineHeight = 17.sp,
    ),
    labelLarge = Default.labelLarge.copy(
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = Default.labelMedium.copy(
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = Default.labelSmall.copy(
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
    ),
)

/** Monospace-ish style used for typed confirmation phrases. */
val ConfirmationTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 16.sp,
    fontWeight = FontWeight.Medium,
)
