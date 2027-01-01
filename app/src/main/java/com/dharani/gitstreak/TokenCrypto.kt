package com.dharani.gitstreak

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and decrypts sensitive GitHub tokens using a hardware-backed AES-256-GCM key
 * stored in AndroidKeyStore so tokens cannot be read in plain text from SharedPreferences.
 */
object TokenCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "zyro_pat_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX = "enc:v1:"
    private const val GCM_TAG_BITS = 128

    fun isEncryptedFormat(value: String): Boolean = value.startsWith(PREFIX)

    fun encrypt(plaintext: String): String? {
        if (plaintext.isBlank()) return ""
        return try {
            val key = getOrCreateKeyStoreKey()
            encryptWithKey(plaintext, key)
        } catch (e: Exception) {
            null
        }
    }

    fun decrypt(stored: String): String? {
        if (stored.isBlank()) return ""
        if (!stored.startsWith(PREFIX)) return null
        return try {
            val key = getExistingKeyStoreKey() ?: return null
            decryptWithKey(stored, key)
        } catch (e: Exception) {
            null
        }
    }

    internal fun encryptWithKey(plaintext: String, key: SecretKey): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val enc = Base64.getEncoder().withoutPadding()
        return "$PREFIX${enc.encodeToString(iv)}:${enc.encodeToString(ciphertext)}"
    }

    internal fun decryptWithKey(stored: String, key: SecretKey): String? {
        if (!stored.startsWith(PREFIX)) return null
        val payload = stored.removePrefix(PREFIX)
        val parts = payload.split(':')
        if (parts.size != 2) return null
        val dec = Base64.getDecoder()
        val iv = dec.decode(parts[0])
        val ciphertext = dec.decode(parts[1])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun getExistingKeyStoreKey(): SecretKey? {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKeyStoreKey(): SecretKey {
        getExistingKeyStoreKey()?.let { return it }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }
}
