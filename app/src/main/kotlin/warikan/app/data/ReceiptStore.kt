package warikan.app.data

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
import java.util.UUID

/**
 * レシート写真の保存場所。写真はアプリ専用領域の receipts/ に置き、
 * 立替にはアプリ専用領域からの相対パス（例：receipts/xxx.jpg）を記録する。
 */
class ReceiptStore(private val context: Context) {
    /** カメラで撮影する先を用意する。記録用の相対パスと、カメラアプリに渡す URI を返す。 */
    fun newCapture(): Pair<String, Uri> {
        val path = "receipts/${UUID.randomUUID()}.jpg"
        val file = File(context.filesDir, path).apply { parentFile?.mkdirs() }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return path to uri
    }

    /** 撮影に失敗した場合などに、写真を消す。 */
    fun delete(path: String) {
        File(context.filesDir, path).delete()
    }

    /** 写真を、長い辺が [maxSize] ピクセル程度になるよう縮小して読み込む。読めなければ null。 */
    suspend fun load(path: String, maxSize: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, path)
        if (!file.exists()) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return@withContext null
        rotateByExif(bitmap, file).asImageBitmap()
    }

    private fun rotateByExif(bitmap: Bitmap, file: File): Bitmap {
        val degrees = when (
            ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
