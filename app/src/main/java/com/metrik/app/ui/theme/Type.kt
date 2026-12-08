package com.metrik.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Crisp, slightly heavier type for readability on job sites. */
val MetrikTypography: Typography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    )
}

/** Sunlight mode: everything one weight heavier and body text a touch larger. */
val SunlightTypography: Typography = MetrikTypography.run {
    fun TextStyle.heavier(min: FontWeight) =
        copy(fontWeight = if ((fontWeight?.weight ?: 400) < min.weight) min else fontWeight)
    copy(
        bodyLarge = bodyLarge.heavier(FontWeight.Medium).copy(fontSize = 17.sp),
        bodyMedium = bodyMedium.heavier(FontWeight.Medium).copy(fontSize = 15.sp),
        bodySmall = bodySmall.heavier(FontWeight.Medium),
        titleLarge = titleLarge.heavier(FontWeight.Bold),
        titleMedium = titleMedium.heavier(FontWeight.Bold),
        titleSmall = titleSmall.heavier(FontWeight.Bold),
        labelLarge = labelLarge.heavier(FontWeight.Bold),
        labelMedium = labelMedium.heavier(FontWeight.Bold),
        labelSmall = labelSmall.heavier(FontWeight.Bold),
    )
}
