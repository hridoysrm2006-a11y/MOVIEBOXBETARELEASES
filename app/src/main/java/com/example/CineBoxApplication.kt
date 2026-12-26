package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.AssetMetadata
import coil.decode.ContentMetadata
import coil.decode.DecodeResult
import coil.decode.DecodeUtils
import coil.decode.Decoder
import coil.decode.ResourceMetadata
import coil.disk.DiskCache
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.isOriginal
import coil.size.pxOrElse
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class CineBoxApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        // All installs subscribe to the shared release topic so published releases can reach
        // the device even when the app is not currently open.
        FirebaseMessaging.getInstance().subscribeToTopic("new_releases")
    }

    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Accept", "image/jpeg,image/png,image/webp,*/*;q=0.8")
                    .header("User-Agent", "MovieBox2.0/1.0")
                    .build()
                chain.proceed(request)
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .components {
                // Decode images from seekable, fixed-length sources (File / Resource / Content)
                // so Android's native HeifDecoderImpl never fails with "getSize: not supported!".
                add(SeekableImageDecoder.Factory(this@CineBoxApplication))
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(100L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }
}

private class SeekableImageDecoder(
    private val context: Context,
    private val result: SourceResult,
    private val options: Options,
    private val parallelismLock: Semaphore,
) : Decoder {

    override suspend fun decode(): DecodeResult = parallelismLock.withPermit {
        result.source.use { imageSource ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeWithImageDecoder(imageSource)
            } else {
                decodeWithBitmapFactory(imageSource)
            }
        }
    }

    private fun decodeWithImageDecoder(imageSource: coil.decode.ImageSource): DecodeResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return decodeWithBitmapFactory(imageSource)
        }
        val source = when (val metadata = imageSource.metadata) {
            is ResourceMetadata -> if (metadata.packageName == context.packageName) {
                ImageDecoder.createSource(context.resources, metadata.resId)
            } else {
                val file = imageSource.file().toFile()
                ensureSupportedFileFormat(file)
                ImageDecoder.createSource(file)
            }
            is ContentMetadata -> ImageDecoder.createSource(context.contentResolver, metadata.uri)
            is AssetMetadata -> ImageDecoder.createSource(context.assets, metadata.filePath)
            else -> {
                val file = imageSource.file().toFile()
                ensureSupportedFileFormat(file)
                ImageDecoder.createSource(file)
            }
        }

        var isSampled = false
        val bitmap = try {
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val srcWidth = info.size.width
                val srcHeight = info.size.height
                if (srcWidth > 0 && srcHeight > 0 && !options.size.isOriginal) {
                    val dstWidth = options.size.width.pxOrElse { srcWidth }
                    val dstHeight = options.size.height.pxOrElse { srcHeight }
                    val multiplier = DecodeUtils.computeSizeMultiplier(
                        srcWidth = srcWidth,
                        srcHeight = srcHeight,
                        dstWidth = dstWidth,
                        dstHeight = dstHeight,
                        scale = options.scale,
                    )
                    val targetScale = if (options.allowInexactSize) multiplier.coerceAtMost(1.0) else multiplier
                    val targetWidth = (srcWidth * targetScale).roundToInt().coerceAtLeast(1)
                    val targetHeight = (srcHeight * targetScale).roundToInt().coerceAtLeast(1)
                    if (targetWidth != srcWidth || targetHeight != srcHeight) {
                        decoder.setTargetSize(targetWidth, targetHeight)
                        isSampled = targetScale < 1.0
                    }
                }
                decoder.allocator = if (options.config == Bitmap.Config.HARDWARE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ImageDecoder.ALLOCATOR_HARDWARE
                } else {
                    ImageDecoder.ALLOCATOR_SOFTWARE
                }
                decoder.isUnpremultipliedRequired = !options.premultipliedAlpha
                decoder.memorySizePolicy = if (options.allowRgb565) {
                    ImageDecoder.MEMORY_POLICY_LOW_RAM
                } else {
                    ImageDecoder.MEMORY_POLICY_DEFAULT
                }
                options.colorSpace?.let { decoder.setTargetColorSpace(it) }
            }
        } catch (e: IOException) {
            throw e
        } catch (e: RuntimeException) {
            throw IOException("Image decode failed.", e)
        }

        return DecodeResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = isSampled,
        )
    }

    private fun ensureSupportedFileFormat(file: java.io.File) {
        if (!file.exists() || file.length() < 12L) {
            throw IOException("Empty or truncated image file.")
        }
        val header = ByteArray(12)
        val read = file.inputStream().use { it.read(header) }
        if (read < 12) {
            throw IOException("Incomplete image header.")
        }
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF
        val isJpeg = b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF
        val isPng = b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47
        val isGif = b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38
        val isBmp = b0 == 0x42 && b1 == 0x4D
        val isWebp = b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
            header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
        if (!isJpeg && !isPng && !isWebp && !isGif && !isBmp) {
            // Skip HEIF/AVIF/corrupt containers cleanly so HeifDecoderImpl never fails with nullptr videoFrame
            throw IOException("Unsupported raster container.")
        }
    }

    private fun decodeWithBitmapFactory(imageSource: coil.decode.ImageSource): DecodeResult {
        val filePath = imageSource.file().toFile().absolutePath
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        val srcWidth = bounds.outWidth
        val srcHeight = bounds.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) {
            throw IOException("Unable to decode image bounds.")
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inPreferredConfig = if (options.config == Bitmap.Config.HARDWARE) {
                Bitmap.Config.ARGB_8888
            } else {
                options.config
            }
            inPremultiplied = options.premultipliedAlpha
            if (!options.size.isOriginal) {
                val dstWidth = options.size.width.pxOrElse { srcWidth }
                val dstHeight = options.size.height.pxOrElse { srcHeight }
                inSampleSize = DecodeUtils.calculateInSampleSize(
                    srcWidth = srcWidth,
                    srcHeight = srcHeight,
                    dstWidth = dstWidth,
                    dstHeight = dstHeight,
                    scale = options.scale,
                )
            }
        }

        val bitmap = BitmapFactory.decodeFile(filePath, decodeOptions)
            ?: throw IOException("BitmapFactory returned null for seekable file.")
        return DecodeResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = decodeOptions.inSampleSize > 1,
        )
    }

    class Factory(
        private val context: Context,
        maxParallelism: Int = 4,
    ) : Decoder.Factory {
        private val parallelismLock = Semaphore(maxParallelism)

        override fun create(
            result: SourceResult,
            options: Options,
            imageLoader: ImageLoader,
        ): Decoder? {
            if (result.mimeType?.startsWith("image/svg", ignoreCase = true) == true) {
                return null
            }
            return SeekableImageDecoder(
                context = context.applicationContext,
                result = result,
                options = options,
                parallelismLock = parallelismLock,
            )
        }
    }
}
