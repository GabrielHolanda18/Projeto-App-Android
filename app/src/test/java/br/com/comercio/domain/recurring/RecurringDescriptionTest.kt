package br.com.comercio.domain.recurring

import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringDescriptionTest {

    @Test
    fun removesEveryRepeatedAutomaticSuffix() {
        val description = "Salário (recorrência automática) (recorrência automática)"

        assertEquals("Salário", RecurringDescription.withoutAutomaticSuffix(description))
    }

    @Test
    fun generatedDescriptionHasSingleAutomaticSuffix() {
        val description = RecurringDescription.generated(
            "Salário (recorrência automática)"
        )

        assertEquals("Salário (recorrência automática)", description)
    }
}
