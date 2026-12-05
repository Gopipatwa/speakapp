package com.speakpractice.core.design.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight

private val Base = Typography()

/** Bold, large display styles for the expressive look. */
val SpeakTypography = Base.copy(
    displayLarge = Base.displayLarge.copy(fontWeight = FontWeight.Black),
    displayMedium = Base.displayMedium.copy(fontWeight = FontWeight.Black),
    headlineLarge = Base.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Bold),
)
