package br.com.comercio.presentation.ui.features.add

import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.TransactionType
import java.math.BigDecimal

sealed interface TransactionValidationError {

    data object InvalidAmount : TransactionValidationError

    data object AmountMustBePositive : TransactionValidationError

    data object EmptyCategory : TransactionValidationError

    data object InvalidDueDay : TransactionValidationError

    data object InvalidDueMonth : TransactionValidationError
}

data class ValidatedTransaction(
    val type: TransactionType,
    val amount: BigDecimal,
    val category: String,
    val description: String
)

sealed interface TransactionValidationResult {

    data class Valid(val transaction: ValidatedTransaction) : TransactionValidationResult

    data class Invalid(val errors: List<TransactionValidationError>) : TransactionValidationResult
}

object TransactionValidator {

    fun validate(form: AddTransactionFormState): TransactionValidationResult {
        val errors = mutableListOf<TransactionValidationError>()
        val amount = parseAmount(form.amountText)

        when {
            amount == null -> errors += TransactionValidationError.InvalidAmount
            amount <= BigDecimal.ZERO -> errors += TransactionValidationError.AmountMustBePositive
        }

        if (form.categoryText.isBlank()) {
            errors += TransactionValidationError.EmptyCategory
        }

        if (form.isRecurring) {
            if (form.dueDay !in 1..31) {
                errors += TransactionValidationError.InvalidDueDay
            }
            if (form.frequency == RecurringFrequency.ANNUAL && form.dueMonth == null) {
                errors += TransactionValidationError.InvalidDueMonth
            }
        }

        if (amount != null && errors.isEmpty()) {
            return TransactionValidationResult.Valid(
                ValidatedTransaction(
                    type = form.type,
                    amount = amount,
                    category = form.categoryText.trim(),
                    description = form.descriptionText.trim()
                )
            )
        }

        return TransactionValidationResult.Invalid(errors)
    }

    private fun parseAmount(input: String): BigDecimal? {
        val cleaned = input.trim().replace(',', '.')
        if (cleaned.isEmpty() || cleaned.length > 24) return null
        return runCatching {
            cleaned.toBigDecimal().also { amount ->
                require(amount.scale() <= 2)
                amount.movePointRight(2).longValueExact()
            }
        }.getOrNull()
    }
}
