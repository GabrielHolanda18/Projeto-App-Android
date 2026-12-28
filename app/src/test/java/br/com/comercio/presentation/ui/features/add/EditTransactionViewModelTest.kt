package br.com.comercio.presentation.ui.features.add

import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.domain.recurring.RecurringEffectivePeriod
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.Runs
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

class EditTransactionViewModelTest {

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
    fun editUpdatesExistingTransactionWithoutChangingIdentity() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val existing = TransactionEntity.create(
            type = TransactionType.EXPENSE,
            amount = BigDecimal("10.00"),
            category = "Mercado",
            timestamp = 123L,
            description = "Antes"
        )
        coEvery { repository.getById(existing.id) } returns existing
        coEvery { repository.update(any()) } just Runs
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.loadForEdit(existing.id)
        advanceUntilIdle()
        viewModel.onAmountChanged("12,50")
        viewModel.onDescriptionChanged("Depois")
        viewModel.submit()
        advanceUntilIdle()

        val captured = slot<TransactionEntity>()
        coVerify(exactly = 1) { repository.update(capture(captured)) }
        coVerify(exactly = 0) { repository.insert(any()) }
        assertTrue(viewModel.uiState.value is AddTransactionUiState.Saved)
        assertEquals(existing.id, captured.captured.id)
        assertEquals(existing.timestamp, captured.captured.timestamp)
        assertEquals(BigDecimal("12.50"), captured.captured.amount)
        assertEquals("Depois", captured.captured.description)
    }

    @Test
    fun missingEditIsNeverInserted() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        coEvery { repository.getById("missing") } returns null
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.loadForEdit("missing")
        advanceUntilIdle()
        viewModel.onAmountChanged("10")
        viewModel.onCategoryChanged("Mercado")
        viewModel.submit()
        advanceUntilIdle()

        coVerify(exactly = 0) { repository.insert(any()) }
        coVerify(exactly = 0) { repository.update(any()) }
        assertTrue(viewModel.uiState.value is AddTransactionUiState.SaveError)
    }

    @Test
    fun enablingRecurrenceDuringEditUpdatesExistingTransactionAndCreatesTemplate() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val existing = TransactionEntity.create(
            type = TransactionType.EXPENSE,
            amount = BigDecimal("28.00"),
            category = "Despesa",
            timestamp = 123L,
            description = "Conta"
        )
        coEvery { repository.getById(existing.id) } returns existing
        coEvery { recurringRepository.updateTransactionAndInsertTemplate(any(), any()) } just Runs
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.loadForEdit(existing.id)
        advanceUntilIdle()
        viewModel.onRecurringChanged(true)
        viewModel.submit()
        advanceUntilIdle()

        val capturedTransaction = slot<TransactionEntity>()
        val capturedTemplate = slot<RecurringTransactionEntity>()
        coVerify(exactly = 1) {
            recurringRepository.updateTransactionAndInsertTemplate(
                capture(capturedTransaction),
                capture(capturedTemplate)
            )
        }
        coVerify(exactly = 0) { recurringRepository.insertTransactionAndTemplate(any(), any()) }
        assertEquals(existing.id, capturedTransaction.captured.id)
        assertTrue(capturedTransaction.captured.recurringTransactionId == capturedTemplate.captured.id)
        assertTrue(viewModel.uiState.value is AddTransactionUiState.Saved)
    }

    @Test
    fun editingRecurringTransactionAsSingleOccurrenceDoesNotChangeTemplate() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val template = RecurringTransactionEntity.create(
            name = "Conta",
            amount = BigDecimal("28.00"),
            dueDay = 1,
            category = "Despesas",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        )
        val existing = TransactionEntity.create(
            type = TransactionType.EXPENSE,
            amount = BigDecimal("28.00"),
            category = "Despesas",
            timestamp = 123L,
            description = "Conta (recorrência automática) (recorrência automática)",
            recurringTransactionId = template.id,
            recurringPeriodKey = "1970-01"
        )
        coEvery { repository.getById(existing.id) } returns existing
        coEvery { recurringRepository.getById(template.id) } returns template
        coEvery { recurringRepository.getVersionAt(template.id, existing.timestamp) } returns null
        coEvery { repository.update(any()) } just Runs
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.loadForEdit(existing.id)
        advanceUntilIdle()
        viewModel.submit()
        assertTrue(viewModel.uiState.value is AddTransactionUiState.AwaitingRecurringEditChoice)

        viewModel.chooseRecurringEditScope(RecurringEditScope.THIS_TRANSACTION)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.update(any()) }
        coVerify(exactly = 0) { recurringRepository.updateTransactionAndTemplate(any(), any()) }
        assertTrue(viewModel.uiState.value is AddTransactionUiState.Saved)
    }

    @Test
    fun editingRecurringTransactionForFutureCreatesVersionFromCurrentMonth() = runTest(dispatcher) {
        val repository = mockk<TransactionRepository>()
        val recurringRepository = mockk<RecurringTransactionRepository>()
        every { repository.observeCategories() } returns flowOf(emptyList())
        val template = RecurringTransactionEntity.create(
            name = "Conta",
            amount = BigDecimal("28.00"),
            dueDay = 1,
            category = "Despesas",
            type = TransactionType.EXPENSE,
            frequency = RecurringFrequency.MONTHLY
        )
        val existing = TransactionEntity.create(
            type = TransactionType.EXPENSE,
            amount = BigDecimal("28.00"),
            category = "Despesas",
            timestamp = 123L,
            description = "Conta (recorrência automática) (recorrência automática)",
            recurringTransactionId = template.id,
            recurringPeriodKey = "1970-01"
        )
        coEvery { repository.getById(existing.id) } returns existing
        coEvery { recurringRepository.getById(template.id) } returns template
        coEvery { recurringRepository.getVersionAt(template.id, existing.timestamp) } returns null
        coEvery { recurringRepository.updateTransactionAndVersion(any(), any()) } just Runs
        val viewModel = AddTransactionViewModel(repository, recurringRepository)

        viewModel.loadForEdit(existing.id)
        advanceUntilIdle()
        assertEquals("Conta", viewModel.formState.value.descriptionText)
        viewModel.submit()
        viewModel.chooseRecurringEditScope(RecurringEditScope.THIS_AND_FUTURE)
        assertTrue(viewModel.uiState.value is AddTransactionUiState.AwaitingRecurringEditStart)
        viewModel.chooseRecurringEditStart(
            br.com.comercio.presentation.ui.features.recurring.RecurringEditStart.CURRENT_MONTH
        )
        advanceUntilIdle()

        val updatedTransaction = slot<TransactionEntity>()
        val updatedVersion = slot<RecurringTransactionVersionEntity>()
        coVerify(exactly = 1) {
            recurringRepository.updateTransactionAndVersion(
                capture(updatedTransaction),
                capture(updatedVersion)
            )
        }
        coVerify(exactly = 0) { repository.update(any()) }
        assertEquals("Conta", updatedTransaction.captured.description)
        assertEquals("Conta", updatedVersion.captured.name)
        assertEquals(
            RecurringEffectivePeriod.monthStart(System.currentTimeMillis()),
            updatedVersion.captured.effectiveAt
        )
        assertTrue(viewModel.uiState.value is AddTransactionUiState.Saved)
    }
}
