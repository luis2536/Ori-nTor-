package com.example.security

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hardware-backed encrypted storage for Orion Thor.
 * Uses salted PBKDF2-HMAC-SHA256 for the one-time Admin Master Key
 * and tracks failed verification attempts with lockout protection.
 */
class SecurityManager(context: Context) {

    private val appContext = context.applicationContext

    private val prefs by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    // ---- Generic encrypted key-value helpers ----

    fun saveToken(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun getToken(key: String): String? = prefs.getString(key, null)

    fun saveBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    fun getBoolean(key: String, default: Boolean = false): Boolean =
        prefs.getBoolean(key, default)

    fun saveLong(key: String, value: Long) {
        prefs.edit().putLong(key, value).apply()
    }

    fun getLong(key: String, default: Long = 0L): Long =
        prefs.getLong(key, default)

    fun saveInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    fun getInt(key: String, default: Int = 0): Int =
        prefs.getInt(key, default)

    fun clearData() {
        prefs.edit().clear().apply()
    }

    // ---- One-Time Admin Master Key (Anti-Tamper / Zero Plaintext) ----

    fun isAdminConfigured(): Boolean {
        return !getToken(KEY_ADMIN_HASH).isNullOrBlank() && !getToken(KEY_ADMIN_SALT).isNullOrBlank()
    }

    fun configureAdminKey(rawPassword: String): Boolean {
        if (rawPassword.length < MIN_ADMIN_KEY_LENGTH) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2Hash(rawPassword, salt)
        prefs.edit()
            .putString(KEY_ADMIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_ADMIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .putLong(KEY_ADMIN_CONFIGURED_AT, System.currentTimeMillis())
            .commit()
        return true
    }

    fun verifyAdminKey(candidate: String): AdminAuthResult {
        val lockoutRemaining = getLockoutRemainingSeconds()
        if (lockoutRemaining > 0L) {
            return AdminAuthResult.LockedOut(lockoutRemaining)
        }
        val saltB64 = getToken(KEY_ADMIN_SALT) ?: return AdminAuthResult.NotConfigured
        val expectedHashB64 = getToken(KEY_ADMIN_HASH) ?: return AdminAuthResult.NotConfigured

        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expectedHash = Base64.decode(expectedHashB64, Base64.NO_WRAP)
        val actualHash = pbkdf2Hash(candidate, salt)

        return if (MessageDigest.isEqual(expectedHash, actualHash)) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            AdminAuthResult.Success
        } else {
            val attempts = getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                val lockoutUntil = System.currentTimeMillis() + LOCKOUT_DURATION_MS
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, 0)
                    .putLong(KEY_LOCKOUT_UNTIL_MS, lockoutUntil)
                    .apply()
                AdminAuthResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
            } else {
                saveInt(KEY_FAILED_ATTEMPTS, attempts)
                AdminAuthResult.InvalidKey(MAX_FAILED_ATTEMPTS - attempts)
            }
        }
    }

    fun rotateAdminKey(currentKey: String, newKey: String): Boolean {
        if (verifyAdminKey(currentKey) !is AdminAuthResult.Success) return false
        return configureAdminKey(newKey)
    }

    fun getLockoutRemainingSeconds(): Long {
        val until = getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        val diff = until - System.currentTimeMillis()
        return if (diff > 0L) (diff + 999L) / 1000L else 0L
    }

    // ---- Biometric preference ----

    fun isBiometricEnabled(): Boolean = getBoolean(KEY_BIOMETRIC_ENABLED, false)

    fun setBiometricEnabled(enabled: Boolean) {
        saveBoolean(KEY_BIOMETRIC_ENABLED, enabled)
    }

    // ---- Terms & Legal Consent Audit ----

    fun hasAcceptedTerms(requiredVersion: String = CURRENT_TERMS_VERSION): Boolean {
        return getBoolean(KEY_TERMS_ACCEPTED, false) &&
            getToken(KEY_TERMS_VERSION) == requiredVersion
    }

    fun recordTermsAcceptance(workerId: String, version: String = CURRENT_TERMS_VERSION) {
        prefs.edit()
            .putBoolean(KEY_TERMS_ACCEPTED, true)
            .putString(KEY_TERMS_VERSION, version)
            .putString(KEY_TERMS_ACCEPTED_BY, workerId)
            .putLong(KEY_TERMS_ACCEPTED_AT, System.currentTimeMillis())
            .commit()
    }

    fun getTermsAcceptedTimestamp(): Long = getLong(KEY_TERMS_ACCEPTED_AT, 0L)

    // ---- Pool & Tailscale config ----

    fun getTailscaleEndpoint(): String =
        getToken(KEY_TAILSCALE_ENDPOINT) ?: DEFAULT_TAILSCALE_ENDPOINT

    fun saveTailscaleEndpoint(endpoint: String) {
        saveToken(KEY_TAILSCALE_ENDPOINT, endpoint.trim())
    }

    fun getWorkerId(): String =
        getToken(KEY_WORKER_ID) ?: ""

    fun saveWorkerId(workerId: String) {
        saveToken(KEY_WORKER_ID, workerId.trim())
    }

    fun getWalletAddress(): String =
        getToken(KEY_WALLET_ADDRESS) ?: ""

    fun saveWalletAddress(wallet: String) {
        saveToken(KEY_WALLET_ADDRESS, wallet.trim())
    }

    fun getPoolFeePercent(): Float {
        return getToken(KEY_POOL_FEE)?.toFloatOrNull() ?: 2.0f
    }

    fun savePoolFeePercent(fee: Float) {
        saveToken(KEY_POOL_FEE, fee.coerceIn(0f, 15f).toString())
    }

    fun getLanguageCode(): String =
        getToken(KEY_LANGUAGE_CODE) ?: "es"

    fun saveLanguageCode(code: String) {
        saveToken(KEY_LANGUAGE_CODE, code)
    }

    private fun pbkdf2Hash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    sealed interface AdminAuthResult {
        data object Success : AdminAuthResult
        data object NotConfigured : AdminAuthResult
        data class InvalidKey(val attemptsRemaining: Int) : AdminAuthResult
        data class LockedOut(val secondsRemaining: Long) : AdminAuthResult
    }

    companion object {
        private const val PREFS_NAME = "orion_thor_secure_vault"
        private const val KEY_ADMIN_SALT = "admin_salt"
        private const val KEY_ADMIN_HASH = "admin_hash"
        private const val KEY_ADMIN_CONFIGURED_AT = "admin_configured_at"
        private const val KEY_FAILED_ATTEMPTS = "admin_failed_attempts"
        private const val KEY_LOCKOUT_UNTIL_MS = "admin_lockout_until"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_TERMS_ACCEPTED = "terms_accepted"
        private const val KEY_TERMS_VERSION = "terms_version"
        private const val KEY_TERMS_ACCEPTED_BY = "terms_accepted_by"
        private const val KEY_TERMS_ACCEPTED_AT = "terms_accepted_at"
        private const val KEY_TAILSCALE_ENDPOINT = "tailscale_endpoint"
        private const val KEY_WORKER_ID = "worker_id"
        private const val KEY_WALLET_ADDRESS = "wallet_address"
        private const val KEY_POOL_FEE = "pool_fee_percent"
        private const val KEY_LANGUAGE_CODE = "language_code"

        const val CURRENT_TERMS_VERSION = "2.1-coop"
        const val MIN_ADMIN_KEY_LENGTH = 6
        const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 60_000L
        private const val PBKDF2_ITERATIONS = 65_536
        private const val PBKDF2_KEY_BITS = 256
        const val DEFAULT_TAILSCALE_ENDPOINT = "http://100.64.0.10:8080"
    }
}
