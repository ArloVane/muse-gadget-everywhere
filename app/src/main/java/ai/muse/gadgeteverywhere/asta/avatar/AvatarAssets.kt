package ai.muse.gadgeteverywhere.asta.avatar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException

/** Production asset plumbing for [AvatarView] (design D5). */
object AvatarAssets {
    /** Longest edge after decode: 1200 px source -> ~880 px (about 3.1 MB per bitmap). */
    const val TARGET_PX = 880
    const val MAX_BYTES = 16L * 1024 * 1024

    /**
     * Decodes `assets/asta/<name>.png`, then scales to [TARGET_PX].
     * `inSampleSize` only does powers of two (1200 -> 600), so we decode once at full
     * size, scale with `createScaledBitmap`, and recycle the full-size original.
     * [verifikasi di device] kualitas gambar dan puncak memori (alternatif: inDensity/inTargetDensity).
     */
    fun loader(context: Context): (String) -> Bitmap {
        val assets = context.applicationContext.assets
        return { name ->
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val src = assets.open("asta/$name.png").use { BitmapFactory.decodeStream(it, null, opts) }
                ?: throw IOException("cannot decode asta/$name.png")
            val longest = maxOf(src.width, src.height)
            if (longest <= TARGET_PX) {
                src
            } else {
                val f = TARGET_PX.toFloat() / longest
                val w = maxOf(1, Math.round(src.width * f))
                val h = maxOf(1, Math.round(src.height * f))
                val scaled = Bitmap.createScaledBitmap(src, w, h, true)
                if (scaled !== src) src.recycle()
                scaled
            }
        }
    }

    fun newCache(loader: (String) -> Bitmap): BoundedAssetCache<Bitmap> =
        BoundedAssetCache(MAX_BYTES, { it.byteCount.toLong() }, loader)

    fun newCache(context: Context): BoundedAssetCache<Bitmap> = newCache(loader(context))
}
