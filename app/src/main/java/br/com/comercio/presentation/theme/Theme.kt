package br.com.comercio.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

data class SemanticColors(
    val income: Color,
    val expense: Color,
    val incomeText: Color,
    val expenseText: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color
)

private val lightSemanticColors = SemanticColors(
    income = Income,
    expense = Expense,
    incomeText = IncomeText,
    expenseText = ExpenseText,
    incomeContainer = IncomeContainer,
    onIncomeContainer = OnIncomeContainer,
    expenseContainer = ExpenseContainer,
    onExpenseContainer = OnExpenseContainer
)

private val darkSemanticColors = SemanticColors(
    income = Color(0xFF81C784),
    expense = Color(0xFFE57373),
    incomeText = Color(0xFFA2E9A5),
    expenseText = Color(0xFFFFB4AB),
    incomeContainer = Color(0xFF1E1E1E),
    onIncomeContainer = Color.White,
    expenseContainer = Color(0xFF1E1E1E),
    onExpenseContainer = Color.White
)

val LocalSemanticColors = staticCompositionLocalOf { lightSemanticColors }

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
    error = Error,
    onError = OnError,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA2E9A5),
    onPrimary = Color(0xFF12351E),
    primaryContainer = Color(0xFF242424),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFB8C9C1),
    onSecondary = Color(0xFF20312A),
    secondaryContainer = Color(0xFF242424),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFFE4C59E),
    onTertiary = Color(0xFF3A2A17),
    tertiaryContainer = Color(0xFF242424),
    onTertiaryContainer = Color.White,
    background = Color(0xFF121212),
    onBackground = Color.White,
    surface = Color(0xFF121212),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color(0xFF9E9E9E),
    outline = Color(0xFF626262),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF68001D),
    errorContainer = Color(0xFF362427),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun ComercioTheme(
    darkTheme: Boolean = false,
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
