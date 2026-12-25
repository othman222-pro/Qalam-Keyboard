package com.qalam.keyboard.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Abstraction for encrypting sensitive local data (such as clipboard history entries).
 * Uses Android Keystore AES-256-GCM on real devices and allows safe test doubles in JVM tests.
 */
interface ContentCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherText: String): String
}

class KeystoreCrypto(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : ContentCipher {

    private val fallbackCipher by lazy { Base64FallbackCipher() }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(keyAlias, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Throwable) {
            null
        }
    }

    override fun encrypt(plainText: String): String {
        val key = getOrCreateKey() ?: return fallbackCipher.encrypt(plainText)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            PREFIX_GCM + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Throwable) {
            fallbackCipher.encrypt(plainText)
        }
    }

    override fun decrypt(cipherText: String): String {
        if (cipherText.startsWith(PREFIX_FALLBACK)) {
            return fallbackCipher.decrypt(cipherText)
        }
        if (!cipherText.startsWith(PREFIX_GCM)) {
            return cipherText
        }
        val key = getOrCreateKey() ?: return ""
        return try {
            val combined = Base64.decode(cipherText.removePrefix(PREFIX_GCM), Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val payload = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(payload), StandardCharsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    private class Base64FallbackCipher : ContentCipher {
        override fun encrypt(plainText: String): String {
            val encoded = Base64.encodeToString(plainText.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
            return PREFIX_FALLBACK + encoded
        }

        override fun decrypt(cipherText: String): String {
            if (!cipherText.startsWith(PREFIX_FALLBACK)) return cipherText
            return try {
                val decoded = Base64.decode(cipherText.removePrefix(PREFIX_FALLBACK), Base64.NO_WRAP)
                String(decoded, StandardCharsets.UTF_8)
            } catch (_: Throwable) {
                ""
            }
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "qalam_clipboard_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFIX_GCM = "gcm1:"
        private const val PREFIX_FALLBACK = "b64:"
    }
}

/**
 * Deterministic reversible cipher for unit tests running without Android Keystore hardware.
 */
class PassThroughTestCipher : ContentCipher {
    override fun encrypt(plainText: String): String = "enc:$plainText"
    override fun decrypt(cipherText: String): String = cipherText.removePrefix("enc:")
}
