package br.com.comercio.presentation.ui.features.establishment

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.comercio.data.export.CsvFormatter
import br.com.comercio.data.export.PdfReportFormatter
import br.com.comercio.data.export.PdfReportService
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.UserErrorMessage
import br.com.comercio.presentation.widget.WidgetUpdater
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CSV_MIME_TYPE = "text/csv"
private const val PDF_MIME_TYPE = "application/pdf"
private const val PDF_FILE_NAME = "relatorio-mensal-comercio.pdf"
private const val EMPTY_EXPORT_MESSAGE = "Nenhum lançamento para exportar."
private const val EXPORT_FAILURE_MESSAGE = "Não foi possível exportar os lançamentos."
private const val PDF_EXPORT_FAILURE_MESSAGE = "Não foi possível exportar o relatório mensal em PDF."

@Composable
fun EstablishmentRoute(
    snackbarHostState: SnackbarHostState,
    isDarkTheme: Boolean = false,
    onDarkThemeChanged: (Boolean) -> Unit = {},
    viewModel: EstablishmentViewModel = viewModel(factory = EstablishmentViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val errorMessage = uiState.error
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val transactionRepository = remember(appContext) {
        RepositoryProvider.provideTransactionRepository(appContext)
    }
    val pdfReportService = remember { PdfReportService() }
    var isExportingCsv by remember { mutableStateOf(false) }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(CSV_MIME_TYPE)
    ) { uri ->
        if (uri == null) {
            isExportingCsv = false
        } else {
            scope.launch {
                val message = exportTransactionsCsv(appContext.contentResolver, uri, transactionRepository)
                isExportingCsv = false
                snackbarHostState.showSnackbar(message)
            }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(PDF_MIME_TYPE)
    ) { uri ->
        if (uri == null) {
            viewModel.onPdfExportFinished()
        } else {
            scope.launch {
                val message = try {
                    exportMonthlyPdf(
                        contentResolver = appContext.contentResolver,
                        uri = uri,
                        transactionRepository = transactionRepository,
                        establishmentNameProvider = viewModel::savedEstablishmentName,
                        pdfReportService = pdfReportService
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    UserErrorMessage.from(e, PDF_EXPORT_FAILURE_MESSAGE)
                } finally {
                    viewModel.onPdfExportFinished()
                }
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    LaunchedEffect(uiState) {
        when {
            errorMessage != null -> snackbarHostState.showSnackbar(errorMessage)
            uiState.saved -> Unit
        }
    }

    EstablishmentScreen(
        uiState = uiState,
        isDarkTheme = isDarkTheme,
        onDarkThemeChanged = onDarkThemeChanged,
        onNameChange = viewModel::onNameChange,
        onSave = viewModel::onSave,
        onSavedHandled = viewModel::onSavedHandled,
        onProtectionChanged = { enabled ->
            if (enabled) {
                viewModel.onProtectionChanged(true) {
                    WidgetUpdater.onProtectionChanged(appContext, true)
                }
            } else {
                val activity = context as? FragmentActivity
                if (activity == null) {
                    viewModel.onProtectionChangeError(
                        "Não foi possível confirmar sua identidade para desativar a proteção."
                    )
                } else {
                    authenticateWithDevicePrompt(
                        activity = activity,
                        title = "Desativar proteção",
                        subtitle = "Confirme sua identidade para desativar a proteção do aplicativo",
                        unavailableMessage = "Configure ou confirme uma biometria/bloqueio de tela para desativar a proteção.",
                        failureMessage = "Confirmação necessária para desativar a proteção.",
                        onAuthenticated = {
                            viewModel.onProtectionChanged(false) {
                                WidgetUpdater.onProtectionChanged(appContext, false)
                            }
                        },
                        onFailure = viewModel::onProtectionChangeError
                    )
                }
            }
        },
        isExportingCsv = isExportingCsv,
        onExportCsv = {
            if (!isExportingCsv && !uiState.isExportingPdf) {
                val startExport: () -> Unit = {
                    isExportingCsv = true
                    scope.launch {
                        val failure = try {
                            if (loadTransactions(transactionRepository).isEmpty()) {
                                EMPTY_EXPORT_MESSAGE
                            } else {
                                csvLauncher.launch(csvFileName())
                                null
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: ActivityNotFoundException) {
                            "Nenhum aplicativo disponível para salvar o arquivo."
                        } catch (e: Exception) {
                            UserErrorMessage.from(e, EXPORT_FAILURE_MESSAGE)
                        }
                        if (failure != null) {
                            isExportingCsv = false
                            snackbarHostState.showSnackbar(failure)
                        }
                    }
                }
                if (!uiState.protectionEnabled) {
                    startExport()
                } else {
                    val activity = context as? FragmentActivity
                    if (activity == null) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Não foi possível confirmar sua identidade para exportar os lançamentos."
                            )
                        }
                    } else {
                        authenticateWithDevicePrompt(
                            activity = activity,
                            title = "Exportar lançamentos",
                            subtitle = "Confirme sua identidade para exportar os lançamentos em CSV",
                            unavailableMessage = "Configure ou confirme uma biometria/bloqueio de tela para exportar os lançamentos.",
                            failureMessage = "Confirmação necessária para exportar os lançamentos.",
                            onAuthenticated = startExport,
                            onFailure = { message ->
                                scope.launch { snackbarHostState.showSnackbar(message) }
                            }
                        )
                    }
                }
            }
        },
        onExportPdf = {
            if (!uiState.isExportingPdf && !isExportingCsv) {
                val startPdfExport: () -> Unit = {
                    viewModel.onPdfExportStarted()
                    try {
                        pdfLauncher.launch(PDF_FILE_NAME)
                    } catch (e: CancellationException) {
                        viewModel.onPdfExportFinished()
                        throw e
                    } catch (e: ActivityNotFoundException) {
                        viewModel.onPdfExportFinished()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Nenhum aplicativo disponível para salvar o arquivo."
                            )
                        }
                    } catch (e: Exception) {
                        viewModel.onPdfExportFinished()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                UserErrorMessage.from(e, PDF_EXPORT_FAILURE_MESSAGE)
                            )
                        }
                    }
                }
                if (!uiState.protectionEnabled) {
                    startPdfExport()
                } else {
                    val activity = context as? FragmentActivity
                    if (activity == null) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Não foi possível confirmar sua identidade para exportar o relatório."
                            )
                        }
                    } else {
                        authenticateWithDevicePrompt(
                            activity = activity,
                            title = "Exportar relatório mensal",
                            subtitle = "Confirme sua identidade para exportar o relatório mensal em PDF",
                            unavailableMessage = "Configure ou confirme uma biometria/bloqueio de tela para exportar o relatório.",
                            failureMessage = "Confirmação necessária para exportar o relatório.",
                            onAuthenticated = startPdfExport,
                            onFailure = { message ->
                                scope.launch { snackbarHostState.showSnackbar(message) }
                            }
                        )
                    }
                }
            }
        }
    )
}

