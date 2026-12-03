package com.lagradost.cloudstream3.syncproviders

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.lagradost.cloudstream3.mvvm.logError
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts OAuth payloads at rest with a non-exportable Android Keystore key.
 *
 * Tokens used to live as plain JSON in the default SharedPreferences file, which made
 * them readable from any app-data backup or a rooted device. The encrypted blob keeps
 * the same logical key layout, so callers do not need to know about the format.
 */
object SecureAccountStore {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "streamnest_auth_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val lock = Any()

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    /** Returns a Base64 blob of IV + ciphertext, or null if the platform cannot encrypt. */
    fun encrypt(plain: String): String? = synchronized(lock) {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val blob = cipher.iv + encrypted
            Base64.encodeToString(blob, Base64.NO_WRAP)
        } catch (t: Throwable) {
            // Never crash authentication because a device lost its keystore key.
            logError(t)
            null
        }
    }

    /** Decrypts a blob produced by [encrypt]; returns null for corrupt or invalidated keys. */
    fun decrypt(blob: String): String? = synchronized(lock) {
        return try {
            val bytes = Base64.decode(blob, Base64.NO_WRAP)
            if (bytes.size <= IV_BYTES) return null
            val iv = bytes.copyOfRange(0, IV_BYTES)
            val ciphertext = bytes.copyOfRange(IV_BYTES, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (t: Throwable) {
            logError(t)
            null
        }
    }
}
