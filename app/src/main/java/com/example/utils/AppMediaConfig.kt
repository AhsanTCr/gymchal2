package com.example.utils

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File

/**
 * Caps Coil image disk/memory caches and prunes temporary story video caches
 * so on-device app storage stays lean during prolonged usage.
 */
object AppMediaConfig {

    private const val IMAGE_CACHE_MAX_BYTES = 32L * 1024L * 1024L // 32 MB
    const val STORY_CACHE_MAX_BYTES = 25L * 1024L * 1024L // 25 MB
    private const val ORPHAN_RECORDING_MAX_AGE_MS = 2L * 60L * 60L * 1000L // 2 hours

    @Volatile
    private var sharedImageLoader: ImageLoader? = null

    fun install(context: Context) {
        val loader = getImageLoader(context)
        Coil.setImageLoader(loader)
    }

    fun getImageLoader(context: Context): ImageLoader {
        sharedImageLoader?.let { return it }
        synchronized(this) {
            sharedImageLoader?.let { return it }
            val appContext = context.applicationContext
            val built = ImageLoader.Builder(appContext)
                .memoryCache {
                    MemoryCache.Builder(appContext)
                        .maxSizePercent(0.15)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(appContext.cacheDir, "image_cache"))
                        .maxSizeBytes(IMAGE_CACHE_MAX_BYTES)
                        .build()
                }
                .respectCacheHeaders(false)
                .crossfade(true)
                .build()
            sharedImageLoader = built
            return built
        }
    }

    fun pruneRuntimeMediaCaches(context: Context) {
        val appContext = context.applicationContext
        val storyDir = File(appContext.cacheDir, "club_stories_cache")
        enforceDirectoryMaxBytes(storyDir, STORY_CACHE_MAX_BYTES)

        val now = System.currentTimeMillis()
        appContext.cacheDir.listFiles()?.forEach { file ->
            if (file.isFile &&
                file.name.startsWith("story_rec_") &&
                file.name.endsWith(".mp4") &&
                (now - file.lastModified() > ORPHAN_RECORDING_MAX_AGE_MS)
            ) {
                runCatching { file.delete() }
            }
        }
    }

    fun enforceDirectoryMaxBytes(directory: File, maxBytes: Long = STORY_CACHE_MAX_BYTES) {
        if (!directory.exists() || !directory.isDirectory) return
        val files = directory.listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.lastModified() }
            ?.toMutableList()
            ?: return
        var totalBytes = files.sumOf { it.length() }
        var idx = 0
        while (totalBytes > maxBytes && idx < files.size) {
            val candidate = files[idx]
            val len = candidate.length()
            if (runCatching { candidate.delete() }.getOrDefault(false)) {
                totalBytes -= len
            }
            idx++
        }
    }
}
