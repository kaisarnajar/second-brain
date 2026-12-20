package com.kaisarnajar.secondbrain.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * A key that encrypts the app's data: one for the notes database, one for kept originals.
 *
 * It's 32 random bytes, made once. They're kept in [file] only after being sealed with an
 * AES key that lives in the phone's Android Keystore and can't be copied off the phone.
 */
class SealedKey(private val file: File) {

    /** The key, made on first use. */
    @Synchronized
    fun get(): ByteArray {
        if (file.exists()) return open(file.readBytes())
        val raw = ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) }
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeBytes(seal(raw))
        if (!tmp.renameTo(file)) error("Couldn't save the database key")
        return raw
    }

    fun exists(): Boolean = file.exists()

    private fun seal(raw: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
        return cipher.iv + cipher.doFinal(raw)
    }

    private fun open(sealed: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keystoreKey(), GCMParameterSpec(128, sealed, 0, IV_BYTES))
        return cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
    }

    private fun keystoreKey(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val KEYSTORE = "AndroidKeyStore"
        private const val ALIAS = "second_brain_database"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val KEY_BYTES = 32

        /**
         * The key as SQLCipher's raw-key passphrase, x'…', so it's used as the key itself
         * and opening the database skips the slow password stretching.
         */
        fun passphrase(raw: ByteArray): ByteArray =
            ("x'" + raw.joinToString("") { "%02x".format(it) } + "'").toByteArray(Charsets.US_ASCII)
    }
}
