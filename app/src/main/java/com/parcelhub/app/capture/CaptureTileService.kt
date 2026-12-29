package com.parcelhub.app.capture

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.parcelhub.app.R

/**
 * 控制中心（快捷设置）磁贴「截屏识别」：点一下截取当前屏幕并离线识别取件信息，不保存图片到相册。
 * 磁贴本身不做任何切换状态，只是一个触发按钮；首次使用需要在设置页开启无障碍服务。
 */
class CaptureTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, CaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        runCatching {
            tile.label = getString(R.string.tile_capture_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = getString(if (ScreenshotAccessibilityService.isEnabled()) R.string.tile_capture_sub_ready else R.string.tile_capture_sub_disabled)
            }
            tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_capture)
            tile.state = Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }
}
