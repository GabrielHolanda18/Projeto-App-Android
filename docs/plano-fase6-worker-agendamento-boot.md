# PLANO DE IMPLEMENTAÇÃO — Fase 6: Engine de Automação em Background (Worker + WorkManager + BootReceiver)

> Estado atual do projeto (verificado no código): a UI e as tabelas Room já existem; a dependência `androidx.work:work-runtime-ktx` (2.10.1) já está em `gradle/libs.versions.toml` e `app/build.gradle.kts`. Já existem versões base de `RecurringTransactionWorker.kt`, `RecurringScheduler.kt`, `RecurringDueDate.kt` e o agendamento em `ComercioApplication.onCreate`.
> Este plano cobre o **DELTA** solicitado: filtro SQL por `due_day`, constraint de bateria, e o `BootReceiver` completo (classe + permissão + intent-filter no Manifest).

## MAPEAMENTO DE NOMENCLATURA (schema real x termos do pedido)

| Termo do pedido | Coluna/campo real no código |
|---|---|
| `due_day` | `RecurringTransactionEntity.dueDay` (`Int`, 1..31; WEEKLY usa constantes `Calendar` 1..7) |
| `last_processed_date` | `lastProcessedPeriodKey` (`String?`, ex: `"2026-08"`) + `lastProcessedAt` (`Long?`, auditoria) |
| `nome_serviço` | `RecurringTransactionEntity.name` |
| tabela principal | `transactions` (`TransactionEntity`) |
| vínculo | `TransactionEntity.recurringTransactionId` |

> A guarda anti-duplicidade usa `lastProcessedPeriodKey` (chave de período: `yyyy-MM` mensal, `yyyy-Www` semanal, `yyyy` anual) — mais robusta que comparar data simples: cobre múltiplas execuções no mesmo dia e a corrida de fim de mês.

---

# 1. CREATING THE COROUTINE WORKER (RecurringTransactionWorker)

## 1.1 Adicione a consulta SQL por dia de vencimento

**Comando:** em `data/local/database/dao/RecurringTransactionDao.kt`, adicione:

```kotlin
@Query(
    "SELECT * FROM recurring_transactions WHERE active = 1 AND (" +
    "(frequency != 'WEEKLY' AND dueDay = :dayOfMonth) OR " +
    "(frequency = 'WEEKLY' AND dueDay = :dayOfWeek))"
)
abstract suspend fun getActiveDue(dayOfMonth: Int, dayOfWeek: Int): List<RecurringTransactionEntity>
```

- `dueDay` para MONTHLY/ANNUAL = dia do mês; para WEEKLY = dia da semana. O filtro SQL cobre ambos.
- ANNUAL exige validação adicional de mês — feita em Kotlin como defesa (camada de lógica).

## 1.2 Exponha no repositório

**Comando:** em `domain/repository/RecurringTransactionRepository.kt`, adicione:

```kotlin
suspend fun getActiveDue(dayOfMonth: Int, dayOfWeek: Int): List<RecurringTransactionEntity>
```

**Comando:** em `data/repository/RecurringTransactionRepositoryImpl.kt`, adicione:

```kotlin
override suspend fun getActiveDue(dayOfMonth: Int, dayOfWeek: Int): List<RecurringTransactionEntity> =
    withContext(Dispatchers.IO) { recurringDao.getActiveDue(dayOfMonth, dayOfWeek) }
```

## 1.3 Substitua o Worker (arquivo `background/RecurringTransactionWorker.kt`)

```kotlin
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

    // Execução estrita em Dispatchers.IO — nunca toca a Main Thread
    // (Room/SQLCipher exigem IO; regra da Fase 4/5).
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val recurringRepo =
                RepositoryProvider.provideRecurringTransactionRepository(applicationContext)

            // 1) Data atual do sistema (dia do mês + dia da semana)
            val today = Calendar.getInstance()
            val dayOfMonth = today.get(Calendar.DAY_OF_MONTH)
            val dayOfWeek = today.get(Calendar.DAY_OF_WEEK)

            // 2) Assinaturas ativas cujo due_day coincide com hoje (filtro SQL)
            val dueSubscriptions = recurringRepo.getActiveDue(dayOfMonth, dayOfWeek)

            // 3) Para cada elegível: INSERT na tabela real + atualiza last_processed
            dueSubscriptions.forEach { recurring ->
                val periodKey = RecurringDueDate.periodKeyFor(recurring.frequency, today)

                // Impede duplicata se o Worker rodar de novo no mesmo período
                if (recurring.lastProcessedPeriodKey == periodKey) return@forEach

                // Defesa extra (ANNUAL exige checar o mês; dia 29-31 cai no último dia)
                if (!RecurringDueDate.isDueToday(recurring, today)) return@forEach

                // Insert + markProcessed acontecem em UMA transação atômica
                recurringRepo.processDue(recurring.id, periodKey, System.currentTimeMillis())
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e // nunca engolir cancelamento do WorkManager
        } catch (_: Exception) {
            Result.retry() // falha transitória -> WorkManager re-executa com backoff
        }
    }
}
```

