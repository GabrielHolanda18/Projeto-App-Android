package br.com.comercio.presentation.ui.features.recurring

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.domain.recurring.RecurringEffectivePeriod
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.features.recurring.components.ServicePresets
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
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
    fun startsOnlyNextMonthWhenUserChoosesThatOption() = runTest(dispatcher) {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.insert(any()) } returns 1L
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        fillForm(viewModel)
        viewModel.submit()
        assertTrue(viewModel.uiState.value is RecurringUiState.AwaitingInitialOccurrenceChoice)
        viewModel.chooseInitialOccurrence(false)
        advanceUntilIdle()

        val template = slot<RecurringTransactionEntity>()
        coVerify(exactly = 1) { repository.insert(capture(template)) }
        coVerify(exactly = 0) { repository.insertTransactionAndTemplate(any(), any()) }
        val expectedNextMonth = RecurringEffectivePeriod.monthStart(System.currentTimeMillis(), 1)
        assertEquals(expectedNextMonth, template.captured.createdAt)
        assertTrue(viewModel.uiState.value is RecurringUiState.Saved)
    }

    @Test
    fun createsInitialOccurrenceWhenUserChoosesCreateNow() = runTest(dispatcher) {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.insertTransactionAndTemplate(any(), any()) } just Runs
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        fillForm(viewModel)
        viewModel.onDueDayChanged(1)
        viewModel.submit()
        assertTrue(viewModel.uiState.value is RecurringUiState.AwaitingInitialOccurrenceChoice)
        viewModel.chooseInitialOccurrence(true)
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
        assertEquals(template.captured.lastProcessedPeriodKey, transaction.captured.recurringPeriodKey)
        assertTrue(template.captured.lastProcessedPeriodKey != null)
        assertTrue(viewModel.uiState.value is RecurringUiState.Saved)
    }

    @Test
    fun editingRecurrenceWaitsForStartMonthAndSavesNextMonthVersion() = runTest(dispatcher) {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        val template = RecurringTransactionEntity.create(
            name = "Salario",
            amount = java.math.BigDecimal("811.00"),
            dueDay = 5,
            category = "Salario",
            type = TransactionType.INCOME,
            frequency = RecurringFrequency.MONTHLY
        )
        coEvery { repository.getById(template.id) } returns template
        coEvery { repository.getVersionAt(any(), any()) } returns null
        coEvery { repository.updateVersion(any()) } just Runs
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        viewModel.loadForEdit(template.id)
        advanceUntilIdle()
        viewModel.onAmountChanged("900,00")
        viewModel.submit()

        assertTrue(viewModel.uiState.value is RecurringUiState.AwaitingEditStartChoice)
        viewModel.chooseEditStart(RecurringEditStart.NEXT_MONTH)
        advanceUntilIdle()

        val version = slot<RecurringTransactionVersionEntity>()
        coVerify { repository.updateVersion(capture(version)) }
        assertEquals(java.math.BigDecimal("900.00"), version.captured.amount)
        assertEquals(
            RecurringEffectivePeriod.monthStart(System.currentTimeMillis(), 1),
            version.captured.effectiveAt
        )
        assertTrue(viewModel.uiState.value is RecurringUiState.Saved)
    }

    @Test
    fun selectingAnotherPresetReplacesNameAndCategory() {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        viewModel.onPresetSelected(ServicePresets.expenses.first { it.name == "Netflix" })
        viewModel.onPresetSelected(ServicePresets.expenses.first { it.name == "HBO Max" })

        assertEquals("HBO Max", viewModel.formState.value.name)
        assertEquals("Entretenimento", viewModel.formState.value.category)
        assertEquals(TransactionType.EXPENSE, viewModel.formState.value.type)
    }

    @Test
    fun selectingSalaryPresetSetsIncomeWithoutChangingAmount() {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        viewModel.onAmountChanged("811,00")
        viewModel.onPresetSelected(ServicePresets.income.first { it.name == "Salário" })

        assertEquals("Salário", viewModel.formState.value.name)
        assertEquals("Salário", viewModel.formState.value.category)
        assertEquals(TransactionType.INCOME, viewModel.formState.value.type)
        assertEquals("811,00", viewModel.formState.value.amountText)
    }

    @Test
    fun selectingCustomPresetClearsPreviousPresetFields() {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        viewModel.onPresetSelected(ServicePresets.expenses.first { it.name == "Netflix" })
        viewModel.onAmountChanged("49,90")
        viewModel.onCustomPresetSelected(TransactionType.EXPENSE)

        assertEquals("", viewModel.formState.value.name)
        assertEquals("", viewModel.formState.value.category)
        assertEquals("49,90", viewModel.formState.value.amountText)
        assertEquals(TransactionType.EXPENSE, viewModel.formState.value.type)
    }

    private fun fillForm(viewModel: RecurringFormViewModel) {
        viewModel.onNameChanged("Plano de celular")
        viewModel.onAmountChanged("39,90")
        viewModel.onCategoryChanged("Telefone")
    }

    @Test
    fun editingCurrentMonthInCreationMonthClampsEffectiveAtToCreatedAt() = runTest(dispatcher) {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        val template = RecurringTransactionEntity.create(
            name = "Streaming",
            amount = java.math.BigDecimal("50.00"),
            dueDay = 15,
            category = "Assinaturas",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        )
        coEvery { repository.getById(template.id) } returns template
        coEvery { repository.getVersionAt(any(), any()) } returns null
        coEvery { repository.updateVersion(any()) } just Runs
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        viewModel.loadForEdit(template.id)
        advanceUntilIdle()
        viewModel.onAmountChanged("65,00")
        viewModel.submit()
        viewModel.chooseEditStart(RecurringEditStart.CURRENT_MONTH)
        advanceUntilIdle()

        val version = slot<RecurringTransactionVersionEntity>()
        coVerify(exactly = 1) { repository.updateVersion(capture(version)) }
        assertEquals(template.createdAt, version.captured.effectiveAt)
        assertEquals(java.math.BigDecimal("65.00"), version.captured.amount)
    }

    @Test
    fun editingCurrentMonthOfNextMonthRecurrenceKeepsNextMonthEffectiveAt() = runTest(dispatcher) {
        val repository = mockk<RecurringTransactionRepository>()
        val transactionRepository = mockk<TransactionRepository>()
        every { transactionRepository.observeCategories() } returns flowOf(emptyList())
        val nextMonthStart = RecurringEffectivePeriod.monthStart(System.currentTimeMillis(), 1)
        val template = RecurringTransactionEntity.create(
            name = "Academia",
            amount = java.math.BigDecimal("120.00"),
            dueDay = 5,
            category = "Saude",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        ).copy(createdAt = nextMonthStart)
        coEvery { repository.getById(template.id) } returns template
        coEvery { repository.getVersionAt(any(), any()) } returns null
        coEvery { repository.updateVersion(any()) } just Runs
        val viewModel = RecurringFormViewModel(repository, transactionRepository)

        viewModel.loadForEdit(template.id)
        advanceUntilIdle()
        viewModel.onAmountChanged("135,00")
        viewModel.submit()
        viewModel.chooseEditStart(RecurringEditStart.CURRENT_MONTH)
        advanceUntilIdle()

        val version = slot<RecurringTransactionVersionEntity>()
        coVerify(exactly = 1) { repository.updateVersion(capture(version)) }
        assertEquals(nextMonthStart, version.captured.effectiveAt)
        assertEquals(java.math.BigDecimal("135.00"), version.captured.amount)
    }
}
