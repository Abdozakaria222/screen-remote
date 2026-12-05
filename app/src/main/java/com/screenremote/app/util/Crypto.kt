package com.screenremote.app.util

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * تشفير بيانات الاعتماد (كلمات السر) بمفتاح محفوظ داخل Android Keystore.
 * لا يخرج المفتاح من الـ Keystore أبداً. عند تعذّر التشفير على جهاز ما
 * نعود لتخزين النص كما هو مع علامة "P:" حتى لا يتعطّل التطبيق.
 */
object Crypto {

    private const val KEY_ALIAS = "screenremote_creds"
    private const val TRANSFORM = "AES/GCM/NoPadding"

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: String): String = try {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        "E:$iv:$ct"
    } catch (e: Exception) {
        "P:$plain"
    }

    fun decrypt(stored: String): String = try {
        when {
            stored.startsWith("P:") -> stored.substring(2)
            stored.startsWith("E:") -> {
                val parts = stored.split(":")
                val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                val ct = Base64.decode(parts[2], Base64.NO_WRAP)
                val cipher = Cipher.getInstance(TRANSFORM)
                cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(ct), Charsets.UTF_8)
            }
            else -> stored
        }
    } catch (e: Exception) {
        ""
    }
}
