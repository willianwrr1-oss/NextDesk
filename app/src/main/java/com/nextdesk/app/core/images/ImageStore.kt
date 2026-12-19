package com.nextdesk.app.core.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

data class ImportedImage(val file: String, val width: Int, val height: Int)

/**
 * Guarda as imagens inseridas nas páginas dentro do armazenamento privado do app
 * (filesDir/images), reduzidas a no máximo [MAX_SIDE] pixels no lado maior.
 */
class ImageStore(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "images")
    private val cameraDir = File(appContext.cacheDir, "camera")

    fun file(name: String): File = File(dir, name)

    /** Arquivo temporário e Uri para a câmera gravar a foto. */
    fun newCameraTarget(): Pair<Uri, File> {
        cameraDir.mkdirs()
        val target = File(cameraDir, "foto-${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", target)
        return uri to target
    }

    /** Importa uma imagem da galeria ou da câmera; devolve nulo se não conseguir ler. */
    suspend fun import(uri: Uri): ImportedImage? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = appContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE) }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return@runCatching null
            val rotation = resolver.openInputStream(uri)?.use { exifRotation(it) } ?: 0

            var bitmap = decoded
            val longest = max(bitmap.width, bitmap.height)
            if (longest > MAX_SIDE) {
                val k = MAX_SIDE.toFloat() / longest
                bitmap = Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).toInt().coerceAtLeast(1), (bitmap.height * k).toInt().coerceAtLeast(1), true)
            }
            if (rotation != 0) {
                bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
            }

            dir.mkdirs()
            val png = bitmap.hasAlpha()
            val name = "${UUID.randomUUID()}.${if (png) "png" else "jpg"}"
            FileOutputStream(file(name)).use {
                bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 88, it)
            }
            ImportedImage(name, bitmap.width, bitmap.height)
        }.getOrNull()
    }

    /** Foto da câmera: importa e apaga o arquivo temporário. */
    suspend fun importCameraFile(temp: File, uri: Uri): ImportedImage? {
        val result = import(uri)
        withContext(Dispatchers.IO) { temp.delete() }
        return result
    }

    /** Carrega para desenhar na tela, com no máximo [maxSide] pixels. */
    suspend fun load(name: String, maxSide: Int = 1600): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val f = file(name)
            if (!f.exists()) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, bounds)
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSide) }
            BitmapFactory.decodeFile(f.path, options)?.asImageBitmap()
        }.getOrNull()
    }

    private fun exifRotation(stream: java.io.InputStream): Int =
        when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }

    companion object {
        const val MAX_SIDE = 2000

        /** Potência de 2 que deixa o lado maior ainda >= [target] (quando possível). */
        fun sampleSize(w: Int, h: Int, target: Int): Int {
            var sample = 1
            var longest = max(w, h)
            while (longest / 2 >= target) { longest /= 2; sample *= 2 }
            return sample
        }
    }
}
