package com.example.thinkingmode.sync

import com.example.thinkingmode.model.Backup
import com.example.thinkingmode.storage.RecordStore
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Read-only compatibility for backups written by 0.3.0. Never used for new backups. */
internal object LegacyBackup {
    private val magic = "TM01".toByteArray()
    private const val SALT = 16
    private const val IV = 12
    private const val TAG = 16
    private const val HEADER = 4 + SALT + IV
    const val MAX_FILE = RecordStore.MAX_BACKUP_BYTES + HEADER + TAG

    private fun cipher(password: CharArray, header: ByteArray): Cipher {
        val spec = PBEKeySpec(password, header.copyOfRange(4, 4 + SALT), 600_000, 256)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG * 8, header, 4 + SALT, IV))
                updateAAD(header)
            }
        } finally {
            key.fill(0)
        }
    }

    fun decrypt(file: ByteArray, password: CharArray): Backup {
        if (file.size !in (HEADER + TAG + 1)..MAX_FILE || !file.copyOfRange(0, 4).contentEquals(magic))
            throw BackupFailure("远端文件大小或格式不正确，未更改任何数据。")
        val bytes = try {
            cipher(password, file.copyOfRange(0, HEADER))
                .doFinal(file, HEADER, file.size - HEADER)
        } catch (_: GeneralSecurityException) {
            throw BackupFailure("备份密码不正确或文件已损坏，未更改任何数据。")
        }
        return try {
            RecordStore.parseBackup(bytes.decodeToString(throwOnInvalidSequence = true))
        } catch (_: Exception) {
            throw BackupFailure("远端手记未通过数据校验。")
        } finally {
            bytes.fill(0)
        }
    }
}
