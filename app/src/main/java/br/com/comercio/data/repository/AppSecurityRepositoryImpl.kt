package br.com.comercio.data.repository

import android.content.Context
import androidx.biometric.BiometricManager
import br.com.comercio.data.local.preferences.AppSecurityPreferences
import br.com.comercio.domain.repository.AppSecurityRepository

class AppSecurityRepositoryImpl(
    context: Context
) : AppSecurityRepository {

    private val appContext = context.applicationContext

    override fun isSetupCompleted(): Boolean = AppSecurityPreferences.isSetupCompleted(appContext)

    override fun isProtectionEnabled(): Boolean =
        AppSecurityPreferences.isProtectionEnabled(appContext)

    override fun canUseDeviceProtection(): Boolean {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return BiometricManager.from(appContext).canAuthenticate(authenticators) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    override fun completeSetup(protectionEnabled: Boolean): Result<Unit> = persist {
        validateProtectionChoice(protectionEnabled)
        check(AppSecurityPreferences.completeSetup(appContext, protectionEnabled)) {
            "Falha ao persistir a configuração inicial."
        }
    }

    override fun setProtectionEnabled(enabled: Boolean): Result<Unit> = persist {
        validateProtectionChoice(enabled)
        check(AppSecurityPreferences.setProtectionEnabled(appContext, enabled)) {
            "Falha ao persistir a preferência de proteção."
        }
    }

    private fun validateProtectionChoice(enabled: Boolean) {
        check(!enabled || canUseDeviceProtection()) {
            "Configure uma biometria ou bloqueio de tela para ativar a proteção."
        }
    }

    private inline fun persist(action: () -> Unit): Result<Unit> = try {
        action()
        Result.success(Unit)
    } catch (cause: Exception) {
        Result.failure(cause)
    }
}
