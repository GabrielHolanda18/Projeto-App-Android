package br.com.comercio

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import br.com.comercio.data.local.database.AppDatabase
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.data.local.preferences.ThemePreferenceStore
import br.com.comercio.domain.repository.AppSecurityRepository
import br.com.comercio.domain.repository.EstablishmentRepository
import br.com.comercio.presentation.ComercioApp
import br.com.comercio.presentation.theme.ComercioTheme
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.UserErrorMessage
import br.com.comercio.presentation.ui.setup.InitialSetupScreen
import br.com.comercio.presentation.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {

    private var isAuthenticated by mutableStateOf(false)
    private var needsInitialSetup by mutableStateOf(false)
    private var setupErrorMessage by mutableStateOf<String?>(null)
    private var initialSetupName by mutableStateOf("")
    private var canUseProtection by mutableStateOf(true)
    private var isDarkTheme by mutableStateOf(false)
    private var protectionEnabled = true
    private var stateInitialized = false
    private var authenticationMessage by mutableStateOf("Confirme sua identidade para acessar os lançamentos")
    private var authenticationInProgress = false
    private var databaseInitializationInProgress by mutableStateOf(false)
    private var isDatabaseReady by mutableStateOf(false)
    private var databaseErrorMessage by mutableStateOf<String?>(null)
    private var pendingOpenAdd by mutableStateOf(false)
    private var lastAuthenticatedAt = 0L
    private lateinit var establishmentRepository: EstablishmentRepository
    private lateinit var securityRepository: AppSecurityRepository

    companion object {
        const val EXTRA_OPEN_ADD = "br.com.comercio.extra.OPEN_ADD"
        private const val STATE_PENDING_OPEN_ADD = "state_pending_open_add"
        private const val AUTHENTICATION_TIMEOUT_MILLIS = 5 * 60 * 1000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        pendingOpenAdd = savedInstanceState?.getBoolean(STATE_PENDING_OPEN_ADD, false) ?: false
        handleIncomingIntent(intent)
        initializeAppState()
        applySystemBarStyle()
        setContent {
            ComercioTheme(darkTheme = isDarkTheme) {
                if (needsInitialSetup) {
                    InitialSetupScreen(
                        initialName = initialSetupName,
                        canUseProtection = canUseProtection,
                        errorMessage = setupErrorMessage,
                        onFinish = ::completeInitialSetup
                    )
                } else if (isAuthenticated && isDatabaseReady) {
                    ComercioApp(
                        isDarkTheme = isDarkTheme,
                        onDarkThemeChanged = ::updateDarkTheme,
                        openAddOnStart = pendingOpenAdd,
                        onOpenAddConsumed = { pendingOpenAdd = false }
                    )
                } else if (isAuthenticated) {
                    DatabasePreparationScreen(
                        isLoading = databaseInitializationInProgress,
                        errorMessage = databaseErrorMessage,
                        onRetry = ::prepareDatabase
                    )
                } else {
                    LockedScreen(
                        message = authenticationMessage,
                        onUnlock = ::authenticate
                    )
                }
            }
        }
        if (!needsInitialSetup) {
            window.decorView.post { authenticate() }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_PENDING_OPEN_ADD, pendingOpenAdd)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_ADD, false) == true) {
            pendingOpenAdd = true
            intent.removeExtra(EXTRA_OPEN_ADD)
        }
    }

    override fun onResume() {
        super.onResume()
        if (stateInitialized && !needsInitialSetup) {
            protectionEnabled = securityRepository.isProtectionEnabled()
            WidgetUpdater.requestUpdate(this)
        }
        if (stateInitialized && !needsInitialSetup && protectionEnabled &&
            SystemClock.elapsedRealtime() - lastAuthenticatedAt >= AUTHENTICATION_TIMEOUT_MILLIS
        ) {
            isAuthenticated = false
            authenticate()
        }
    }

    private fun authenticate() {
        if (authenticationInProgress || isFinishing || needsInitialSetup) return
        if (!protectionEnabled) {
            isAuthenticated = true
            prepareDatabase()
            return
        }

        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS) {
            authenticationMessage = "Confirme sua identidade para acessar os lançamentos"
            authenticationInProgress = true
            isAuthenticated = false
            val prompt = BiometricPrompt(
                this,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        authenticationInProgress = false
                        lastAuthenticatedAt = SystemClock.elapsedRealtime()
                        isAuthenticated = true
                        prepareDatabase()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        authenticationInProgress = false
                        isAuthenticated = false
                    }
                }
            )
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Desbloquear Finanças")
                    .setSubtitle("Confirme sua identidade para acessar os lançamentos")
                    .setAllowedAuthenticators(authenticators)
                    .build()
            )
        } else {
            isAuthenticated = false
            authenticationMessage = "Configure uma biometria ou bloqueio de tela para continuar."
        }
    }

    private fun initializeAppState() {
        isDarkTheme = ThemePreferenceStore.isDarkThemeEnabled(this)
        establishmentRepository = RepositoryProvider.provideEstablishmentRepository(this)
        securityRepository = RepositoryProvider.provideAppSecurityRepository(this)
        canUseProtection = securityRepository.canUseDeviceProtection()
        initialSetupName = establishmentRepository.read().orEmpty()

        if (!securityRepository.isSetupCompleted()) {
            if (initialSetupName.isBlank()) {
                needsInitialSetup = true
            } else {
                securityRepository.completeSetup(protectionEnabled = true)
                    .onFailure { cause ->
                        needsInitialSetup = true
                        setupErrorMessage = UserErrorMessage.from(
                            cause,
                            "Não foi possível concluir a configuração inicial."
                        )
                    }
            }
        }

        protectionEnabled = securityRepository.isProtectionEnabled()
        isAuthenticated = !needsInitialSetup && !protectionEnabled
        stateInitialized = true
    }

    private fun updateDarkTheme(enabled: Boolean) {
        if (!ThemePreferenceStore.setDarkThemeEnabled(this, enabled)) return
        isDarkTheme = enabled
        applySystemBarStyle()
    }

    private fun applySystemBarStyle() {
        val style = if (isDarkTheme) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            )
        }
        enableEdgeToEdge(
            statusBarStyle = style,
            navigationBarStyle = style
        )
    }

    private fun completeInitialSetup(name: String, protection: Boolean) {
        establishmentRepository.save(name)
            .onFailure { cause ->
                setupErrorMessage = UserErrorMessage.from(
                    cause,
                    "Não foi possível salvar o nome das suas finanças."
                )
                return
            }

        securityRepository.completeSetup(protection)
            .onFailure { cause ->
                setupErrorMessage = UserErrorMessage.from(
                    cause,
                    "Não foi possível salvar a preferência de proteção."
                )
                return
            }

        initialSetupName = name
        protectionEnabled = protection
        setupErrorMessage = null
        needsInitialSetup = false
        isAuthenticated = !protection
        WidgetUpdater.requestUpdate(this)
        if (protection) {
            window.decorView.post { authenticate() }
        } else {
            prepareDatabase()
        }
    }

    private fun prepareDatabase() {
        if (!isAuthenticated || isDatabaseReady || databaseInitializationInProgress) return

        databaseInitializationInProgress = true
        databaseErrorMessage = null
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    AppDatabase.getInstance(applicationContext).openHelper.writableDatabase
                }
                isDatabaseReady = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                databaseErrorMessage = UserErrorMessage.from(
                    failure,
                    "Não foi possível abrir seus dados protegidos."
                )
            } finally {
                databaseInitializationInProgress = false
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun DatabasePreparationScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator()
                Text(
                    text = "Preparando seus dados protegidos…",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = errorMessage ?: "Não foi possível preparar seus dados.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onRetry) {
                    Text("Tentar novamente")
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun LockedScreen(message: String, onUnlock: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.comercioColors.cardBorder),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Text(
                        text = "Aplicativo bloqueado",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 24.dp)
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Button(
                        onClick = onUnlock,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 28.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "Desbloquear",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = "Seus dados financeiros estão protegidos",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}
