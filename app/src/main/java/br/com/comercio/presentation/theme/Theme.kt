package br.com.comercio.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class SemanticColors(
    val income: Color,
    val expense: Color,
    val incomeText: Color,
    val expenseText: Color
)

private val semanticColors = SemanticColors(
    income = Income,
    expense = Expense,
    incomeText = IncomeText,
    expenseText = ExpenseText
)

val LocalSemanticColors = staticCompositionLocalOf { semanticColors }

val MaterialTheme.comercioColors: SemanticColors
    @Composable get() = LocalSemanticColors.current

private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    background = Background,
    onBackground = OnBackground,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = OnSurfaceVariant,
    outline = Outline,
    error = Error,
    onError = OnError,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

@Composable
fun ComercioTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = LightColors,
            typography = Typography,
            content = content
        )
    }
}