package br.com.comercio.domain.repository

interface AppSecurityRepository {
    fun isSetupCompleted(): Boolean
    fun isProtectionEnabled(): Boolean
    fun canUseDeviceProtection(): Boolean
    fun completeSetup(protectionEnabled: Boolean): Result<Unit>
    fun setProtectionEnabled(enabled: Boolean): Result<Unit>
}
