package br.com.comercio.presentation.ui.features.recurring

import br.com.comercio.data.model.RecurringFrequency
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringValidatorTest {

    @Test
    fun validMonthlyStateIsAccepted() {
        val result = RecurringValidator.validate(
            RecurringFormState(
                name = "Netflix",
                amountText = "39,90",
                category = "Entretenimento",
                dueDay = 21
            )
        )

        assertTrue(result is RecurringValidationResult.Valid)
    }

    @Test
    fun invalidStateReportsRequiredFieldsAndDueDay() {
        val result = RecurringValidator.validate(
            RecurringFormState(amountText = "0", dueDay = 32)
        ) as RecurringValidationResult.Invalid

        assertTrue(result.errors.contains(RecurringValidationError.EmptyName))
        assertTrue(result.errors.contains(RecurringValidationError.AmountMustBePositive))
        assertTrue(result.errors.contains(RecurringValidationError.EmptyCategory))
        assertTrue(result.errors.contains(RecurringValidationError.InvalidDueDay))
    }

    @Test
    fun annualStateRequiresDueMonth() {
        val result = RecurringValidator.validate(
            RecurringFormState(
                name = "Seguro",
                amountText = "100",
                category = "Contas",
                frequency = RecurringFrequency.ANNUAL,
                dueDay = 10
            )
        ) as RecurringValidationResult.Invalid

        assertTrue(result.errors.contains(RecurringValidationError.InvalidDueMonth))
    }

    @Test
    fun amountWithMoreThanTwoDecimalPlacesIsRejected() {
        val result = RecurringValidator.validate(
            RecurringFormState(
                name = "Plano",
                amountText = "10,999",
                category = "Contas"
            )
        ) as RecurringValidationResult.Invalid

        assertTrue(result.errors.contains(RecurringValidationError.InvalidAmount))
    }
}
