package br.com.comercio.presentation.ui.features.add.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.comercio.data.model.TransactionType
import br.com.comercio.presentation.theme.comercioColors

private const val MAX_INTEGER_DIGITS = 12
private const val MAX_DECIMAL_DIGITS = 2

sealed interface AmountKeypadKey {
    data class Digit(val digit: Char) : AmountKeypadKey
    data object Comma : AmountKeypadKey
    data object Backspace : AmountKeypadKey
    data object Clear : AmountKeypadKey
}

@Composable
fun AmountDisplay(
    amountText: String,
    type: TransactionType,
    errorMessage: String?,
    modifier: Modifier = Modifier
) {
    val semanticColors = MaterialTheme.comercioColors
    val isEmpty = amountText.isBlank()
    val formattedValue = formatAmountForDisplay(amountText)
    val targetAccent by animateColorAsState(
        targetValue = if (type == TransactionType.INCOME) {
            semanticColors.incomeText
        } else {
            semanticColors.expenseText
        },
        animationSpec = tween(180),
        label = "amountAccent"
    )
    val displayColor = if (isEmpty) targetAccent.copy(alpha = 0.42f) else targetAccent
    val amountFontSize = when {
        formattedValue.length > 15 -> 26.sp
        formattedValue.length > 11 -> 30.sp
        else -> 36.sp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "R$",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = targetAccent.copy(alpha = if (isEmpty) 0.45f else 0.78f),
                modifier = Modifier.padding(end = 6.dp, top = 4.dp)
            )
            Text(
                text = formattedValue,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = amountFontSize,
                    lineHeight = (amountFontSize.value + 6f).sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = displayColor,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center
            )
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun AmountKeypad(
    enabled: Boolean,
    onKeyPress: (AmountKeypadKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = listOf(
        listOf(
            AmountKeypadKey.Digit('1'),
            AmountKeypadKey.Digit('2'),
            AmountKeypadKey.Digit('3')
        ),
        listOf(
            AmountKeypadKey.Digit('4'),
            AmountKeypadKey.Digit('5'),
            AmountKeypadKey.Digit('6')
        ),
        listOf(
            AmountKeypadKey.Digit('7'),
            AmountKeypadKey.Digit('8'),
            AmountKeypadKey.Digit('9')
        ),
        listOf(
            AmountKeypadKey.Comma,
            AmountKeypadKey.Digit('0'),
            AmountKeypadKey.Backspace
        )
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowKeys.forEach { key ->
                    KeypadButton(
                        key = key,
                        enabled = enabled,
                        onPress = { onKeyPress(key) },
                        onLongPress = if (key is AmountKeypadKey.Backspace) {
                            { onKeyPress(AmountKeypadKey.Clear) }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadButton(
    key: AmountKeypadKey,
    enabled: Boolean,
    onPress: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val semanticColors = MaterialTheme.comercioColors
    val shape = RoundedCornerShape(14.dp)
    val isActionKey = key is AmountKeypadKey.Backspace || key is AmountKeypadKey.Comma
    val containerColor = if (isActionKey) {
        semanticColors.subtleSurface
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentDescriptionText = when (key) {
        is AmountKeypadKey.Digit -> key.digit.toString()
        AmountKeypadKey.Comma -> "Vírgula decimal"
        AmountKeypadKey.Backspace -> "Apagar dígito"
        AmountKeypadKey.Clear -> "Limpar valor"
    }

    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .semantics { contentDescription = contentDescriptionText },
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, semanticColors.cardBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .combinedClickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onPress,
                    onLongClick = onLongPress
                ),
            contentAlignment = Alignment.Center
        ) {
            when (key) {
                is AmountKeypadKey.Digit -> Text(
                    text = key.digit.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                AmountKeypadKey.Comma -> Text(
                    text = ",",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                AmountKeypadKey.Backspace, AmountKeypadKey.Clear -> Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

internal fun applyAmountKeypadKey(current: String, key: AmountKeypadKey): String {
    val normalized = current.trim().replace('.', ',')
    return when (key) {
        AmountKeypadKey.Clear -> ""
        AmountKeypadKey.Backspace -> normalized.dropLast(1)
        AmountKeypadKey.Comma -> {
            when {
                normalized.contains(',') -> normalized
                normalized.isEmpty() -> "0,"
                else -> "$normalized,"
            }
        }

        is AmountKeypadKey.Digit -> {
            val digit = key.digit
            val commaIndex = normalized.indexOf(',')
            if (commaIndex != -1) {
                val decimalCount = normalized.length - commaIndex - 1
                if (decimalCount >= MAX_DECIMAL_DIGITS) normalized else normalized + digit
            } else {
                when {
                    normalized == "0" -> digit.toString()
                    normalized.length >= MAX_INTEGER_DIGITS -> normalized
                    else -> normalized + digit
                }
            }
        }
    }
}

internal fun formatAmountForDisplay(raw: String): String {
    val normalized = raw.trim().replace('.', ',')
    if (normalized.isEmpty()) return "0,00"

    val commaIndex = normalized.indexOf(',')
    val integerPart = if (commaIndex == -1) normalized else normalized.substring(0, commaIndex)
    val decimalPart = if (commaIndex == -1) null else normalized.substring(commaIndex + 1)

    if (integerPart.isEmpty() || !integerPart.all(Char::isDigit)) {
        return normalized
    }

    val groupedInteger = integerPart
        .reversed()
        .chunked(3)
        .joinToString(".")
        .reversed()

    return if (decimalPart == null) {
        groupedInteger
    } else {
        "$groupedInteger,$decimalPart"
    }
}
