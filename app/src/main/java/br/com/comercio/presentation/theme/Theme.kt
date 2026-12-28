package br.com.comercio.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class SemanticColors(
    val income: Color,
    val expense: Color,
    val incomeText: Color,
    val expenseText: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
    val headerGradientTop: Color,
    val accentIndigo: Color
)

private val lightSemanticColors = SemanticColors(
    income = Income,
    expense = Expense,
    incomeText = IncomeText,
    expenseText = ExpenseText,
    incomeContainer = IncomeContainer,
    onIncomeContainer = OnIncomeContainer,
    expenseContainer = ExpenseContainer,
    onExpenseContainer = OnExpenseContainer,
    cardBorder = NeutralOutline,
    subtleSurface = NeutralSurfaceVariant,
    headerGradientTop = LightHeaderGradientTop,
    accentIndigo = LightAccentIndigo
)

private val darkSemanticColors = SemanticColors(
    income = DarkIncome,
    expense = DarkExpense,
    incomeText = DarkIncomeText,
    expenseText = DarkExpenseText,
    incomeContainer = DarkIncomeContainer,
    onIncomeContainer = DarkOnIncomeContainer,
    expenseContainer = DarkExpenseContainer,
    onExpenseContainer = DarkOnExpenseContainer,
    cardBorder = DarkCardBorder,
    subtleSurface = DarkSubtleSurface,
    headerGradientTop = DarkHeaderGradientTop,
    accentIndigo = DarkAccentIndigo
)

val LocalSemanticColors = staticCompositionLocalOf { darkSemanticColors }

val LocalPrivacyMode = staticCompositionLocalOf { false }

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
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    tertiaryContainer = TertiaryContainer,
    onTertiaryContainer = OnTertiaryContainer,
    background = Background,
    onBackground = OnBackground,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = OnSurfaceVariant,
    outline = Outline,
    outlineVariant = NeutralOutline,
    error = Error,
    onError = OnError,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkCardBorder,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun ComercioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalSemanticColors provides if (darkTheme) darkSemanticColors else lightSemanticColors
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = AppShapes,
            typography = Typography,
            content = content
        )
    }
}
