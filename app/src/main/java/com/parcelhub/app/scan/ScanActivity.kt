package com.parcelhub.app.scan

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.parcelhub.app.R
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.sheet.SheetKit
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 扫一扫：用系统相机 API 预览 + 离线条码识别（ML Kit bundled）。
 * 识别出条码后把内容作为结果返回给 [MainActivity]；取消返回 RESULT_CANCELED。
 * 需要 CAMERA 权限，只在用户主动打开本页时才申请。
 */
class ScanActivity : Activity(), TextureView.SurfaceTextureListener {

    private val scanner: BarcodeScanner by lazy {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build()
        )
    }
    private var camera: Camera? = null
    private var texture: TextureView? = null
    private var previewSize: Camera.Size? = null
    private val busy = AtomicBoolean(false)
    private val done = AtomicBoolean(false)
    private var palette: Palette? = null
    private var hint: android.widget.TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applyTheme(this)
        palette = Palette.of(this)
        Ui.setupWindow(this, true)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        ThemeManager.setLightBars(window, false)

        if (checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            finish()
            return
        }

        val root = FrameLayout(this)
        root.setBackgroundColor(0xff0b0d12.toInt())

        val tv = TextureView(this)
        tv.surfaceTextureListener = this
        root.addView(tv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        texture = tv

        // 顶部：关闭按钮 + 标题
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
        val close = Ui.iconButton(this, palette!!, R.drawable.ic_chevron_down, 26f, Color.WHITE) { finish() }
        close.rotation = 90f
        top.addView(close)
        val title = Ui.tv(this, getString(R.string.scan_title), 18f, Color.WHITE, bold = true)
        top.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also { it.leftMargin = dp(6f) })
        root.addView(top, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))

        // 中间取景框：四角白色折角 + 扫描线
        val frame = ScanFrameView(this)
        val size = dp(250f)
        root.addView(frame, FrameLayout.LayoutParams(size, size, Gravity.CENTER))

        hint = Ui.tv(this, getString(R.string.scan_hint), 14f, 0xffe6e8ec.toInt())
        hint?.gravity = Gravity.CENTER
        root.addView(hint, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER).also { it.topMargin = dp(320f) })

        setContentView(root)
        top.setOnApplyWindowInsetsListener { v, insets ->
            val t: Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) insets.getInsets(android.view.WindowInsets.Type.systemBars()).top else { @Suppress("DEPRECATION") insets.systemWindowInsetTop }
            v.setPadding(v.paddingLeft, v.paddingTop + t, v.paddingRight, v.paddingBottom)
            insets
        }
        top.requestApplyInsets()
    }

    override fun onResume() {
        super.onResume()
        // 相机在 SurfaceTexture 可用后再打开
    }

    override fun onPause() {
        releaseCamera()
        super.onPause()
    }

    override fun onDestroy() {
        releaseCamera()
        runCatching { scanner.close() }
        super.onDestroy()
    }

    private fun releaseCamera() {
        runCatching { camera?.setPreviewCallback(null) }
        runCatching { camera?.stopPreview() }
        runCatching { camera?.release() }
        camera = null
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        openCamera(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}

    @Suppress("DEPRECATION")
    private fun openCamera(surface: SurfaceTexture, viewW: Int, viewH: Int) {
        try {
            val cam = Camera.open() ?: return
            camera = cam
            val info = cam.parameters
            val sizes = info.supportedPreviewSizes
            // 选择接近 1280x720、比例接近预览视图的尺寸
            val target = sizes.minByOrNull { kotlin.math.abs(it.width.toFloat() / it.height - 16f / 9f) + kotlin.math.abs(it.height - 720) / 200f } ?: sizes.first()
            previewSize = target
            info.setPreviewSize(target.width, target.height)
            info.focusMode = if (info.supportedFocusModes?.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE) == true) {
                Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            } else Camera.Parameters.FOCUS_MODE_AUTO
            cam.setParameters(info)
            cam.setDisplayOrientation(90)
            cam.setPreviewTexture(surface)
            cam.setPreviewCallback { data, _ ->
                if (data == null || busy.get() || done.get()) return@setPreviewCallback
                val sz = previewSize ?: return@setPreviewCallback
                if (busy.compareAndSet(false, true)) {
                    analyze(data, sz.width, sz.height)
                }
            }
            cam.startPreview()
        } catch (_: Exception) {
            hint?.text = getString(R.string.scan_camera_failed)
        }
    }

    /** 把 NV21 预览帧转成 Bitmap 交给 ML Kit 识别。 */
    private fun analyze(nv21: ByteArray, width: Int, height: Int) {
        try {
            val yuv = android.graphics.YuvImage(nv21, android.graphics.ImageFormat.NV21, width, height, null)
            val out = ByteArrayOutputStream()
            yuv.compressToJpeg(android.graphics.Rect(0, 0, width, height), 70, out)
            val bytes = out.toByteArray()
            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: run {
                busy.set(false); return
            }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, android.graphics.Matrix().apply { postRotate(90f) }, false)
            val image = InputImage.fromBitmap(rotated, 0)
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val value = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                    if (value != null && done.compareAndSet(false, true)) {
                        deliver(value)
                    }
                    busy.set(false)
                }
                .addOnFailureListener { busy.set(false) }
        } catch (_: Exception) {
            busy.set(false)
        }
    }

    private fun deliver(value: String) {
        runOnUiThread {
            setResult(RESULT_OK, Intent().putExtra(EXTRA_SCAN_VALUE, value))
            finish()
        }
    }

    override fun onBackPressed() {
        setResult(RESULT_CANCELED)
        super.onBackPressed()
    }

    /** 取景框：四个圆角折角 + 水平扫描线。 */
    private class ScanFrameView(ctx: android.content.Context) : View(ctx) {
        private val corner = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; style = android.graphics.Paint.Style.STROKE; strokeCap = android.graphics.Paint.Cap.ROUND
        }
        private val line = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xfffbb565.toInt(); style = android.graphics.Paint.Style.FILL
        }
        override fun onDraw(canvas: android.graphics.Canvas) {
            val d = resources.displayMetrics.density
            val w = width.toFloat(); val h = height.toFloat()
            corner.strokeWidth = 4f * d
            val len = 30f * d
            val r = 22f * d
            // 左上
            corner.pathEffect = null
            val p = android.graphics.Path()
            p.moveTo(0f, len); p.lineTo(0f, r); p.quadTo(0f, 0f, r, 0f); p.lineTo(len, 0f)
            p.moveTo(w - len, 0f); p.lineTo(w - r, 0f); p.quadTo(w, 0f, w, r); p.lineTo(w, len)
            p.moveTo(w, h - len); p.lineTo(w, h - r); p.quadTo(w, h, w - r, h); p.lineTo(w - len, h)
            p.moveTo(len, h); p.lineTo(r, h); p.quadTo(0f, h, 0f, h - r); p.lineTo(0f, h - len)
            canvas.drawPath(p, corner)
            // 扫描线（1.5 秒来回一次）
            val t = (android.os.SystemClock.uptimeMillis() % 3000L) / 3000f
            val f = if (t < 0.5f) t * 2f else (1f - t) * 2f
            val y = (h * f).coerceIn(4f * d, h - 4f * d)
            canvas.drawRoundRect(10f * d, y - 1.2f * d, w - 10f * d, y + 1.2f * d, 1.2f * d, 1.2f * d, line)
            postInvalidateOnAnimation()
        }
    }

    companion object {
        const val EXTRA_SCAN_VALUE = "scan_value"

        /** 没有相机权限时的说明弹窗：解释用途后去申请，或引导到系统设置。 */
        fun showPermissionDialog(activity: Activity, requestCode: Int, onGranted: () -> Unit) {
            val pal = Palette.of(activity)
            val sheet = SheetKit.confirm(
                activity, pal,
                activity.getString(R.string.scan_permission_title),
                activity.getString(R.string.scan_permission_msg),
                activity.getString(R.string.scan_permission_grant),
                pal.accent
            ) {
                activity.requestPermissions(arrayOf(android.Manifest.permission.CAMERA), requestCode)
            }
        }
    }
}
