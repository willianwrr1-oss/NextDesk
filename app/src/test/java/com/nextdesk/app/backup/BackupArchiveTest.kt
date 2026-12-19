package com.nextdesk.app.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupArchiveTest {
    @get:Rule val tmp = TemporaryFolder()

    private val magic = "SQLite format 3\u0000".toByteArray(Charsets.ISO_8859_1)

    private fun fakeDb(extra: String = "dados"): File = tmp.newFile().also { it.writeBytes(magic + extra.toByteArray()) }

    private fun imagesWith(vararg names: String): File = tmp.newFolder().also { dir ->
        names.forEach { File(dir, it).writeBytes(it.toByteArray() + ByteArray(1000) { i -> i.toByte() }) }
    }

    private fun makeBackup(db: File = fakeDb(), images: File = imagesWith("a.jpg", "b.png")): Pair<File, BackupInfo> {
        val zip = tmp.newFile("backup-${System.nanoTime()}.zip")
        val info = zip.outputStream().use { BackupArchive.write(db, images, "0.8.0", 1, it, now = 1_800_000_000_000) }
        return zip to info
    }

    @Test fun roundTripRestoresEveryFile() {
        val db = fakeDb("conteudo do banco")
        val images = imagesWith("a.jpg", "b.png")
        val (zip, info) = makeBackup(db, images)
        assertEquals(2, info.imageCount)
        assertEquals(1_800_000_000_000, info.createdAt)

        val out = BackupArchive.extractAndVerify(zip, File(tmp.root, "saida"))
        assertEquals(1, out.manifest.formatVersion)
        assertEquals("0.8.0", out.manifest.appVersion)
        assertEquals(1, out.manifest.dbVersion)
        assertTrue(db.readBytes().contentEquals(out.dbFile.readBytes()))
        assertEquals(listOf("a.jpg", "b.png"), out.imagesDir.list()!!.sorted())
        assertTrue(File(images, "a.jpg").readBytes().contentEquals(File(out.imagesDir, "a.jpg").readBytes()))
    }

    @Test fun backupWithoutImagesIsValid() {
        val (zip, info) = makeBackup(images = tmp.newFolder())
        assertEquals(0, info.imageCount)
        BackupArchive.extractAndVerify(zip, File(tmp.root, "saida"))
    }

    @Test fun readManifestDoesNotNeedExtraction() {
        val (zip, info) = makeBackup()
        assertEquals(info.backupId, BackupArchive.readManifest(zip).backupId)
    }

    /** Reescreve o ZIP trocando o conteúdo de uma entrada, mantendo o manifesto original. */
    private fun tamper(zip: File, path: String, newContent: ByteArray): File {
        val out = tmp.newFile("adulterado-${System.nanoTime()}.zip")
        java.util.zip.ZipFile(zip).use { src ->
            ZipOutputStream(out.outputStream()).use { dst ->
                src.entries().asSequence().forEach { e ->
                    dst.putNextEntry(ZipEntry(e.name))
                    dst.write(if (e.name == path) newContent else src.getInputStream(e).readBytes())
                    dst.closeEntry()
                }
            }
        }
        return out
    }

    @Test fun changedImageIsDetected() {
        val (zip, _) = makeBackup()
        val bad = tamper(zip, "images/a.jpg", ByteArray(1004) { 7 })
        val ex = assertThrows(BackupException::class.java) { BackupArchive.extractAndVerify(bad, File(tmp.root, "x")) }
        assertTrue(ex.message!!.contains("images/a.jpg"))
        assertFalse(File(tmp.root, "x").exists())
    }

    @Test fun biggerFileThanDeclaredIsRejected() {
        val (zip, _) = makeBackup()
        val bad = tamper(zip, "images/b.png", ByteArray(50_000))
        assertThrows(BackupException::class.java) { BackupArchive.extractAndVerify(bad, File(tmp.root, "x")) }
    }

    private fun zipOf(vararg files: Pair<String, ByteArray>): File {
        val out = tmp.newFile("z-${System.nanoTime()}.zip")
        ZipOutputStream(out.outputStream()).use { z ->
            files.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() }
        }
        return out
    }

    @Test fun zipWithoutManifestIsRejected() {
        val zip = zipOf("database/nextdesk.db" to magic)
        assertThrows(BackupException::class.java) { BackupArchive.readManifest(zip) }
    }

    @Test fun garbageIsRejected() {
        val file = tmp.newFile().also { it.writeText("isto não é um zip") }
        assertThrows(Exception::class.java) { BackupArchive.extractAndVerify(file, File(tmp.root, "x")) }
    }

    @Test fun extraFileNotInManifestIsRejected() {
        val (zip, _) = makeBackup()
        val out = tmp.newFile("extra.zip")
        java.util.zip.ZipFile(zip).use { src ->
            ZipOutputStream(out.outputStream()).use { dst ->
                src.entries().asSequence().forEach { e -> dst.putNextEntry(ZipEntry(e.name)); dst.write(src.getInputStream(e).readBytes()); dst.closeEntry() }
                dst.putNextEntry(ZipEntry("images/intruso.jpg")); dst.write(1); dst.closeEntry()
            }
        }
        assertThrows(BackupException::class.java) { BackupArchive.readManifest(out) }
    }

    @Test fun unsafeNamesAreRejected() {
        assertFalse(BackupArchive.isSafeEntry("../fora.db"))
        assertFalse(BackupArchive.isSafeEntry("images/../../x"))
        assertFalse(BackupArchive.isSafeEntry("images/sub/a.jpg"))
        assertFalse(BackupArchive.isSafeEntry("/etc/passwd"))
        assertFalse(BackupArchive.isSafeEntry("images/.oculto"))
        assertTrue(BackupArchive.isSafeEntry("images/3f2a-1.jpg"))
        assertTrue(BackupArchive.isSafeEntry("database/nextdesk.db"))

        val manifest = BackupManifest(1, "id", 1, "0.8.0", 1, listOf(BackupEntry("../fora.db", 1, "00")))
        val zip = zipOf(BackupArchive.MANIFEST to manifest.toJson().toByteArray(), "../fora.db" to byteArrayOf(1))
        assertThrows(BackupException::class.java) { BackupArchive.readManifest(zip) }
    }

    @Test fun newerFormatIsRejected() {
        val manifest = BackupManifest(99, "id", 1, "9.0", 1, listOf(BackupEntry("database/nextdesk.db", 1, "00")))
        val zip = zipOf(BackupArchive.MANIFEST to manifest.toJson().toByteArray(), "database/nextdesk.db" to byteArrayOf(1))
        val ex = assertThrows(BackupException::class.java) { BackupArchive.readManifest(zip) }
        assertTrue(ex.message!!.contains("mais nova"))
    }

    @Test fun databaseThatIsNotSqliteIsRejected() {
        val (zip, info) = makeBackup(db = tmp.newFile().also { it.writeText("não sou sqlite") })
        assertEquals(2, info.imageCount)
        assertThrows(BackupException::class.java) { BackupArchive.extractAndVerify(zip, File(tmp.root, "x")) }
    }

    @Test fun foreignJsonIsRejected() {
        val zip = zipOf(BackupArchive.MANIFEST to """{"app":"Outro","files":[]}""".toByteArray())
        assertThrows(BackupException::class.java) { BackupArchive.readManifest(zip) }
    }

    @Test fun manifestJsonRoundTrip() {
        val m = BackupManifest(1, "abc", 123, "0.8.0", 1, listOf(BackupEntry("database/nextdesk.db", 10, "ff")))
        assertEquals(m, BackupManifest.parse(m.toJson()))
    }
}
