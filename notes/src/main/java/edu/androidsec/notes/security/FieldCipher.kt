package edu.androidsec.notes.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Зашифрованное поле: результат AES/GCM и IV, которым он получен (оба в Base64). */
data class EncryptedField(val cipherText: String, val iv: String)

interface FieldCipher {
    fun encrypt(plainText: String): EncryptedField
    fun decrypt(field: EncryptedField): String
}

/**
 * AES/GCM/NoPadding с ключом из AndroidKeyStore. IV генерируется заново на каждый
 * [encrypt] — этого требует GCM и это же включено в спецификации ключа.
 */
class KeystoreFieldCipher : FieldCipher {

    override fun encrypt(plainText: String): EncryptedField {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return EncryptedField(
            cipherText = Base64.getEncoder().encodeToString(encrypted),
            iv = Base64.getEncoder().encodeToString(cipher.iv),
        )
    }

    override fun decrypt(field: EncryptedField): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val iv = Base64.getDecoder().decode(field.iv)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
        val decrypted = cipher.doFinal(Base64.getDecoder().decode(field.cipherText))
        return String(decrypted, Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "notes_secret_fields"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}
