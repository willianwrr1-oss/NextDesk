package com.nextdesk.app.backup

import android.net.Uri
import java.io.File

/** Fase 8: backup completo em ZIP com manifesto (versão, data, integridade, id). */
interface BackupManager {
    suspend fun createBackup(destination: Uri): Result<BackupInfo>
    suspend fun createBackupFile(file: File): Result<BackupInfo>

    /** Confere o arquivo (manifesto, tamanhos e SHA-256 de tudo) sem mexer nos dados do app. */
    suspend fun validate(source: Uri): Result<BackupInfo>

    /** Substitui os dados do app pelo conteúdo do backup. Depois disso o app precisa reiniciar. */
    suspend fun restore(source: Uri): Result<BackupInfo>
    fun relaunch()

    /** Backups guardados no aparelho: automáticos e o de segurança feito antes de restaurar. */
    suspend fun listLocal(): List<LocalBackup>
    suspend fun deleteLocal(file: File): Boolean

    /** Cria um backup automático em files/backups e apaga os mais antigos além de [keep]. */
    suspend fun autoBackup(keep: Int): Result<BackupInfo>
}

data class LocalBackup(val file: File, val modifiedAt: Long, val sizeBytes: Long, val automatic: Boolean)

/** Regras do backup automático (sem Android, testadas na JVM). */
object AutoBackupPolicy {
    const val AUTO_PREFIX = "auto-"

    fun isDue(now: Long, lastAt: Long, intervalDays: Int): Boolean =
        lastAt <= 0L || now - lastAt >= intervalDays.coerceAtLeast(1) * 86_400_000L

    /** Nomes (auto-aaaammdd-hhmm.zip, que ordenam por data) a apagar para sobrarem só os [keep] mais novos. */
    fun namesToDelete(autoNames: List<String>, keep: Int): List<String> =
        autoNames.filter { it.startsWith(AUTO_PREFIX) && it.endsWith(".zip") }
            .sortedDescending().drop(keep.coerceAtLeast(1))
}

data class BackupInfo(
    val formatVersion: Int,
    val createdAt: Long,
    val backupId: String,
    val sizeBytes: Long,
    val appVersion: String,
    val imageCount: Int,
)
