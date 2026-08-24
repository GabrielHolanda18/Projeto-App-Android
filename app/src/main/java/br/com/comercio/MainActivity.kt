package br.com.comercio

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager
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
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.AppSecurityRepository
import br.com.comercio.domain.repository.EstablishmentRepository
import br.com.comercio.presentation.ComercioApp
import br.com.comercio.presentation.theme.ComercioTheme
import br.com.comercio.presentation.ui.common.UserErrorMessage
import br.com.comercio.presentation.ui.setup.InitialSetupScreen

class MainActivity : FragmentActivity() {

    private var isAuthenticated by mutableStateOf(false)
    private var needsInitialSetup by mutableStateOf(false)
    private var setupErrorMessage by mutableStateOf<String?>(null)
    private var initialSetupName by mutableStateOf("")
    private var canUseProtection by mutableStateOf(true)
    private var protectionEnabled = true
    private var stateInitialized = false
    private var authenticationMessage by mutableStateOf("Confirme sua identidade para acessar os lançamentos")
    private var authenticationInProgress = false
    private var lastAuthenticatedAt = 0L
    private lateinit var establishmentRepository: EstablishmentRepository
    private lateinit var securityRepository: AppSecurityRepository

    companion object {
        private const val AUTHENTICATION_TIMEOUT_MILLIS = 5 * 60 * 1000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        initializeAppState()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            ComercioTheme {
                if (needsInitialSetup) {
                    InitialSetupScreen(
                        initialName = initialSetupName,
                        canUseProtection = canUseProtection,
                        errorMessage = setupErrorMessage,
                        onFinish = ::completeInitialSetup
                    )
                } else if (isAuthenticated) {
                    ComercioApp()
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

    override fun onResume() {
        super.onResume()
        if (stateInitialized && !needsInitialSetup) {
            protectionEnabled = securityRepository.isProtectionEnabled()
        }
        if (stateInitialized && !needsInitialSetup && protectionEnabled &&
            SystemClock.elapsedRealtime() - lastAuthenticatedAt >= AUTHENTICATION_TIMEOUT_MILLIS
        ) {
            authenticate()
        }
    }

    private fun authenticate() {
        if (authenticationInProgress || isFinishing || needsInitialSetup) return
        if (!protectionEnabled) {
            isAuthenticated = true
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
        if (protection) window.decorView.post { authenticate() }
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
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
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
