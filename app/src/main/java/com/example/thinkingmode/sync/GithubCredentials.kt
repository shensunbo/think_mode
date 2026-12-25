package com.example.thinkingmode.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The write token stays on the device. JSON uploads have their own last-success time. */
class GithubCredentials(context: Context) {
    private val prefs = context.getSharedPreferences("github_private", Context.MODE_PRIVATE)
    private val alias = "thinkingmode.token.v1"
    val configured get() = prefs.contains("token")
    val lastUpload get() = prefs.getLong("lastJsonUpload", 0)

    fun uploaded() {
        prefs.edit().putLong("lastJsonUpload", System.currentTimeMillis()).apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
        }.generateKey()
    }

    fun save(value: String?) {
        val editor = prefs.edit()
        if (value == null) editor.remove("token") else {
            val token = value.trim()
            if (token.isEmpty() || token.length > 512 || token.any { it.code !in 33..126 })
                throw BackupFailure("请检查 GitHub 令牌。")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val bytes = cipher.iv + cipher.doFinal(token.toByteArray())
            editor.putString("token", Base64.getEncoder().encodeToString(bytes))
        }
        if (!editor.commit()) throw BackupFailure("授权设置保存失败。")
    }

    fun token(): String {
        val stored = prefs.getString("token", null) ?: throw BackupFailure("请先设置 GitHub 令牌。")
        return try {
            val bytes = Base64.getDecoder().decode(stored)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
            cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString()
        } catch (_: Exception) {
            throw BackupFailure("无法读取 GitHub 令牌，请重新设置。")
        }
    }
}
