package com.nextdesk.app.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import androidx.room.withTransaction
import com.nextdesk.app.BuildConfig
import com.nextdesk.app.database.AppDatabase
import com.nextdesk.app.database.DB_VERSION
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.system.exitProcess

class AndroidBackupManager(
    private val context: Context,
    private val database: AppDatabase,
) : BackupManager {
    private val dbFile get() = context.getDatabasePath(AppDatabase.FILE_NAME)
    private val imagesDir get() = File(context.filesDir, "images")
    private val workDir get() = File(context.cacheDir, "backup-work")
    private val snapshotDir get() = File(context.cacheDir, "backup-snapshot")
    private val backupsDir get() = File(context.filesDir, "backups")
    private val safetyFile get() = File(backupsDir, "antes-da-restauracao.zip")

    override suspend fun createBackup(destination: Uri): Result<BackupInfo> = withContext(Dispatchers.IO) {
        val result = runCatching {
            val stream = context.contentResolver.openOutputStream(destination, "w") ?: error("Não foi possível abrir o destino.")
            stream.use { snapshotAndWrite(it) }
        }
        if (result.isFailure) runCatching { DocumentsContract.deleteDocument(context.contentResolver, destination) }
        result
    }

    override suspend fun createBackupFile(file: File): Result<BackupInfo> = withContext(Dispatchers.IO) {
        val result = runCatching {
            file.parentFile?.mkdirs()
            file.outputStream().use { snapshotAndWrite(it) }
        }
        if (result.isFailure) file.delete()
        result
    }

    /** Copia o banco num instante em que ninguém escreve e monta o ZIP a partir da cópia. */
    private suspend fun snapshotAndWrite(out: java.io.OutputStream): BackupInfo {
        snapshotDir.deleteRecursively()
        snapshotDir.mkdirs()
        val copy = File(snapshotDir, "nextdesk.db")
        try {
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            database.withTransaction { dbFile.copyTo(copy, overwrite = true) }
            return BackupArchive.write(copy, imagesDir, BuildConfig.VERSION_NAME, DB_VERSION, out)
        } finally {
            snapshotDir.deleteRecursively()
        }
    }

    override suspend fun validate(source: Uri): Result<BackupInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val zip = copyToCache(source)
            try {
                val manifest = BackupArchive.readManifest(zip)
                // Confere também o conteúdo (SHA-256) sem tocar nos dados do app.
                val check = File(workDir, "check")
                BackupArchive.extractAndVerify(zip, check)
                check.deleteRecursively()
                infoOf(manifest, zip.length())
            } finally {
                workDir.deleteRecursively()
            }
        }
    }

    override suspend fun restore(source: Uri): Result<BackupInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val zip = copyToCache(source)
            try {
                val extracted = BackupArchive.extractAndVerify(zip, File(workDir, "x"))
                if (extracted.manifest.dbVersion > DB_VERSION || extracted.manifest.dbVersion < 1) {
                    throw BackupException("Este backup usa um banco de dados de outra versão do NextDesk.")
                }
                // Rede de segurança: guarda os dados atuais antes de trocar.
                createBackupFile(safetyFile)

                database.close()
                val db = dbFile
                File(db.path + "-wal").delete()
                File(db.path + "-shm").delete()
                File(db.path + "-journal").delete()
                val staging = File(db.path + ".novo")
                extracted.dbFile.copyTo(staging, overwrite = true)
                if (!staging.renameTo(db)) {
                    staging.copyTo(db, overwrite = true)
                    staging.delete()
                }

                val images = imagesDir
                val previous = File(context.filesDir, "images.antigas")
                previous.deleteRecursively()
                if (images.exists()) images.renameTo(previous)
                images.mkdirs()
                extracted.imagesDir.listFiles()?.forEach { it.copyTo(File(images, it.name), overwrite = true) }
                previous.deleteRecursively()
                infoOf(extracted.manifest, zip.length())
            } finally {
                workDir.deleteRecursively()
            }
        }
    }

    override suspend fun listLocal(): List<LocalBackup> = withContext(Dispatchers.IO) {
        backupsDir.listFiles { f -> f.isFile && f.name.endsWith(".zip") }.orEmpty()
            .map { LocalBackup(it, it.lastModified(), it.length(), it.name.startsWith(AutoBackupPolicy.AUTO_PREFIX)) }
            .sortedByDescending { it.modifiedAt }
    }

    override suspend fun deleteLocal(file: File): Boolean = withContext(Dispatchers.IO) {
        file.parentFile == backupsDir && file.delete()
    }

    override suspend fun autoBackup(keep: Int): Result<BackupInfo> = withContext(Dispatchers.IO) {
        val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val result = createBackupFile(File(backupsDir, "${AutoBackupPolicy.AUTO_PREFIX}$stamp.zip"))
        if (result.isSuccess) {
            val names = backupsDir.list().orEmpty().toList()
            AutoBackupPolicy.namesToDelete(names, keep).forEach { File(backupsDir, it).delete() }
        }
        result
    }

    override fun relaunch() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK) ?: return
        context.startActivity(intent)
        Handler(Looper.getMainLooper()).postDelayed({ exitProcess(0) }, 400)
    }

    private fun copyToCache(source: Uri): File {
        workDir.deleteRecursively()
        workDir.mkdirs()
        val target = File(workDir, "entrada.zip")
        val stream = context.contentResolver.openInputStream(source) ?: throw BackupException("Não foi possível abrir o arquivo.")
        stream.use { input -> target.outputStream().use { input.copyTo(it) } }
        return target
    }

    private fun infoOf(m: BackupManifest, zipSize: Long) = BackupInfo(
        m.formatVersion, m.createdAt, m.backupId, zipSize, m.appVersion, m.entries.count { it.path.startsWith("images/") },
    )
}
