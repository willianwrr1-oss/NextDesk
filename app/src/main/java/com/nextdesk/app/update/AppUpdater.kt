package com.nextdesk.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.nextdesk.app.domain.ReleaseInfo
import com.nextdesk.app.domain.UpdateCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Atualização pelas Releases do GitHub. O endereço fica fixo no código. */
object AppUpdater {
    const val REPO = "willianwrr1-oss/NextDesk"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val MIN_APK_BYTES = 1_000_000L

    sealed interface CheckResult {
        data class Ok(val release: ReleaseInfo) : CheckResult
        data class Failed(val reason: String) : CheckResult
    }

    suspend fun fetchLatest(): CheckResult = withContext(Dispatchers.IO) {
        try {
            val c = open(API)
            c.setRequestProperty("Accept", "application/vnd.github+json")
            when (val code = c.responseCode) {
                200 -> UpdateCheck.parseRelease(c.inputStream.bufferedReader().use { it.readText() })
                    ?.let { CheckResult.Ok(it) } ?: CheckResult.Failed("resposta inválida do GitHub")
                404 -> CheckResult.Failed("nenhuma Release publicada (o repositório precisa ser público)")
                403, 429 -> CheckResult.Failed("limite de consultas do GitHub (erro $code); tente mais tarde")
                else -> CheckResult.Failed("erro $code do GitHub")
            }
        } catch (e: IOException) {
            CheckResult.Failed("sem conexão com a internet")
        } catch (e: Exception) {
            CheckResult.Failed(e.message ?: "erro inesperado")
        }
    }

    /** Baixa o APK para cache/update/NextDesk.apk, seguindo redirecionamentos à mão (só https). */
    suspend fun download(context: Context, url: String, onProgress: (done: Long, total: Long) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "NextDesk.apk")
        var current = url
        var c: HttpURLConnection? = null
        for (hop in 0 until 6) {
            require(current.startsWith("https://")) { "endereço de download não é https" }
            val conn = open(current).apply { instanceFollowRedirects = false }
            val code = conn.responseCode
            if (code in 300..399) {
                current = conn.getHeaderField("Location") ?: throw IOException("redirecionamento sem destino")
                conn.disconnect()
                continue
            }
            if (code != 200) throw IOException("download recusado (erro $code)")
            c = conn
            break
        }
        val conn = c ?: throw IOException("redirecionamentos demais")
        val total = conn.contentLengthLong
        try {
            conn.inputStream.use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var lastEmit = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        done += n
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 250L) { lastEmit = now; onProgress(done, total) }
                    }
                    onProgress(done, total)
                }
            }
            if (out.length() < MIN_APK_BYTES) throw IOException("arquivo baixado pequeno demais (${out.length()} bytes)")
            val info = context.packageManager.getPackageArchiveInfo(out.absolutePath, 0)
                ?: throw IOException("o arquivo baixado não é um APK válido")
            if (info.packageName != context.packageName) throw IOException("o APK é de outro app (${info.packageName})")
        } catch (e: Exception) {
            out.delete()
            throw e
        }
        out
    }

    /** Abre o instalador. Devolve false quando faltou a permissão de "instalar apps desconhecidos" e a tela dela foi aberta. */
    fun install(context: Context, apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }

    /** Apaga o APK baixado (cache/update). O Android não deixa apagar durante a instalação, então isto roda na abertura do app. */
    fun cleanup(context: Context) {
        File(context.cacheDir, "update").listFiles()?.forEach { it.delete() }
    }

    fun openInBrowser(context: Context, url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun installedCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "NextDesk-Updater")
    }
}

/** Subclasse vazia: dá ao instalador uma authority própria, sem brigar com o FileProvider padrão. */
class UpdateFileProvider : FileProvider()
