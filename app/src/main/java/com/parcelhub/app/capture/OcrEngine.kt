package com.parcelhub.app.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions

/**
 * 端侧文字识别：ML Kit 中文识别（模型随 APK 打包，离线运行）。
 * 只做「图片 → 多行文字」的转换，取件码解析交给纯 Kotlin 的 [CaptureParser]。
 */
object OcrEngine {

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    /** 在后台线程识别，回调在主线程；失败时 text 为 null。 */
    fun recognize(bitmap: Bitmap, onDone: (String?) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val lines = ArrayList<String>()
                for (block in result.textBlocks) {
                    for (line in block.lines) {
                        val t = line.text.trim()
                        if (t.isNotEmpty()) lines.add(t)
                    }
                }
                onDone(lines.joinToString("\n"))
            }
            .addOnFailureListener { onDone(null) }
    }

    /** 把 Bitmap 缩放到长边不超过 [maxDim]，避免超大截图占用内存。 */
    fun scaleDown(src: Bitmap, maxDim: Int = 2200): Bitmap {
        val w = src.width
        val h = src.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return src
        val ratio = maxDim.toFloat() / longest
        val out = Bitmap.createScaledBitmap(src, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
        if (out !== src) src.recycle()
        return out
    }

    /** 从 Uri 解码图片并按需降采样，返回可识别的 Bitmap；失败返回 null。 */
    fun decodeBitmap(context: Context, uri: Uri, maxDim: Int = 2200): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return null
            var sample = 1
            while (longest / sample > maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            scaleDown(bmp, maxDim)
        } catch (_: Exception) {
            null
        }
    }
}
