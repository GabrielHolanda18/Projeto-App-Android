package br.com.comercio.presentation.ui.features.add

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.features.recurring.components.ServicePresets
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.math.BigDecimal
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

class AddTransactionViewModelTest {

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
    fun happyPathPersistsValidTransactionExactlyOnce() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.insert(any()) } returns 1L
        coEvery { recurringRepository.insert(any()) } returns 1L

        val viewModel = AddTransactionViewModel(repository, recurringRepository)
        viewModel.onTypeSelected(TransactionType.INCOME)
        viewModel.onAmountChanged("49,90")
        viewModel.onCategoryChanged("Mercado")
        viewModel.onDescriptionChanged("Compras da semana")
        viewModel.submit()
        advanceUntilIdle()

        val captured = slot<TransactionEntity>()
        coVerify(exactly = 1) { repository.insert(capture(captured)) }
        assertTrue(viewModel.uiState.value is AddTransactionUiState.Saved)
        assertEquals(TransactionType.INCOME, captured.captured.type)
        assertEquals(BigDecimal("49.90"), captured.captured.amount)
        assertEquals("Mercado", captured.captured.category)
        assertTrue(captured.captured.id.isNotBlank())
    }

    @Test
    fun negativeAmountIsRejectedAndNeverPersisted() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.onAmountChanged("-5")
        viewModel.onCategoryChanged("Categoria")
        viewModel.onDescriptionChanged("Descrição")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value as AddTransactionUiState.ValidationError
        assertTrue(state.errors.contains(TransactionValidationError.AmountMustBePositive))
        coVerify(exactly = 0) { repository.insert(any()) }
    }

    @Test
    fun emptyAmountIsRejected() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.onAmountChanged("")
        viewModel.onCategoryChanged("c")
        viewModel.onDescriptionChanged("d")
        viewModel.submit()

        val state = viewModel.uiState.value as AddTransactionUiState.ValidationError
        assertTrue(state.errors.contains(TransactionValidationError.InvalidAmount))
        coVerify(exactly = 0) { repository.insert(any()) }
    }

    @Test
    fun blankCategoryIsRejected() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.onAmountChanged("10")
        viewModel.onCategoryChanged("   ")
        viewModel.onDescriptionChanged("d")
        viewModel.submit()

        val state = viewModel.uiState.value as AddTransactionUiState.ValidationError
        assertTrue(state.errors.contains(TransactionValidationError.EmptyCategory))
        coVerify(exactly = 0) { repository.insert(any()) }
    }

    @Test
    fun blankDescriptionIsAccepted() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.insert(any()) } returns 1L
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.onAmountChanged("10")
        viewModel.onCategoryChanged("c")
        viewModel.onDescriptionChanged("")
        viewModel.submit()
        advanceUntilIdle()

        val captured = slot<TransactionEntity>()
        coVerify(exactly = 1) { repository.insert(capture(captured)) }
        assertTrue(viewModel.uiState.value is AddTransactionUiState.Saved)
        assertEquals("", captured.captured.description)
    }

    @Test
    fun doubleSubmitPersistsOnlyOnce() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.insert(any()) } returns 1L
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.onAmountChanged("10")
        viewModel.onCategoryChanged("c")
        viewModel.onDescriptionChanged("d")
        viewModel.submit()
        viewModel.submit()
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.insert(any()) }
        assertTrue(viewModel.uiState.value is AddTransactionUiState.Saved)
    }

    @Test
    fun selectingIncomePresetKeepsIncomeTypeAndMakesTransactionRecurring() {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.onPresetSelected(ServicePresets.income.first { it.name == "Salário" })

        assertEquals(TransactionType.INCOME, viewModel.formState.value.type)
        assertEquals("Salário", viewModel.formState.value.categoryText)
        assertEquals("Salário", viewModel.formState.value.descriptionText)
        assertTrue(viewModel.formState.value.isRecurring)
    }

    @Test
    fun selectingCustomPresetClearsDescriptionAndCategoryButPreservesAmountAndType() {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.onPresetSelected(ServicePresets.expenses.first { it.name == "Netflix" })
        viewModel.onAmountChanged("49,90")
        viewModel.onCustomPresetSelected(TransactionType.EXPENSE)

        assertEquals("", viewModel.formState.value.categoryText)
        assertEquals("", viewModel.formState.value.descriptionText)
        assertEquals("49,90", viewModel.formState.value.amountText)
        assertEquals(TransactionType.EXPENSE, viewModel.formState.value.type)
        assertTrue(viewModel.formState.value.isRecurring)
    }
}
