package com.nextdesk.app.core.storage

import android.content.Context
import com.nextdesk.app.database.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class StorageUsage(
    val database: Long, val images: Long, val imageCount: Int,
    val backups: Long, val backupCount: Int, val temporary: Long,
) {
    val total get() = database + images + backups + temporary
}

/** Quanto espaço o app usa e limpeza dos arquivos temporários (cache, fotos da câmera, PDFs compartilhados). */
class StorageManager(context: Context) {
    private val appContext = context.applicationContext

    suspend fun usage(): StorageUsage = withContext(Dispatchers.IO) {
        val db = appContext.getDatabasePath(AppDatabase.FILE_NAME)
        val dbSize = listOf("", "-wal", "-shm").sumOf { File(db.path + it).length() }
        val images = File(appContext.filesDir, "images").listFiles().orEmpty().filter { it.isFile }
        val backups = File(appContext.filesDir, "backups").listFiles().orEmpty().filter { it.isFile }
        StorageUsage(
            database = dbSize,
            images = images.sumOf { it.length() }, imageCount = images.size,
            backups = backups.sumOf { it.length() }, backupCount = backups.size,
            temporary = sizeOf(appContext.cacheDir),
        )
    }

    /** Apaga o conteúdo do cache e devolve quantos bytes foram liberados. */
    suspend fun clearTemporary(): Long = withContext(Dispatchers.IO) {
        val before = sizeOf(appContext.cacheDir)
        appContext.cacheDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
        (before - sizeOf(appContext.cacheDir)).coerceAtLeast(0)
    }

    private fun sizeOf(file: File): Long =
        if (file.isFile) file.length() else file.listFiles().orEmpty().sumOf { sizeOf(it) }
}
