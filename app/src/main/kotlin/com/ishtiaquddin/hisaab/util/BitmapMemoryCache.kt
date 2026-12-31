package com.ishtiaquddin.hisaab.util

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Memory-bounded [LruCache] for decoded profile avatars and chat media thumbnails.
 * Eliminates repeated Base64/JPEG decoding during LazyColumn scrolling and recompositions,
 * and downsamples oversized images via [BitmapFactory.Options.inSampleSize] to prevent GC jank.
 */
object BitmapMemoryCache {
    private val maxCacheKb: Int = run {
        val maxMemKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        (maxMemKb / 8).coerceIn(4 * 1024, 16 * 1024) // 4 MB .. 16 MB
    }

    private val cache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // 4 bytes per ARGB_8888 pixel -> KB
            val bytes = value.width.toLong() * value.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    /** Fast synchronous cache lookup (safe on Main thread). */
    fun getBase64AvatarCached(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return cache.get(avatarKey(base64))
    }

    /** Decodes a Base64 avatar with downsampling (max 192px) and caches it in LRU memory. */
    fun decodeBase64Avatar(base64: String, maxDimPx: Int = 192): ImageBitmap? {
        val clean = base64.trim()
        if (clean.isEmpty()) return null
        val key = avatarKey(clean)
        cache.get(key)?.let { return it }
        return runCatching {
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
            if (bmp != null) cache.put(key, bmp)
            bmp
        }.getOrNull()
    }

    /** Fast synchronous cache lookup for a chat thumbnail file. */
    fun getFileThumbnailCached(path: String, maxDimPx: Int = 512): ImageBitmap? {
        if (path.isBlank()) return null
        return cache.get("file:$maxDimPx:$path")
    }

    /** Decodes a local image file downsampled to [maxDimPx] and caches it in LRU memory. */
    fun decodeFileThumbnail(path: String, maxDimPx: Int = 512): ImageBitmap? {
        if (path.isBlank()) return null
        val key = "file:$maxDimPx:$path"
        cache.get(key)?.let { return it }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
            if (bmp != null) cache.put(key, bmp)
            bmp
        }.getOrNull()
    }

    fun evictAll() {
        cache.evictAll()
    }

    private fun avatarKey(base64: String): String {
        val clean = base64.trim()
        return "av:${clean.length}:${clean.hashCode()}"
    }

    internal fun computeInSampleSize(width: Int, height: Int, maxDimPx: Int): Int {
        if (width <= 0 || height <= 0 || maxDimPx <= 0) return 1
        var sample = 1
        val maxSide = maxOf(width, height)
        while (maxSide / (sample * 2) >= maxDimPx) {
            sample *= 2
        }
        return sample
    }
}
