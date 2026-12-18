package com.mdfcut.app

import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-based AES-GCM envelope for transferring backups safely between devices. */
internal object BackupCrypto {
    const val HEADER = "MDFCutEncryptedBackup"
    const val MIN_PASSWORD_LENGTH = 10

    private const val FORMAT_VERSION = "1"
    private const val KDF_NAME = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val aad = "$HEADER:$FORMAT_VERSION".toByteArray(StandardCharsets.UTF_8)

    fun encrypt(plainText: String, password: String): String {
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "گذرواژه باید حداقل ۱۰ نویسه باشد."
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(password, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val encoder = Base64.getEncoder()
        return listOf(
            HEADER,
            FORMAT_VERSION,
            KDF_NAME,
            ITERATIONS.toString(),
            encoder.encodeToString(salt),
            encoder.encodeToString(iv),
            encoder.encodeToString(encrypted)
        ).joinToString("\n") + "\n"
    }

    fun decrypt(envelope: String, password: String): String {
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "گذرواژه واردشده معتبر نیست."
        }
        val lines = envelope.trimEnd('\r', '\n').split('\n')
        require(lines.size == 7 && lines[0] == HEADER && lines[1] == FORMAT_VERSION && lines[2] == KDF_NAME) {
            "ساختار فایل پشتیبان رمزگذاری‌شده معتبر نیست."
        }
        val iterations = lines[3].toIntOrNull()
            ?: throw IllegalArgumentException("پارامتر رمزگذاری معتبر نیست.")
        require(iterations in 100_000..500_000) {
            "تعداد مراحل مشتق‌سازی کلید پشتیبانی نمی‌شود."
        }

        val decoder = Base64.getDecoder()
        val salt = decoder.decode(lines[4])
        val iv = decoder.decode(lines[5])
        val ciphertext = decoder.decode(lines[6])
        require(salt.size == SALT_BYTES && iv.size == IV_BYTES && ciphertext.size >= 16) {
            "داده رمزگذاری‌شده ناقص یا خراب است."
        }

        return try {
            val key = deriveKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(aad)
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        } catch (_: AEADBadTagException) {
            throw IllegalArgumentException("گذرواژه نادرست است یا فایل پشتیبان دستکاری شده است.")
        } catch (e: GeneralSecurityException) {
            throw IllegalArgumentException("رمزگشایی فایل پشتیبان انجام نشد.", e)
        } catch (e: IllegalArgumentException) {
            if (e.message?.contains("دستکاری شده") == true) throw e
            throw IllegalArgumentException("فایل پشتیبان یا گذرواژه معتبر نیست.", e)
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_BITS)
        return try {
            val bytes = SecretKeyFactory.getInstance(KDF_NAME).generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}
