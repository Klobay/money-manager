package app.moneymanager.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FaceStore(private val context: Context) {
    private val folder get() = File(context.filesDir, "faces").apply { mkdirs() }

    private fun file(avatar: String?): File? =
        avatar?.takeIf { it.startsWith(PHOTO) }?.removePrefix(PHOTO)?.takeIf { id -> id.isNotEmpty() && id.all { it.isLetterOrDigit() || it == '-' } }?.let { File(folder, "$it.jpg") }

    suspend fun store(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = square(decode(uri))
            val avatar = PHOTO + UUID.randomUUID()
            checkNotNull(file(avatar)).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 84, it)) }
            avatar
        }.getOrNull()
    }

    private fun decode(uri: Uri): Bitmap {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= 28) return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize((minOf(info.size.width, info.size.height) / SIDE).coerceAtLeast(1))
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply { inSampleSize = Integer.highestOneBit((minOf(bounds.outWidth, bounds.outHeight) / SIDE).coerceAtLeast(1)) }
        val bitmap = checkNotNull(resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) })
        val turn = when (resolver.openInputStream(uri)!!.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(turn) }, true)
    }

    private fun square(b: Bitmap): Bitmap {
        val side = minOf(b.width, b.height)
        val scale = SIDE.toFloat() / side
        return Bitmap.createBitmap(b, (b.width - side) / 2, (b.height - side) / 2, side, side, Matrix().apply { postScale(scale, scale) }, true)
    }

    fun encode(avatar: String?): String? = file(avatar)?.takeIf { it.exists() }?.let { Base64.encodeToString(it.readBytes(), Base64.NO_WRAP) }

    fun restore(avatar: String?, photo: String?): String? {
        val target = file(avatar) ?: return avatar?.takeUnless { it.startsWith(PHOTO) }
        if (photo == null) return avatar.takeIf { target.exists() }
        return runCatching {
            target.writeBytes(Base64.decode(photo, Base64.DEFAULT))
            avatar
        }.getOrNull()
    }

    fun keepOnly(avatars: List<String>) {
        val kept = avatars.mapNotNullTo(HashSet()) { file(it)?.name }
        folder.listFiles()?.forEach { if (it.name !in kept && System.currentTimeMillis() - it.lastModified() > HOUR) it.delete() }
    }

    companion object {
        const val PHOTO = "photo:"
        const val LETTER = "letter"
        private const val SIDE = 384
        private const val HOUR = 3_600_000L
        private val cache = LruCache<String, Bitmap>(24)

        suspend fun load(context: Context, avatar: String): Bitmap? = cache.get(avatar) ?: withContext(Dispatchers.IO) {
            FaceStore(context.applicationContext).file(avatar)?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.also { cache.put(avatar, it) }
        }

        fun ready(avatar: String): Bitmap? = cache.get(avatar)
    }
}
