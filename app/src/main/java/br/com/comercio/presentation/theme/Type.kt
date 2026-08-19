package br.com.comercio.presentation.theme

import androidx.compose.material3.Typography

private val Base = Typography()

val Typography = Base.copy(
    headlineSmall = Base.headlineSmall.copy(fontFeatureSettings = "tnum"),
    titleLarge = Base.titleLarge.copy(fontFeatureSettings = "tnum"),
    titleMedium = Base.titleMedium.copy(fontFeatureSettings = "tnum"),
    titleSmall = Base.titleSmall.copy(fontFeatureSettings = "tnum"),
    bodyLarge = Base.bodyLarge.copy(fontFeatureSettings = "tnum"),
    bodyMedium = Base.bodyMedium.copy(fontFeatureSettings = "tnum")
)