private suspend fun loadTransactions(repository: TransactionRepository): List<TransactionEntity> =
    withContext(Dispatchers.IO) { repository.observeAll().first() }

private suspend fun exportTransactionsCsv(
    contentResolver: ContentResolver,
    uri: Uri,
    repository: TransactionRepository
): String = try {
    val count = withContext(Dispatchers.IO) {
        val transactions = repository.observeAll().first()
        if (transactions.isNotEmpty()) {
            val stream = contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Arquivo de destino indisponível.")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                CsvFormatter.write(transactions, writer)
            }
        }
        transactions.size
    }
    when (count) {
        0 -> EMPTY_EXPORT_MESSAGE
        1 -> "1 lançamento exportado com sucesso."
        else -> "$count lançamentos exportados com sucesso."
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    UserErrorMessage.from(e, EXPORT_FAILURE_MESSAGE)
}

private fun csvFileName(): String =
    "lancamentos_${SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())}.csv"

private suspend fun exportMonthlyPdf(
    contentResolver: ContentResolver,
    uri: Uri,
    transactionRepository: TransactionRepository,
    establishmentNameProvider: () -> String?,
    pdfReportService: PdfReportService
): String {
    val report = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val (monthStart, monthEnd) = PdfReportFormatter.currentMonthBounds(now)
        val transactions = transactionRepository.observeBetween(monthStart, monthEnd).first()
        val establishmentName = establishmentNameProvider()
        val data = PdfReportFormatter.buildMonthlyReport(
            establishmentName = establishmentName,
            transactions = transactions,
            referenceMillis = now
        )
        val stream = contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Arquivo de destino indisponível.")
        stream.use { output ->
            pdfReportService.writeReport(data, output)
            output.flush()
        }
        data
    }
    return when (report.transactions.size) {
        0 -> "Relatório mensal (${report.periodLabel}) exportado em PDF."
        1 -> "Relatório mensal (${report.periodLabel}) exportado com 1 lançamento."
        else -> "Relatório mensal (${report.periodLabel}) exportado com ${report.transactions.size} lançamentos."
    }
}

private fun authenticateWithDevicePrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    unavailableMessage: String,
    failureMessage: String,
    onAuthenticated: () -> Unit,
    onFailure: (String) -> Unit
) {
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val manager = BiometricManager.from(activity)
    if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
        onFailure(unavailableMessage)
        return
    }

    val prompt = BiometricPrompt(
        activity,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onAuthenticated()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val userCancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                if (!userCancelled) {
                    onFailure(failureMessage)
                }
            }
        }
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticators)
            .build()
    )
}