**Notas de implementação:**
- O `processDue` (já existente em `RecurringTransactionRepositoryImpl`) faz: transação Room atômica (`database.withTransaction`) → re-checa `active`/`lastProcessedPeriodKey` → `INSERT` em `transactions` copiando `type`, `amount`, `category`, `description = "{name} (recorrência automática)"`, `recurringTransactionId = id` → `markProcessed(id, periodKey, now)` → sinal de invalidação para Dashboard/Histórico (`TransactionInvalidation.signal()`). Não duplique essa lógica no Worker.
- O filtro SQL reduz o conjunto; o re-check em Kotlin + o re-check dentro da transação garantem idempotência total.

---

# 2. SCHEDULING THE RECURRING WORK (WorkManager Setup)

**Comando:** substitua o conteúdo de `background/RecurringScheduler.kt`:

```kotlin
package br.com.comercio.background

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object RecurringScheduler {

    private const val UNIQUE_WORK_NAME = "recurring_transactions_daily"
    private const val CATCH_UP_WORK_NAME = "recurring_transactions_catch_up"

    // Rodar 1x por dia (24h >= PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS = 15min)
    fun scheduleDaily(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .setRequiresBatteryNotLow(true) // não executa com bateria crítica
            .build()

        val request = PeriodicWorkRequestBuilder<RecurringTransactionWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()

        // KEEP: nunca duplica a tarefa ao reabrir o app várias vezes
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    // Repescagem imediata ao abrir o app (cobre dias em que o SO atrasou o periódico)
    fun scheduleCatchUp(context: Context) {
        val request = OneTimeWorkRequestBuilder<RecurringTransactionWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            CATCH_UP_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
```

**Comando:** verifique `ComercioApplication.kt` (já implementado — mantenha):

```kotlin
class ComercioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        RecurringScheduler.scheduleDaily(this)
        RecurringScheduler.scheduleCatchUp(this)
    }
}
```

**Notas:**
- `PeriodicWorkRequestBuilder(24, TimeUnit.HOURS)` respeita o mínimo do Android (15 min). O SO pode atrasar a execução (Doze Mode/battery) — a guarda `lastProcessedPeriodKey` + catch-up cobrem o atraso.
- `ExistingPeriodicWorkPolicy.KEEP` é obrigatório: `Application.onCreate` roda em todo início de processo; sem KEEP o trabalho seria re-criado a cada abertura.
- `Result.retry()` + `BackoffPolicy.EXPONENTIAL` garantem recuperação de falhas transitórias (ex: banco bloqueado).

---

# 3. PERSISTING WORK ACROSS REBOOTS (BootReceiver)

> O WorkManager já re-agenda o trabalho periódico após reboot internamente; o `BootReceiver` garante o **catch-up imediato** assim que o dispositivo liga (o one-time work roda na hora, cobrindo o dia do boot) e funciona como rede de segurança.

## 3.1 Crie o BroadcastReceiver

**Comando:** crie `background/RecurringBootReceiver.kt`:

```kotlin
package br.com.comercio.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class RecurringBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Só reage ao boot completo do sistema
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        // Re-agenda o periódico diário (KEEP = idempotente) e dispara catch-up
        RecurringScheduler.scheduleDaily(context)
        RecurringScheduler.scheduleCatchUp(context)
    }
}
```

**Nota:** se o armazenamento for criptografado por credencial (SQLCipher + Android Keystore), a chave pode não estar disponível até o primeiro desbloqueio — o `Result.retry()` do Worker cobre esse caso sem travar o boot.

## 3.2 Atualize o AndroidManifest.xml

**Comando:** em `app/src/main/AndroidManifest.xml`, adicione a permissão antes de `<application>`:

```xml
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
```

Adicione o receiver DENTRO de `<application>` (junto à `<activity>`):

```xml
<receiver
    android:name=".background.RecurringBootReceiver"
    android:enabled="true"
    android:exported="false">
    <intent-filter>
        <action android:name="android.intent.action.BOOT_COMPLETED" />
        <action android:name="android.intent.action.QUICKBOOT_POWERON" />
    </intent-filter>
</receiver>
```

**Notas:**
- `RECEIVE_BOOT_COMPLETED` é obrigatória para receber `BOOT_COMPLETED`.
- `QUICKBOOT_POWERON` cobre OEMs com "quick boot" (reinício rápido).
- `android:exported` é obrigatório (targetSdk >= 31) em receivers com intent-filter. `BOOT_COMPLETED` é broadcast protegido (só o sistema emite); `exported="false"` é seguro e recomendado. Se em testes o receiver não disparar, alternar para `exported="true"` (continua seguro por ser broadcast protegido).

---

## Verificação pós-implementação

1. Compilar: `gradlew.bat :app:assembleDebug`; testes: `gradlew.bat :app:testDebugUnitTest`.
2. Teste de unidade (opcional, recomendado): testar `RecurringDueDate.periodKeyFor`/`isDueToday` com datas fixas (início/fim de mês, dia 29–31 em fevereiro, virada de semana/ano).
3. Teste manual do Worker (sem esperar 24h): com o app aberto, cadastrar recorrência com dia = hoje → fechar e reabrir o app (dispara `scheduleCatchUp`) → conferir no Histórico a transação "X (recorrência automática)" criada uma única vez.
4. Reabrir o app várias vezes → NENHUMA duplicata (idempotência por `lastProcessedPeriodKey` + `ExistingWorkPolicy.KEEP`).
5. Teste de reboot (emulador): `adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -p br.com.comercio` (ou `adb reboot`) → verificar que o worker roda e processa recorrências pendentes.
6. Conferir `Logcat` de WorkManager (`WM-`) para confirmar enfileiramento e ausência de exceções.
