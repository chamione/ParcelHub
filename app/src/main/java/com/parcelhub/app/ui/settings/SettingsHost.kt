package com.parcelhub.app.ui.settings

/**
 * 设置页与宿主 [SettingsActivity] 之间的接口：页面里凡是需要「离开页面」的动作（关设置页、扫码、打开文字识别、
 * 申请通知权限、重建页面适配新主题）都通过它交还给 Activity，页面本身不直接碰导航与 Activity 生命周期。
 */
interface SettingsHost {
    /** 关掉设置页回到主界面。[openTextRecognize] 为 true 时主界面回来后直接打开文字识别页。 */
    fun close(openTextRecognize: Boolean = false)
    /** 申请通知权限（Android 13+，开启提醒时调用）。 */
    fun requestNotificationPermission()
    /** 外观 / 取件码风格等改变：通知主界面重建。 */
    fun onAppearanceChanged()
    /** 数据被清空 / 修改：通知主界面刷新。 */
    fun onDataCleared()
    /** 扫一扫：相机权限已就绪时启动扫码页（结果由 Activity 回传给主界面），返回 false 表示正在申请权限。 */
    fun startScan(): Boolean
    /** 打开系统无障碍设置页（开启 / 关闭控制中心「截屏识别」服务）。 */
    fun openAccessibilitySettings()
    /** 读取控制中心「截屏识别」服务当前是否已连接。 */
    fun isCaptureServiceEnabled(): Boolean
}
