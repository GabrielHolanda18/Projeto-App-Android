package br.com.comercio.data.local.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object KeyManager {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "br.com.comercio.master_key"
    private const val SECURE_PREFS_NAME = "br.com.comercio.secure_prefs"
    private const val PREF_KEY_IV = "database_passphrase_iv"
    private const val PREF_KEY_CIPHERTEXT = "database_passphrase_ciphertext"
    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PASSPHRASE_BYTE_COUNT = 32
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    @Synchronized
    fun getOrCreateDatabasePassphrase(
        context: Context,
        databaseExists: Boolean
    ): ByteArray {
        val preferences = securePreferences(context)
        val storedIv = preferences.getString(PREF_KEY_IV, null)
        val storedCiphertext = preferences.getString(PREF_KEY_CIPHERTEXT, null)

        if (storedIv != null && storedCiphertext != null) {
            return try {
                decryptPassphrase(
                    key = getOrCreateSecretKey(),
                    iv = decodeBase64(storedIv),
                    ciphertext = decodeBase64(storedCiphertext)
                )
            } catch (invalidBase64: IllegalArgumentException) {
                throw KeyManagerException(
                    "Os dados de proteção do banco estão corrompidos.",
                    invalidBase64
                )
            }
        }

        if (storedIv != null || storedCiphertext != null || databaseExists) {
            throw KeyManagerException(
                "O banco existente não possui uma chave de proteção válida. " +
                    "Os dados não podem ser abertos com segurança."
            )
        }

        val passphrase = generatePassphrase()
        val payload = encryptPassphrase(
            key = getOrCreateSecretKey(),
            plaintext = passphrase
        )

        val committed = preferences.edit()
            .putString(PREF_KEY_IV, encodeBase64(payload.iv))
            .putString(PREF_KEY_CIPHERTEXT, encodeBase64(payload.ciphertext))
            .commit()

        if (!committed) {
            throw KeyManagerException("Falha ao persistir a passphrase do banco de dados.")
        }

        return passphrase
    }

    fun hasDatabasePassphrase(context: Context): Boolean {
        val preferences = securePreferences(context)
        return preferences.contains(PREF_KEY_IV) && preferences.contains(PREF_KEY_CIPHERTEXT)
    }

    private fun securePreferences(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        keyGenerator.init(buildKeySpec())
        return keyGenerator.generateKey()
    }

    private fun buildKeySpec(): KeyGenParameterSpec =
        KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()

    private fun generatePassphrase(): ByteArray {
        val passphrase = ByteArray(PASSPHRASE_BYTE_COUNT)
        SecureRandom().nextBytes(passphrase)
        return passphrase
    }

    private fun encryptPassphrase(key: SecretKey, plaintext: ByteArray): EncryptedPayload {
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return EncryptedPayload(
            iv = cipher.iv,
            ciphertext = cipher.doFinal(plaintext)
        )
    }

    private fun decryptPassphrase(key: SecretKey, iv: ByteArray, ciphertext: ByteArray): ByteArray {
        if (iv.size != GCM_IV_LENGTH_BYTES) {
            throw KeyManagerException("IV armazenado para a passphrase possui tamanho inválido.")
        }
        return try {
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (e: GeneralSecurityException) {
            throw KeyManagerException("Falha ao decifrar a passphrase do banco de dados.", e)
        }
    }

    private fun encodeBase64(bytes: ByteArray): String {
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun decodeBase64(value: String): ByteArray {
        return Base64.decode(value, Base64.NO_WRAP)
    }

    private data class EncryptedPayload(val iv: ByteArray, val ciphertext: ByteArray)

    class KeyManagerException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
}
