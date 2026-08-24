package br.com.comercio.presentation.ui.features.recurring

import br.com.comercio.data.model.RecurringFrequency
import java.math.BigDecimal

sealed class RecurringValidationResult {
    data object Valid : RecurringValidationResult()
    data class Invalid(val errors: Set<RecurringValidationError>) : RecurringValidationResult()
}

enum class RecurringValidationError {
    EmptyName, InvalidAmount, AmountMustBePositive, EmptyCategory, InvalidDueDay,
    InvalidDueMonth
}

object RecurringValidator {

    fun validate(state: RecurringFormState): RecurringValidationResult {
        val errors = mutableSetOf<RecurringValidationError>()

        if (state.name.isBlank()) errors.add(RecurringValidationError.EmptyName)

        val amount = parseAmount(state.amountText)
        if (amount == null) {
            errors.add(RecurringValidationError.InvalidAmount)
        } else if (amount.signum() <= 0) {
            errors.add(RecurringValidationError.AmountMustBePositive)
        }

        if (state.category.isBlank()) errors.add(RecurringValidationError.EmptyCategory)
        if (state.dueDay !in 1..31) errors.add(RecurringValidationError.InvalidDueDay)

        if (state.frequency == RecurringFrequency.ANNUAL && state.dueMonth == null) {
            errors.add(RecurringValidationError.InvalidDueMonth)
        }

        return if (errors.isEmpty()) RecurringValidationResult.Valid
        else RecurringValidationResult.Invalid(errors)
    }

    private fun parseAmount(text: String): BigDecimal? {
        return try {
            text.replace(",", ".").trim().toBigDecimal().also { amount ->
                require(amount.scale() <= 2)
                amount.movePointRight(2).longValueExact()
            }
        } catch (_: NumberFormatException) {
            null
        } catch (_: ArithmeticException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
