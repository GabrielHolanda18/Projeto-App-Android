package br.com.comercio.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import br.com.comercio.data.repository.RepositoryProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

class RecurringTransactionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val recurringRepo =
                RepositoryProvider.provideRecurringTransactionRepository(applicationContext)

            val today = Calendar.getInstance()
            val dayOfMonth = today.get(Calendar.DAY_OF_MONTH)
            val dayOfWeek = today.get(Calendar.DAY_OF_WEEK)

            val dueSubscriptions = recurringRepo.getActiveDue(dayOfMonth, dayOfWeek)

            val now = today.timeInMillis
            dueSubscriptions.forEach { recurring ->
                val periodKey = RecurringDueDate.periodKeyFor(recurring.frequency, today)
                if (recurring.lastProcessedPeriodKey == periodKey) return@forEach
                if (!RecurringDueDate.isDueToday(recurring, today)) return@forEach
                recurringRepo.processDue(recurring.id, periodKey, now)
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount >= 3 || e is IllegalArgumentException || e is SecurityException) {
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }
}
