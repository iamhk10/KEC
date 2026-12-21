package com.iamhk10.kec.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/** The profile picture: copied, centre-cropped to a square and shrunk, then kept privately in the app's storage. */
object ProfilePhoto {
    private const val SIZE = 512
    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, "profile.jpg")

    fun exists(ctx: Context) = file(ctx).exists()

    fun load(ctx: Context): ImageBitmap? = try {
        val f = file(ctx)
        if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
    } catch (e: Throwable) { null }

    fun delete(ctx: Context) { runCatching { file(ctx).delete() } }

    fun save(ctx: Context, uri: Uri): Boolean = try {
        val src: Bitmap? = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, info, _ ->
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width; val h = info.size.height
                val scale = SIZE.toFloat() / min(w, h)
                if (scale < 1f) dec.setTargetSize((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE) sample *= 2
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        }
        if (src == null) false else {
            val m = min(src.width, src.height)
            val square = Bitmap.createBitmap(src, (src.width - m) / 2, (src.height - m) / 2, m, m)
            val out = if (m > SIZE) Bitmap.createScaledBitmap(square, SIZE, SIZE, true) else square
            val tmp = File(ctx.applicationContext.filesDir, "profile.tmp")
            tmp.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            tmp.renameTo(file(ctx)) || run { file(ctx).writeBytes(tmp.readBytes()); tmp.delete(); true }
        }
    } catch (e: Throwable) { false }
}
