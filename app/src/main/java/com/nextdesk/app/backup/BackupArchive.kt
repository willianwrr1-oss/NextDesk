package com.nextdesk.app.backup

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class BackupException(message: String) : Exception(message)

data class BackupEntry(val path: String, val size: Long, val sha256: String)

data class BackupManifest(
    val formatVersion: Int,
    val backupId: String,
    val createdAt: Long,
    val appVersion: String,
    val dbVersion: Int,
    val entries: List<BackupEntry>,
) {
    fun toJson(): String = JSONObject().apply {
        put("app", "NextDesk")
        put("formatVersion", formatVersion)
        put("backupId", backupId)
        put("createdAt", createdAt)
        put("appVersion", appVersion)
        put("dbVersion", dbVersion)
        put("files", JSONArray().also { arr ->
            entries.forEach { arr.put(JSONObject().put("path", it.path).put("size", it.size).put("sha256", it.sha256)) }
        })
    }.toString(2)

    companion object {
        fun parse(text: String): BackupManifest {
            val o = try { JSONObject(text) } catch (e: Exception) { throw BackupException("Manifesto ilegível.") }
            if (o.optString("app") != "NextDesk") throw BackupException("O arquivo não é um backup do NextDesk.")
            val files = o.optJSONArray("files") ?: throw BackupException("Manifesto sem lista de arquivos.")
            val entries = (0 until files.length()).map {
                val f = files.getJSONObject(it)
                BackupEntry(f.getString("path"), f.getLong("size"), f.getString("sha256"))
            }
            return BackupManifest(
                formatVersion = o.optInt("formatVersion", -1),
                backupId = o.optString("backupId"),
                createdAt = o.optLong("createdAt"),
                appVersion = o.optString("appVersion"),
                dbVersion = o.optInt("dbVersion", -1),
                entries = entries,
            )
        }
    }
}

class ExtractedBackup(val manifest: BackupManifest, val dbFile: File, val imagesDir: File)

/**
 * Formato do ZIP de backup (sem dependência do Android, testável na JVM):
 *  - manifest.json   versão do formato, id, data, versão do app e do banco, tamanho e SHA-256 de cada arquivo
 *  - database/nextdesk.db
 *  - images/<arquivo>   imagens das páginas
 */
object BackupArchive {
    const val FORMAT_VERSION = 1
    const val MANIFEST = "manifest.json"
    const val DB_ENTRY = "database/nextdesk.db"
    private val IMAGE_ENTRY = Regex("^images/[A-Za-z0-9][A-Za-z0-9._-]{0,120}$")
    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.ISO_8859_1)

    fun isSafeEntry(path: String): Boolean = path == DB_ENTRY || IMAGE_ENTRY.matches(path)

    fun write(
        dbFile: File, imagesDir: File, appVersion: String, dbVersion: Int,
        out: OutputStream, now: Long = System.currentTimeMillis(),
    ): BackupInfo {
        val entries = ArrayList<BackupEntry>()
        var total = 0L
        return ZipOutputStream(out).use { zip ->
            fun add(path: String, file: File) {
                zip.putNextEntry(ZipEntry(path))
                val digest = MessageDigest.getInstance("SHA-256")
                var size = 0L
                file.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        zip.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        size += n
                    }
                }
                zip.closeEntry()
                entries.add(BackupEntry(path, size, hex(digest.digest())))
                total += size
            }
            add(DB_ENTRY, dbFile)
            imagesDir.listFiles()?.filter { it.isFile }?.sortedBy { it.name }?.forEach { image ->
                val path = "images/${image.name}"
                if (isSafeEntry(path)) add(path, image)
            }
            val manifest = BackupManifest(FORMAT_VERSION, UUID.randomUUID().toString(), now, appVersion, dbVersion, entries)
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(manifest.toJson().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            BackupInfo(FORMAT_VERSION, now, manifest.backupId, total, appVersion, entries.size - 1)
        }
    }

    /** Só lê o manifesto e confere que a estrutura é válida; não extrai nada. */
    fun readManifest(zipFile: File): BackupManifest = ZipFile(zipFile).use { zip ->
        val manifest = loadManifest(zip)
        checkStructure(zip, manifest)
        manifest
    }

    /** Extrai para [target] conferindo tamanho e SHA-256 de cada arquivo. Qualquer divergência cancela tudo. */
    fun extractAndVerify(zipFile: File, target: File): ExtractedBackup {
        target.deleteRecursively()
        target.mkdirs()
        return try {
            ZipFile(zipFile).use { zip ->
                val manifest = loadManifest(zip)
                checkStructure(zip, manifest)
                manifest.entries.forEach { entry ->
                    val out = File(target, entry.path)
                    out.parentFile?.mkdirs()
                    val zipEntry = zip.getEntry(entry.path)
                    zip.getInputStream(zipEntry).use { copyChecked(it, out, entry) }
                }
                val db = File(target, DB_ENTRY)
                val head = ByteArray(SQLITE_MAGIC.size)
                val read = db.inputStream().use { it.read(head) }
                if (read != head.size || !head.contentEquals(SQLITE_MAGIC)) throw BackupException("O banco de dados do backup está inválido.")
                ExtractedBackup(manifest, db, File(target, "images"))
            }
        } catch (e: Exception) {
            target.deleteRecursively()
            throw if (e is BackupException) e else BackupException("Arquivo de backup corrompido ou ilegível.")
        }
    }

    private fun loadManifest(zip: ZipFile): BackupManifest {
        val entry = zip.getEntry(MANIFEST) ?: throw BackupException("O arquivo não é um backup do NextDesk (sem manifesto).")
        if (entry.size > 5_000_000) throw BackupException("Manifesto grande demais.")
        val text = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
        val manifest = BackupManifest.parse(text)
        if (manifest.formatVersion < 1) throw BackupException("Versão do backup desconhecida.")
        if (manifest.formatVersion > FORMAT_VERSION) throw BackupException("Este backup foi feito por uma versão mais nova do NextDesk.")
        return manifest
    }

    private fun checkStructure(zip: ZipFile, manifest: BackupManifest) {
        val paths = manifest.entries.map { it.path }
        if (paths.size != paths.toSet().size) throw BackupException("Manifesto com arquivos repetidos.")
        if (paths.any { !isSafeEntry(it) }) throw BackupException("Backup com nome de arquivo não permitido.")
        if (DB_ENTRY !in paths) throw BackupException("O backup não contém o banco de dados.")
        val inZip = zip.entries().asSequence().filter { !it.isDirectory }.map { it.name }.toList()
        if (inZip.size != inZip.toSet().size) throw BackupException("Backup com arquivos repetidos.")
        val expected = paths.toSet() + MANIFEST
        if (inZip.toSet() != expected) throw BackupException("O conteúdo do backup não confere com o manifesto.")
    }

    private fun copyChecked(input: InputStream, out: File, entry: BackupEntry) {
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        out.outputStream().use { stream ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                size += n
                if (size > entry.size) throw BackupException("Arquivo maior que o declarado: ${entry.path}")
                digest.update(buffer, 0, n)
                stream.write(buffer, 0, n)
            }
        }
        if (size != entry.size || hex(digest.digest()) != entry.sha256) {
            throw BackupException("Falha de integridade em ${entry.path}.")
        }
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}
