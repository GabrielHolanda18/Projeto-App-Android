package br.com.comercio.presentation.ui.features.recurring

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RecurringFormViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun savesOnlyTemplateByDefault() = runTest(dispatcher) {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.insert(any()) } returns 1L
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        fillForm(viewModel)
        viewModel.submit()
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.insert(any()) }
        coVerify(exactly = 0) { repository.insertTransactionAndTemplate(any(), any()) }
        assertTrue(viewModel.uiState.value is RecurringUiState.Saved)
    }

    @Test
    fun createsInitialOccurrenceWhenOptionIsEnabled() = runTest(dispatcher) {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.insertTransactionAndTemplate(any(), any()) } just Runs
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        fillForm(viewModel)
        viewModel.onCreateInitialOccurrenceChanged(true)
        viewModel.onDueDayChanged(Calendar.getInstance().get(Calendar.DAY_OF_MONTH))
        viewModel.submit()
        advanceUntilIdle()

        val transaction = slot<TransactionEntity>()
        val template = slot<br.com.comercio.data.model.RecurringTransactionEntity>()
        coVerify {
            repository.insertTransactionAndTemplate(
                capture(transaction),
                capture(template)
            )
        }
        assertEquals(template.captured.id, transaction.captured.recurringTransactionId)
        assertEquals("Plano de celular", transaction.captured.description)
        assertTrue(viewModel.uiState.value is RecurringUiState.Saved)
    }

    private fun fillForm(viewModel: RecurringFormViewModel) {
        viewModel.onNameChanged("Plano de celular")
        viewModel.onAmountChanged("39,90")
        viewModel.onCategoryChanged("Telefone")
    }
}
