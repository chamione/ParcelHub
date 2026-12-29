package com.parcelhub.app.capture

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.parcelhub.app.data.Prefs

/**
 * 截屏识别：从系统媒体库找到「最近一张截图」，交给端侧 OCR 与 [CaptureParser]。
 * 只读取本机截图，不联网、不上传。
 */
object ScreenshotWatcher {

    private const val KEY_LAST_ID = "last_screenshot_id"

    data class Shot(val uri: Uri, val id: Long, val addedSec: Long, val name: String)

    fun hasPermission(context: Context): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return context.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
    }

    /** 所需的读取权限名（用于申请）。 */
    fun readPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_IMAGES
        else Manifest.permission.READ_EXTERNAL_STORAGE

    /** 查询最近一张截图（路径或名称里带 screenshot / 截屏 / 截图）。[afterId] 之后的才算新图。 */
    fun latestScreenshot(context: Context, afterId: Long = -1L): Shot? {
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DISPLAY_NAME,
        )
        val selection = if (afterId >= 0) "${MediaStore.Images.Media._ID} > ?" else null
        val args = if (afterId >= 0) arrayOf(afterId.toString()) else null
        val sort = "${MediaStore.Images.Media._ID} DESC"
        var result: Shot? = null
        try {
            context.contentResolver.query(uri, projection, selection, args, sort)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                var scanned = 0
                while (c.moveToNext() && scanned < 60) {
                    scanned++
                    val name = c.getString(nameCol) ?: ""
                    val lower = name.lowercase()
                    val isShot = lower.contains("screenshot") || lower.contains("screen_shot") || name.contains("截屏") || name.contains("截图") || lower.contains("screencap")
                    if (isShot) {
                        val id = c.getLong(idCol)
                        result = Shot(android.content.ContentUris.withAppendedId(uri, id), id, c.getLong(dateCol), name)
                        break
                    }
                }
            }
        } catch (_: Exception) {
            return null
        }
        return result
    }

    fun lastHandledId(context: Context): Long = Prefs.sp(context).getLong(KEY_LAST_ID, -1L)

    fun markHandled(context: Context, id: Long) {
        Prefs.sp(context).edit().putLong(KEY_LAST_ID, id).apply()
    }
}
