package br.com.comercio.presentation.ui.features.add

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.recurring.RecurringEffectivePeriod
import br.com.comercio.presentation.ui.features.recurring.RecurringEditStart
import io.mockk.Runs
import io.mockk.just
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

    @Test
    fun editingHistoricalRecurringUsesCurrentMonthInsteadOfExistingTimestamp() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        val threeMonthsAgo = RecurringEffectivePeriod.monthStart(System.currentTimeMillis(), -3)
        val template = RecurringTransactionEntity.create(
            name = "Internet",
            amount = BigDecimal("100.00"),
            dueDay = 10,
            category = "Servicos",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        ).copy(createdAt = threeMonthsAgo)
        val historicalTx = TransactionEntity.create(
            type = TransactionType.EXPENSE,
            amount = BigDecimal("100.00"),
            category = "Servicos",
            timestamp = threeMonthsAgo,
            description = "Internet",
            recurringTransactionId = template.id,
            recurringPeriodKey = "legacy"
        )
        every { repository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.getById(historicalTx.id) } returns historicalTx
        coEvery { recurringRepository.getById(template.id) } returns template
        coEvery { recurringRepository.getVersionAt(template.id, threeMonthsAgo) } returns null
        coEvery { recurringRepository.updateTransactionAndVersion(any(), any()) } just Runs

        val viewModel = AddTransactionViewModel(repository, recurringRepository)
        viewModel.loadForEdit(historicalTx.id)
        advanceUntilIdle()
        viewModel.onAmountChanged("120,00")
        viewModel.submit()
        viewModel.chooseRecurringEditScope(RecurringEditScope.THIS_AND_FUTURE)
        viewModel.chooseRecurringEditStart(RecurringEditStart.CURRENT_MONTH)
        advanceUntilIdle()

        val version = slot<RecurringTransactionVersionEntity>()
        coVerify(exactly = 1) {
            recurringRepository.updateTransactionAndVersion(any(), capture(version))
        }
        val expectedStart = RecurringEffectivePeriod.monthStart(System.currentTimeMillis(), 0)
        assertEquals(expectedStart, version.captured.effectiveAt)
        assertTrue(version.captured.effectiveAt > historicalTx.timestamp)
    }

    @Test
    fun editingCurrentMonthOfNextMonthRecurrenceUsesTemplateCreatedAt() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        val nextMonthStart = RecurringEffectivePeriod.monthStart(System.currentTimeMillis(), 1)
        val template = RecurringTransactionEntity.create(
            name = "Academia",
            amount = BigDecimal("120.00"),
            dueDay = 5,
            category = "Saude",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        ).copy(createdAt = nextMonthStart)
        val tx = TransactionEntity.create(
            type = TransactionType.EXPENSE,
            amount = BigDecimal("120.00"),
            category = "Saude",
            timestamp = System.currentTimeMillis(),
            description = "Academia",
            recurringTransactionId = template.id,
            recurringPeriodKey = "initial"
        )
        every { repository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.getById(tx.id) } returns tx
        coEvery { recurringRepository.getById(template.id) } returns template
        coEvery { recurringRepository.getVersionAt(template.id, tx.timestamp) } returns null
        coEvery { recurringRepository.updateTransactionAndVersion(any(), any()) } just Runs

        val viewModel = AddTransactionViewModel(repository, recurringRepository)
        viewModel.loadForEdit(tx.id)
        advanceUntilIdle()
        viewModel.onAmountChanged("140,00")
        viewModel.submit()
        viewModel.chooseRecurringEditScope(RecurringEditScope.THIS_AND_FUTURE)
        viewModel.chooseRecurringEditStart(RecurringEditStart.CURRENT_MONTH)
        advanceUntilIdle()

        val version = slot<RecurringTransactionVersionEntity>()
        coVerify(exactly = 1) {
            recurringRepository.updateTransactionAndVersion(any(), capture(version))
        }
        assertEquals(nextMonthStart, version.captured.effectiveAt)
        assertEquals(BigDecimal("140.00"), version.captured.amount)
    }
}
