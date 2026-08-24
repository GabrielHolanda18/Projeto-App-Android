package br.com.comercio.presentation.ui.features.add

import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionValidatorTest {

    @Test
    fun amountWithMoreThanTwoDecimalPlacesIsRejected() {
        val result = TransactionValidator.validate(
            AddTransactionFormState(
                amountText = "10,999",
                categoryText = "Mercado"
            )
        ) as TransactionValidationResult.Invalid

        assertTrue(result.errors.contains(TransactionValidationError.InvalidAmount))
    }

    @Test
    fun amountOutsideCentsLongRangeIsRejected() {
        val result = TransactionValidator.validate(
            AddTransactionFormState(
                amountText = "999999999999999999999999",
                categoryText = "Mercado"
            )
        ) as TransactionValidationResult.Invalid

        assertTrue(result.errors.contains(TransactionValidationError.InvalidAmount))
    }
}
