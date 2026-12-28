package br.com.comercio.presentation.ui.features.establishment

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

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
                viewModel.onProtectionChanged(true)
            } else {
                val activity = context as? FragmentActivity
                if (activity == null) {
                    viewModel.onProtectionChangeError(
                        "Não foi possível confirmar sua identidade para desativar a proteção."
                    )
                } else {
                    authenticateToDisableProtection(
                        activity = activity,
                        onAuthenticated = { viewModel.onProtectionChanged(false) },
                        onFailure = viewModel::onProtectionChangeError
                    )
                }
            }
        }
    )
}

private fun authenticateToDisableProtection(
    activity: FragmentActivity,
    onAuthenticated: () -> Unit,
    onFailure: (String) -> Unit
) {
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val manager = BiometricManager.from(activity)
    if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
        onFailure("Configure ou confirme uma biometria/bloqueio de tela para desativar a proteção.")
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
                    onFailure("Confirmação necessária para desativar a proteção.")
                }
            }
        }
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle("Desativar proteção")
            .setSubtitle("Confirme sua identidade para desativar a proteção do aplicativo")
            .setAllowedAuthenticators(authenticators)
            .build()
    )
}
