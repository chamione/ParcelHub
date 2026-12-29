package com.parcelhub.app

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.parcelhub.app.capture.OcrEngine
import com.parcelhub.app.capture.ScreenshotWatcher
import com.parcelhub.app.data.Parcel
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.parser.Platforms
import com.parcelhub.app.parser.SmsParser
import com.parcelhub.app.scan.ScanActivity
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.theme.ThemeManager
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.emptyState
import com.parcelhub.app.ui.home.FloatingNav
import com.parcelhub.app.ui.home.HomeEntriesView
import com.parcelhub.app.ui.home.ParcelCard
import com.parcelhub.app.ui.home.QrMenu
import com.parcelhub.app.ui.home.SwipeCard
import com.parcelhub.app.ui.home.SwipeDirection
import com.parcelhub.app.ui.home.UndoBar
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.settings.SettingsActivity
import com.parcelhub.app.ui.settings.SettingsPage
import com.parcelhub.app.ui.settings.toast
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.sheet.AddMenuSheet
import com.parcelhub.app.ui.sheet.BottomSheet
import com.parcelhub.app.ui.sheet.EditSheet
import com.parcelhub.app.ui.sheet.OcrResultSheet
import com.parcelhub.app.ui.sheet.SheetKit
import com.parcelhub.app.ui.sheet.SmsRecognizeSheet
import com.parcelhub.app.ui.stats.ChartColors
import com.parcelhub.app.ui.stats.StatsView

/**
 * 唯一的主界面：待取 / 已取 / 统计 三个标签在同一个 Activity 内切换（底部悬浮胶囊导航）。
 *
 * - 顶部大标题「待取（N）」，右上角两个图标：二维码（身份码菜单）、扫一扫
 * - 过滤标签：全部 / 取件 / 取餐
 * - 中间是可滚动的取件卡片列表，底部是悬浮导航；列表页右下角还有悬浮的「+ 添加」按钮
 * - 设置不在底部导航里：它在「统计」页右上角的齿轮图标里，点开进入独立的设置页（[SettingsActivity]）
 */
class MainActivity : Activity() {

    private lateinit var pal: Palette
    private var tab = TAB_PENDING
    private var filter: CaptureParser.Type? = null

    private lateinit var rootFrame: FrameLayout
    private lateinit var scroll: ScrollView
    private lateinit var content: LinearLayout
    private var topBar: LinearLayout? = null
    private var topScrim: LinearLayout? = null
    private var topBarExtraTop = 10
    private var nav: FloatingNav? = null
    private var navLp: FrameLayout.LayoutParams? = null
    private var fab: LinearLayout? = null
    private var fabLp: FrameLayout.LayoutParams? = null
    private var fabH = 0
    // 滑动后的撤回浮窗：只在屏幕上停 3 秒，token 防止旧计时器关掉新浮窗
    private var undoBar: UndoBar? = null
    private var undoLp: FrameLayout.LayoutParams? = null
    private var undoToken = 0
    private val undoHide = Runnable { dismissUndo(undoToken, restoreFab = true) }
    private var padLeft = 0
    private var padRight = 0
    private var insetsBottom = 0

    // 待取 / 已取
    private val cardViews = HashMap<Long, ParcelCard>()
    private val swipeViews = HashMap<Long, SwipeCard>()
    // 列表：按时间排序（true 最新在前）与来源筛选（null 全部 / Platforms.OTHER 其他 / 具体平台名）
    private var sortNewestFirst = true
    private var sourceFilter: String? = null
    private var chipScrollX = 0
    // 多选模式
    private var selectionMode = false
    private val selectedIds = LinkedHashSet<Long>()
    private var selectAllView: TextView? = null
    private var batchBar: LinearLayout? = null
    private var batchBarLp: FrameLayout.LayoutParams? = null
    private var selectCountView: TextView? = null


    // 统计
    private var statsRange = 0 // 0 近 7 天 / 1 近 30 天 / 2 全部

    // 识别中的弹窗
    private var loading: android.app.Dialog? = null

    companion object {
        const val TAB_PENDING = 0
        const val TAB_PICKED = 1
        const val TAB_STATS = 2

        private const val REQ_PICK_IMAGE = 101
        private const val REQ_CAPTURE_PERMISSION = 102
        private const val REQ_SCAN = 103
        /** 滑动 / 删除后的撤回浮窗在屏幕上停留的时长。 */
        private const val UNDO_SHOW_MS = 3000L
        /** 从控制中心截屏识别弹层里点「手动输入」/ 编辑时带过来：打开主界面并弹出添加取件码弹层。 */
        const val EXTRA_OPEN_MANUAL = "open_manual"
        const val EXTRA_OPEN_MANUAL_CODE = "open_manual_code"
        const val EXTRA_OPEN_MANUAL_EDIT_ID = "open_manual_edit_id"
        private const val STATE_TAB = "state_tab"
        private const val STATE_STATS_RANGE = "state_stats_range"
        private const val STATE_FILTER = "state_filter"
        private const val STATE_SOURCE = "state_source"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyTheme(this)
        super.onCreate(savedInstanceState)
        pal = Palette.of(this)
        Ui.setupWindow(this, pal.dark)

        rootFrame = FrameLayout(this)
        scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        scroll.clipToPadding = false
        content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        scroll.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        rootFrame.addView(scroll, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(rootFrame)

        rootFrame.setOnApplyWindowInsetsListener { _, insets ->
            val l: Int
            val t: Int
            val r: Int
            val b: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.ime())
                l = bars.left; t = bars.top; r = bars.right; b = bars.bottom
            } else {
                @Suppress("DEPRECATION")
                l = insets.systemWindowInsetLeft
                @Suppress("DEPRECATION")
                t = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                r = insets.systemWindowInsetRight
                @Suppress("DEPRECATION")
                b = insets.systemWindowInsetBottom
            }
            padLeft = l
            padRight = r
            insetsBottom = b
            applyInsets(l, r)
            insets
        }
        rootFrame.requestApplyInsets()

        restoreState(savedInstanceState)
        renderTab(tab)
        maybeOfferScreenshot()
        handleOpenManual(intent)
    }

    /** 从设置页改了外观后主界面会 recreate()：把当前所在的标签页、统计时间范围与筛选条件带过去，不把用户丢回待取页。 */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, tab)
        outState.putInt(STATE_STATS_RANGE, statsRange)
        outState.putInt(STATE_FILTER, filter?.ordinal ?: -1)
        outState.putString(STATE_SOURCE, sourceFilter)
    }

    private fun restoreState(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) return
        tab = savedInstanceState.getInt(STATE_TAB, TAB_PENDING).coerceIn(TAB_PENDING, TAB_STATS)
        statsRange = savedInstanceState.getInt(STATE_STATS_RANGE, 0).coerceIn(0, 2)
        val ord = savedInstanceState.getInt(STATE_FILTER, -1)
        filter = CaptureParser.Type.values().getOrNull(ord)
        sourceFilter = savedInstanceState.getString(STATE_SOURCE)
    }

    /** 把状态栏 / 导航栏 / 输入法的内边距应用到底部的导航胶囊与内容区。 */
    private fun applyInsets(left: Int, right: Int) {
        // 顶部标题栏放在 ScrollView 之外，直接按状态栏高度留白：首帧就不会和状态栏重叠，滚动时也固定在顶部
        topBar?.let { bar ->
            bar.setPadding(bar.paddingLeft, insetsSafeTop() + dp(topBarExtraTop.toFloat()), bar.paddingRight, bar.paddingBottom)
        }
        topScrim?.let { cover ->
            val lp = cover.layoutParams
            lp.height = insetsSafeTop() + dp(54f) + dp(18f)
            cover.layoutParams = lp
            val solidLp = cover.getChildAt(0).layoutParams
            solidLp.height = insetsSafeTop() + dp(54f)
            cover.getChildAt(0).layoutParams = solidLp
        }
        val navLp = this.navLp
        if (navLp != null) {
            navLp.leftMargin = dp(20f) + left
            navLp.rightMargin = dp(20f) + right
            navLp.bottomMargin = dp(14f) + insetsBottom
            nav?.layoutParams = navLp
        }
        // 右下角悬浮「+ 添加」：停在底部导航胶囊的上方、右侧，不挡导航也不挡内容
        val fabLp = this.fabLp
        if (fabLp != null) {
            fabLp.rightMargin = dp(22f) + right
            fabLp.bottomMargin = dp(88f) + insetsBottom
            fab?.layoutParams = fabLp
        }
        // 多选模式底部批量操作栏：和悬浮加号同一高度，左右留白
        val batchLp = this.batchBarLp
        if (batchLp != null) {
            batchLp.leftMargin = dp(20f) + left
            batchLp.rightMargin = dp(20f) + right
            batchLp.bottomMargin = dp(88f) + insetsBottom
            batchBar?.layoutParams = batchLp
        }
        // 撤回浮窗：停在底部导航上方，左右各 20dp（浮窗出现时加号会让位，两者不会同屏重叠）
        val uLp = this.undoLp
        if (uLp != null) {
            uLp.leftMargin = dp(20f) + left
            uLp.rightMargin = dp(20f) + right
            uLp.bottomMargin = dp(80f) + insetsBottom
            undoBar?.layoutParams = uLp
        }
        // 标题栏已经直接吃掉了状态栏 + 自身高度，列表从标题栏下沿开始
        scroll.setPadding(left, insetsSafeTop() + dp(54f), right, 0)
        // 内容底部留出导航胶囊 + 悬浮加号的空间
        content.setPadding(0, 0, 0, insetsBottom + dp(176f))
    }

    /** 状态栏（刘海）高度。窗口还没收到 insets 时（首帧）也能立刻拿到正确的值。 */
    private fun insetsSafeTop(): Int {
        val root = rootFrame
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && root != null) {
            val top = root.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.statusBars() or android.view.WindowInsets.Type.displayCutout())?.top
            if (top != null) return top
        }
        val res = resources
        val id = res.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) res.getDimensionPixelSize(id) else dp(24f)
    }

    override fun onResume() {
        super.onResume()
        // 从设置页返回：外观 / 取件码风格 / 数据有变动时重建整页，让新主题与列表立即生效
        if (MainActivityHooks.pendingAppearanceRebuild) {
            MainActivityHooks.pendingAppearanceRebuild = false
            recreate()
            return
        }
        // 在设置里扫码 / 点了文字识别：设置页关闭后把结果交还给主界面
        val scan = MainActivityHooks.pendingScanResult
        if (!scan.isNullOrBlank()) {
            MainActivityHooks.pendingScanResult = null
            if (tab != TAB_PENDING) renderTab(TAB_PENDING)
            handleScanValue(scan)
            return
        }
        if (MainActivityHooks.pendingOpenTextRecognize) {
            MainActivityHooks.pendingOpenTextRecognize = false
            if (tab != TAB_PENDING) renderTab(TAB_PENDING)
            SmsRecognizeSheet.show(this, pal) { renderTab(tab) }
            return
        }
        maybeOfferScreenshot()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        maybeOfferScreenshot()
        handleOpenManual(intent)
    }

    override fun onDestroy() {
        undoToken++
        window.decorView.removeCallbacks(undoHide)
        undoBar = null
        undoLp = null
        super.onDestroy()
    }

    /** 控制中心截屏识别弹层 →「手动输入 / 编辑」：切到待取并直接弹出添加 / 编辑弹层。 */
    private fun handleOpenManual(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_MANUAL, false) != true) return
        intent.removeExtra(EXTRA_OPEN_MANUAL)
        val presetCode = intent.getStringExtra(EXTRA_OPEN_MANUAL_CODE).orEmpty()
        val editId = intent.getLongExtra(EXTRA_OPEN_MANUAL_EDIT_ID, 0L)
        if (tab != TAB_PENDING) renderTab(TAB_PENDING)
        if (editId > 0L) {
            val existing = ParcelStore.load(this).firstOrNull { it.id == editId }
            if (existing != null) {
                EditSheet.show(this, pal, existing) { renderTab(tab) }
                return
            }
        }
        EditSheet.show(this, pal, null, presetCode = presetCode) { renderTab(tab) }
    }

    // ======================= 页面骨架 =======================

    private fun renderTab(newTab: Int) {
        val tabSwitch = tab != newTab
        if (tabSwitch) {
            // 切换标签页时退出多选；滑动留下的撤回浮窗还停在屏幕上（切换标签页不打断它）
            selectionMode = false
            selectedIds.clear()
        }
        tab = newTab
        cardViews.clear()
        swipeViews.clear()
        // 进入多选时收起撤回浮窗：它和批量操作栏在同一位置，会互相遮挡
        if (selectionMode) dismissUndo(undoToken, restoreFab = false)
        topBar?.let { runCatching { rootFrame.removeView(it) } }
        topBar = null
        topScrim?.let { runCatching { rootFrame.removeView(it) } }
        topScrim = null
        fab?.let { runCatching { rootFrame.removeView(it) } }
        fab = null
        fabLp = null
        batchBar?.let { runCatching { rootFrame.removeView(it) } }
        batchBar = null
        batchBarLp = null
        selectAllView = null
        selectCountView = null
        content.removeAllViews()
        scroll.scrollTo(0, 0)

        when (tab) {
            TAB_PENDING -> renderList(taken = false)
            TAB_PICKED -> renderList(taken = true)
            TAB_STATS -> renderStats()
        }

        // 标题栏（待取/已取/统计）固定在顶部、不随内容滚动
        installTopBar()

        // 右下角悬浮「+ 添加」：只在待取 / 已取列表页出现，层级在底部导航之上（多选模式下不显示）
        if ((tab == TAB_PENDING || tab == TAB_PICKED) && !selectionMode) {
            val f = buildAddFab()
            val flp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
            rootFrame.addView(f, flp)
            fab = f
            fabLp = flp
        }

        // 悬浮导航：三个标签页共用（待取 / 已取 / 统计）；设置入口在统计页右上角的齿轮图标
        val existing = nav
        if (existing == null) {
            val n = FloatingNav(this, pal) { idx -> renderTab(idx) }
            val nlp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            rootFrame.addView(n, nlp)
            nav = n
            navLp = nlp
        }
        nav?.select(tab)
        // 已取页不加「+ 添加」；有撤回浮窗在屏幕上时加号也让位（浮窗和它在同一带）
        fab?.visibility = if (tab == TAB_PICKED || undoBar != null) View.INVISIBLE else View.VISIBLE
        applyInsets(0, 0)
    }

    // ======================= 卡片滑动与撤回浮窗 =======================

    /** 只刷新数据、不改变标签页 / 筛选条件时的重建：保留列表滚动位置，滑走的卡片不会把页面拉回顶部。 */
    private fun rerenderKeepScroll() {
        val y = scroll.scrollY
        renderTab(tab)
        scroll.post { scroll.scrollTo(0, y) }
    }

    /** 滑动松手：右滑 = 标记已取，左滑 = 删除；两种操作都会在底部弹出 3 秒的撤回浮窗。 */
    private fun onCardSwiped(p: Parcel, dir: SwipeDirection) {
        if (dir == SwipeDirection.RIGHT) {
            if (p.taken) {
                // 已取页右滑：状态不会再变，直接重建列表，卡片回到原位
                rerenderKeepScroll()
                toast(getString(R.string.toast_cant_take_again))
                return
            }
            ParcelStore.setTaken(this, p.id, true)
            rerenderKeepScroll()
            showUndo(parcel = p.copy(taken = true, takenAt = System.currentTimeMillis()), deleted = false, index = -1)
        } else {
            val index = ParcelStore.delete(this, p.id)
            if (index < 0) {
                rerenderKeepScroll()
                return
            }
            rerenderKeepScroll()
            showUndo(parcel = p, deleted = true, index = index)
        }
    }

    /**
     * 在底部导航上方弹出一张 3 秒的撤回浮窗（替换掉上一张）。
     * 浮窗与「+ 添加」同为底部悬浮层，出现时先让加号让位，消失后恢复。
     * [index] 是删除前记录在存储里的下标，撤回删除时原位插回。
     */
    private fun showUndo(parcel: Parcel, deleted: Boolean, index: Int) {
        val old = undoBar
        undoBar = null
        undoLp = null
        old?.let { bar ->
            rootFrame.removeCallbacks(undoHide)
            bar.animate().translationY(dp(14f).toFloat()).alpha(0f).setDuration(120).withEndAction {
                runCatching { rootFrame.removeView(bar) }
            }.start()
        }
        undoToken++
        val token = undoToken

        val bar = UndoBar(
            this, pal, parcel, index, deleted,
            onTap = { undoBarTap(parcel, deleted, index, token) },
            onCopy = { undoCodeCopy(parcel, token) },
            onUndo = { undoAction(parcel, deleted, index, token) },
        )
        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM,
        ).also {
            it.leftMargin = dp(20f) + padLeft
            it.rightMargin = dp(20f) + padRight
            it.bottomMargin = dp(80f) + insetsBottom
        }
        // 新浮窗从下方滑入，叠在导航与加号上面
        bar.translationY = dp(14f).toFloat()
        bar.alpha = 0f
        rootFrame.addView(bar, lp)
        undoBar = bar
        undoLp = lp
        bar.animate().translationY(0f).alpha(1f).setDuration(180).start()

        // 加号让位：和浮窗同一高度，会互相遮挡
        fab?.visibility = View.INVISIBLE

        rootFrame.postDelayed(undoHide, UNDO_SHOW_MS)
    }

    /**
     * 收起浮窗并恢复加号。token 保护：只有当前这一张浮窗的计时器 / 回调才能收起它，
     * 已经换成新浮窗时旧计时器不会误关新浮窗。
     */
    private fun dismissUndo(token: Int, restoreFab: Boolean) {
        if (token != undoToken) return
        val bar = undoBar ?: return
        undoBar = null
        undoLp = null
        rootFrame.removeCallbacks(undoHide)
        bar.animate().translationY(dp(14f).toFloat()).alpha(0f).setDuration(140).withEndAction {
            runCatching { rootFrame.removeView(bar) }
        }.start()
        if (restoreFab) restoreFab()
    }

    private fun restoreFab() {
        // 待取页正常显示；已取页不提供「+ 添加」；多选时不显示
        if (tab == TAB_PENDING && !selectionMode) fab?.visibility = View.VISIBLE
    }

    /** 单击浮窗：进入编辑页；删除的记录先原位恢复（以防用户还要继续改），关闭时列表会重新渲染。 */
    private fun undoBarTap(parcel: Parcel, deleted: Boolean, index: Int, token: Int) {
        dismissUndo(token, restoreFab = true)
        if (token != undoToken) return
        if (deleted) {
            // 先把记录恢复再打开编辑：编辑保存时会按 id 原位覆盖，取消则列表也已恢复正确
            ParcelStore.restore(this, parcel, index)
            rerenderKeepScroll()
        }
        val existing = ParcelStore.load(this).firstOrNull { it.id == parcel.id }
        if (existing == null) {
            toast(getString(R.string.toast_deleted))
            rerenderKeepScroll()
            return
        }
        EditSheet.show(this, pal, existing) { rerenderKeepScroll() }
    }

    /** 双击取件码小框：复制取件码。 */
    private fun undoCodeCopy(parcel: Parcel, token: Int) {
        dismissUndo(token, restoreFab = true)
        if (token != undoToken) return
        SheetKit.copyToClipboard(this, "取件码", parcel.code)
        toast(getString(R.string.toast_copied, parcel.code))
    }

    /** 点「撤回」：已取 → 改回待取；删除 → 原位插回。 */
    private fun undoAction(parcel: Parcel, deleted: Boolean, index: Int, token: Int) {
        dismissUndo(token, restoreFab = true)
        if (token != undoToken) return
        if (deleted) {
            ParcelStore.restore(this, parcel, index)
        } else {
            ParcelStore.setTaken(this, parcel.id, false)
        }
        rerenderKeepScroll()
        toast(getString(R.string.toast_undone))
    }

    // ======================= 待取 / 已取 =======================

    /**
     * 右下角悬浮的「+ 添加」胶囊按钮（参照「添加取件码」参考截图右下角的深绿色按钮）。
     * 用 OnApplyWindowInsetsListener 自己读取底部/右侧系统栏高度，第一次布局前就摆好位置，
     * 不会先闪一下再跳上来。
     */
    private fun buildAddFab(): LinearLayout {
        val btn = LinearLayout(this)
        btn.orientation = LinearLayout.HORIZONTAL
        btn.gravity = Gravity.CENTER
        btn.isClickable = true
        btn.isFocusable = true
        val darkTheme = pal.dark
        // 「+ 添加」用胶带墨色（浅色主题墨底琥珀字，深色主题浅墨底深字），与底部导航的选中胶囊呼应
        val bg = pal.accent
        val content = if (darkTheme) 0xff17242d.toInt() else 0xfffbb565.toInt()
        btn.background = Ui.ripple(this, bg, 27f, 0x40ffffff, 1.2f, if (darkTheme) 0x33ffffff else 0x00ffffff)
        btn.elevation = dp(8f).toFloat()
        btn.minimumHeight = dp(54f)
        btn.setPadding(dp(20f), 0, dp(24f), 0)
        val plus = ImageView(this)
        plus.scaleType = ImageView.ScaleType.FIT_CENTER
        plus.setImageDrawable(Ui.tinted(this, R.drawable.ic_plus, content))
        btn.addView(plus, LinearLayout.LayoutParams(dp(20f), dp(20f)).also { it.rightMargin = dp(6f) })
        val label = Ui.tv(this, getString(R.string.fab_add), 16f, content, bold = true)
        label.letterSpacing = 0.02f
        btn.addView(label)
        btn.contentDescription = getString(R.string.cd_add)
        btn.setOnClickListener { showAddMenu() }
        btn.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val h = btn.height
            if (h > 0 && h != fabH) {
                fabH = h
                val lp = fabLp ?: return@addOnLayoutChangeListener
                lp.bottomMargin = dp(88f) + insetsBottom
                btn.layoutParams = lp
            }
        }
        btn.setOnApplyWindowInsetsListener { v, insets ->
            val (right, bottom) = fabInsets(insets)
            val lp = v.layoutParams as? FrameLayout.LayoutParams
            if (lp != null) {
                lp.rightMargin = dp(22f) + right
                lp.bottomMargin = dp(88f) + bottom
                v.layoutParams = lp
            }
            insets
        }
        return btn
    }

    /** 从窗口 insets 里取导航栏 / 输入法的右侧与底部高度，兼容 Android 10 及以下。 */
    private fun fabInsets(insets: android.view.WindowInsets): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.ime())
            b.right to b.bottom
        } else {
            @Suppress("DEPRECATION")
            insets.systemWindowInsetRight to insets.systemWindowInsetBottom
        }
    }

    private fun renderList(taken: Boolean) {
        val list = if (taken) ParcelStore.picked(this) else ParcelStore.pending(this)
        val style = ThemeManager.getCodeStyle(this)
        val customLabel = ThemeManager.getCustomLabel(this)
        val cardInfo = ThemeManager.getCardInfo(this)

        // 先按「类型标签 + 来源平台」筛出当前要显示的记录
        val filtered = list.filter { p ->
            (filter == null || p.type == filter) && (sourceFilter == null || sourceKey(p) == sourceFilter)
        }
        val total = filtered.size
        // 多选状态里只保留还在当前列表里的记录
        val visibleIds = filtered.map { it.id }.toSet()
        selectedIds.retainAll(visibleIds)

        // ---- 顶部标题行：大标题 + 选择模式切换 / 二维码（身份码菜单）/ 扫一扫 ----
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setPadding(dp(18f), 0, dp(6f), 0)
        val titleView = Ui.tv(this, if (taken) getString(R.string.title_picked, list.size) else getString(R.string.title_pending, list.size), 30f, pal.textPrimary, bold = true)
        titleView.letterSpacing = 0.0f
        header.addView(titleView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (selectionMode) {
            // 多选模式：全选 / 取消全选 + 完成
            val allSelected = total > 0 && selectedIds.size == total
            val allTv = Ui.tv(this, getString(if (allSelected) R.string.select_none else R.string.select_all), 14.5f, pal.textPrimary, bold = true)
            allTv.setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            allTv.isClickable = true
            allTv.setOnClickListener {
                if (selectedIds.size == visibleIds.size) selectedIds.clear() else selectedIds.addAll(visibleIds)
                renderTab(tab)
            }
            header.addView(allTv)
            selectAllView = allTv
            val done = Ui.tv(this, getString(R.string.select_done), 14.5f, Ui.onColor(pal.accent), bold = true)
            done.gravity = Gravity.CENTER
            done.background = Ui.ripple(this, pal.accent, 16f, 0x33ffffff)
            done.setPadding(dp(16f), 0, dp(16f), 0)
            done.isClickable = true
            done.setOnClickListener { exitSelection() }
            header.addView(done, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36f)).also { it.leftMargin = dp(4f) })
        } else {
            val qrButton = Ui.iconButton(this, pal, R.drawable.ic_qr, 25f, pal.textPrimary) { btn -> QrMenu.show(this, btn, pal) }
            header.addView(qrButton)
            header.addView(Ui.iconButton(this, pal, R.drawable.ic_scan, 26f, pal.textPrimary) { openScan() })
        }
        topBar = header
        topBarExtraTop = 10

        // ---- 过滤标签行：全部 / 取件 / 取餐 ----
        val tabsRow = LinearLayout(this)
        tabsRow.orientation = LinearLayout.HORIZONTAL
        tabsRow.gravity = Gravity.CENTER_VERTICAL
        tabsRow.setPadding(dp(22f), 0, dp(22f), 0)
        val labels: List<CaptureParser.Type?> = listOf(null, CaptureParser.Type.PICKUP, CaptureParser.Type.FOOD)
        val texts = listOf(getString(R.string.filter_all), getString(R.string.tag_pickup), getString(R.string.tag_food))
        for (i in labels.indices) {
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER_HORIZONTAL
            col.isClickable = true
            col.setPadding(dp(4f), dp(8f), dp(4f), dp(6f))
            val t = Ui.tv(this, texts[i], 16f, if (labels[i] == filter) pal.textPrimary else pal.textSecondary, bold = labels[i] == filter)
            t.gravity = Gravity.CENTER
            col.addView(t)
            val underline = View(this)
            underline.background = Ui.rounded(this, pal.textPrimary, 1.5f)
            underline.visibility = if (labels[i] == filter) View.VISIBLE else View.INVISIBLE
            col.addView(underline, LinearLayout.LayoutParams(dp(34f), dp(3f)).also { it.topMargin = dp(6f) })
            col.setOnClickListener {
                if (filter != labels[i]) {
                    filter = labels[i]
                    renderTab(tab)
                }
            }
            tabsRow.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        content.addView(tabsRow, matchWidth().also { it.topMargin = dp(4f) })

        // ---- 筛选栏（参照参考截图）：左侧横向滚动的「按时间 ↑↓」+ 来源平台胶囊，右侧固定方框多选按钮 ----
        val filterBar = LinearLayout(this)
        filterBar.orientation = LinearLayout.HORIZONTAL
        filterBar.gravity = Gravity.CENTER_VERTICAL
        filterBar.setPadding(dp(22f), dp(6f), dp(10f), dp(4f))
        val chipScroll = android.widget.HorizontalScrollView(this)
        chipScroll.isHorizontalScrollBarEnabled = false
        chipScroll.overScrollMode = View.OVER_SCROLL_NEVER
        chipScroll.clipToPadding = false
        val chips = LinearLayout(this)
        chips.orientation = LinearLayout.HORIZONTAL
        chips.gravity = Gravity.CENTER_VERTICAL
        chipScroll.addView(chips, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        if (chipScrollX > 0) chipScroll.post { chipScroll.scrollTo(chipScrollX, 0) }
        chipScroll.setOnScrollChangeListener { _, scrollX, _, _, _ -> chipScrollX = scrollX }

        fun chip(text: String, active: Boolean, darkActive: Boolean, onClick: () -> Unit): TextView {
            // 排序胶囊：墨色实心（深色主题浅墨实心）；来源胶囊：选中时暖白底 + 墨色细描边；未选中只描一圈纸色细线
            val fg = when {
                darkActive && pal.dark -> 0xff17242d.toInt()
                darkActive -> 0xfffbb565.toInt()
                active -> pal.textPrimary
                else -> pal.textSecondary
            }
            val t = Ui.tv(this, text, 13.5f, fg, bold = active)
            t.gravity = Gravity.CENTER
            t.setPadding(dp(13f), 0, dp(13f), 0)
            t.background = if (active) {
                if (darkActive) Ui.ripple(this, pal.accent, 17f, 0x22ffffff)
                else Ui.ripple(this, pal.card, 17f, 0x12000000, 1.2f, pal.textPrimary)
            } else {
                Ui.ripple(this, if (pal.dark) pal.card else Ui.mix(pal.page, pal.card, 0.6f), 17f, 0x12000000, 1f, pal.line)
            }
            t.isClickable = true
            t.setOnClickListener { onClick() }
            return t
        }

        // 排序胶囊：显示「按时间」+ 方向箭头；点一下在 最新在前 / 最早在前 之间切换
        val sortChip = chip("${getString(R.string.filter_sort_time)} ${if (sortNewestFirst) "↓" else "↑"}", true, true) {
            sortNewestFirst = !sortNewestFirst
            renderTab(tab)
        }
        sortChip.contentDescription = getString(R.string.filter_sort_desc_cd)
        chips.addView(sortChip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34f)))

        // 来源胶囊：当前标签页记录中出现过的平台（按固定顺序）+「其他」
        val keys = list.filter { filter == null || it.type == filter }.map { sourceKey(it) }.toSet()
        if (sourceFilter != null && sourceFilter !in keys) sourceFilter = null
        val ordered = Platforms.ORDER.filter { it in keys } + listOf(Platforms.OTHER).filter { it in keys }
        if (ordered.isNotEmpty()) {
            for (k in ordered) {
                val active = sourceFilter == k
                val c = chip(k, active, false) {
                    sourceFilter = if (sourceFilter == k) null else k
                    renderTab(tab)
                }
                // 选中的来源胶囊前面加一个小圆点（对应圆环图的颜色）
                if (active) {
                    val dot = android.graphics.drawable.GradientDrawable()
                    dot.shape = android.graphics.drawable.GradientDrawable.OVAL
                    dot.setColor(ChartColors.of(k))
                    dot.setSize(dp(8f), dp(8f))
                    c.setCompoundDrawablesWithIntrinsicBounds(dot, null, null, null)
                    c.compoundDrawablePadding = dp(6f)
                }
                chips.addView(c, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34f)).also { it.leftMargin = dp(8f) })
            }
        }
        filterBar.addView(chipScroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        // 右侧方框勾选按钮：进入 / 退出多选
        val selectBtn = ImageView(this)
        selectBtn.layoutParams = LinearLayout.LayoutParams(dp(44f), dp(44f))
        val pad = dp(9f)
        selectBtn.setPadding(pad, pad, pad, pad)
        selectBtn.scaleType = ImageView.ScaleType.FIT_CENTER
        selectBtn.setImageDrawable(Ui.tinted(this, if (selectionMode) R.drawable.ic_checkbox_checked else R.drawable.ic_checkbox, if (selectionMode) pal.accent else pal.textPrimary))
        selectBtn.background = Ui.borderless(this)
        selectBtn.contentDescription = getString(R.string.filter_select_cd)
        selectBtn.setOnClickListener {
            if (selectionMode) exitSelection() else {
                selectionMode = true
                selectedIds.clear()
                renderTab(tab)
            }
        }
        filterBar.addView(selectBtn, LinearLayout.LayoutParams(dp(44f), dp(44f)).also { it.leftMargin = dp(4f) })
        // 没有记录可多选时隐藏方框（有记录时才显示）
        selectBtn.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        content.addView(filterBar, matchWidth())

        // ---- 首页「查询快递」入口（官方 App 图标，3 列 × 2 行）；全部被隐藏时点提示卡直接进入设置的「入口与小组件」页 ----
        val entriesView = HomeEntriesView(this, pal) { SettingsActivity.launch(this, SettingsPage.ENTRIES) }
        entriesView.bind()
        content.addView(entriesView, matchWidth().also { it.topMargin = dp(14f); it.leftMargin = dp(22f); it.rightMargin = dp(22f) })

        // ---- 卡片列表：按时间排序 ----
        val sorted = if (sortNewestFirst) filtered.sortedByDescending { listTime(it) } else filtered.sortedBy { listTime(it) }
        if (sorted.isEmpty()) {
            val hasAnyInTab = list.any { filter == null || it.type == filter }
            val empty = if (hasAnyInTab) {
                emptyState(this, pal, getString(R.string.empty_filtered_title), getString(R.string.empty_filtered_sub))
            } else {
                emptyState(
                    this, pal,
                    getString(if (taken) R.string.empty_picked_title else R.string.empty_pending_title),
                    getString(if (taken) R.string.empty_picked_sub else R.string.empty_pending_sub)
                )
            }
            content.addView(empty, matchWidth().also { it.topMargin = dp(18f); it.leftMargin = dp(22f); it.rightMargin = dp(22f) })
        } else {
            for (p in sorted) {
                if (selectionMode) {
                    // 多选模式：普通卡片（不启用滑动），右侧换成方框勾选，点整张卡片或方框都切换选中
                    val card = ParcelCard(this)
                    card.bind(p, pal, style, customLabel, cardInfo)
                    card.layoutParams = matchWidth().also { it.topMargin = dp(12f); it.leftMargin = dp(22f); it.rightMargin = dp(22f) }
                    val isSel = p.id in selectedIds
                    card.check.visibility = View.GONE
                    val box = ImageView(this)
                    box.layoutParams = LinearLayout.LayoutParams(dp(26f), dp(26f)).also { it.leftMargin = dp(12f) }
                    box.scaleType = ImageView.ScaleType.FIT_CENTER
                    box.setImageDrawable(Ui.tinted(this, if (isSel) R.drawable.ic_checkbox_checked else R.drawable.ic_checkbox, if (isSel) pal.accent else pal.textTertiary))
                    box.setOnClickListener { toggleSelection(p.id) }
                    card.addView(box)
                    card.background = if (isSel) {
                        when {
                            pal.dark -> Ui.ripple(this, 0xff1c302a.toInt(), 20f, 0x1fffffff, 1.8f, pal.moss)
                            else -> Ui.ripple(this, 0xffeef7f1.toInt(), 20f, 0x0f000000, 1.8f, pal.moss)
                        }
                    } else {
                        Ui.ripple(this, pal.card, 20f, if (pal.dark) 0x1fffffff else 0x0f000000, 1f, pal.line)
                    }
                    card.setOnClickListener { toggleSelection(p.id) }
                    content.addView(card)
                    cardViews[p.id] = card
                } else {
                    // 普通模式：可滑动卡片，右滑标记已取 / 左滑删除
                    val sk = SwipeCard(this, pal) { dir -> onCardSwiped(p, dir) }
                    sk.card.bind(p, pal, style, customLabel, cardInfo)
                    sk.layoutParams = matchWidth().also { it.topMargin = dp(10f); it.leftMargin = dp(20f); it.rightMargin = dp(20f) }
                    sk.card.setOnClickListener { showCardActions(p, sk) }
                    sk.card.check.setOnClickListener { toggleTaken(p, sk) }
                    content.addView(sk)
                    swipeViews[p.id] = sk
                    cardViews[p.id] = sk.card
                }
            }
        }

        // 多选模式：底部显示批量操作栏（右下角悬浮加号已在 renderTab 中隐藏）
        if (selectionMode) {
            val bar = LinearLayout(this)
            bar.orientation = LinearLayout.HORIZONTAL
            bar.gravity = Gravity.CENTER_VERTICAL
            bar.setPadding(dp(14f), dp(8f), dp(10f), dp(8f))
            bar.background = Ui.rounded(this, pal.accent, 26f, 1f, Ui.mix(pal.accent, 0xffffffff.toInt(), 0.12f))
            bar.elevation = dp(8f).toFloat()
            val count = Ui.tv(this, getString(R.string.select_mode_title, selectedIds.size), 15f, Ui.onColor(pal.accent), bold = true)
            bar.addView(count, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also { it.leftMargin = dp(8f) })
            selectCountView = count
            fun batchText(text: String, color: Int, onClick: () -> Unit): TextView {
                val t = Ui.tv(this, text, 13.5f, color, bold = true)
                t.gravity = Gravity.CENTER
                t.setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
                t.background = Ui.borderless(this)
                t.isClickable = true
                t.setOnClickListener { onClick() }
                return t
            }
            val onAccent = Ui.onColor(pal.accent)
            if (taken) {
                bar.addView(batchText(getString(R.string.batch_unpick), onAccent) { batchSetTaken(false) })
            } else {
                bar.addView(batchText(getString(R.string.batch_mark_taken), onAccent) { batchSetTaken(true) })
            }
            // 删除按钮：墨色底上用浅珊瑚色，浅墨底上用危险红，保证在批量栏上都看得清
            bar.addView(batchText(getString(R.string.batch_delete), if (pal.dark) 0xffb3261c.toInt() else 0xffff9a86.toInt()) { confirmBatchDelete() })
            val blp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            rootFrame.addView(bar, blp)
            batchBar = bar
            batchBarLp = blp
        }
    }

    /** 来源平台键：没有识别到平台（或旧记录 / 手动添加）归为「其他」。 */
    private fun sourceKey(p: Parcel): String = p.source.trim().ifBlank { Platforms.OTHER }

    /** 列表排序用的时间：已取记录用取走时间，待取记录用添加时间。 */
    private fun listTime(p: Parcel): Long = if (p.taken && p.takenAt > 0) p.takenAt else p.createdAt

    private fun toggleSelection(id: Long) {
        if (id in selectedIds) selectedIds.remove(id) else selectedIds.add(id)
        // 只更新勾选外观与底部计数，不整页重建（保留滚动位置）
        val card = cardViews[id]
        val isSel = id in selectedIds
        if (card != null) {
            // 卡片最后一个子 View 是方框勾选图标
            val box = card.getChildAt(card.childCount - 1) as? ImageView
            box?.setImageDrawable(Ui.tinted(this, if (isSel) R.drawable.ic_checkbox_checked else R.drawable.ic_checkbox, if (isSel) pal.accent else pal.textTertiary))
            card.background = if (isSel) {
                when {
                    pal.dark -> Ui.ripple(this, 0xff1c302a.toInt(), 20f, 0x1fffffff, 1.8f, pal.moss)
                    else -> Ui.ripple(this, 0xffeef7f1.toInt(), 20f, 0x0f000000, 1.8f, pal.moss)
                }
            } else {
                Ui.ripple(this, pal.card, 20f, if (pal.dark) 0x1fffffff else 0x0f000000, 1f, pal.line)
            }
        }
        selectCountView?.text = getString(R.string.select_mode_title, selectedIds.size)
        selectAllView?.text = getString(if (cardViews.isNotEmpty() && selectedIds.size == cardViews.size) R.string.select_none else R.string.select_all)
    }

    private fun exitSelection() {
        selectionMode = false
        selectedIds.clear()
        renderTab(tab)
    }

    private fun batchSetTaken(taken: Boolean) {
        if (selectedIds.isEmpty()) {
            toast(getString(R.string.toast_select_none))
            return
        }
        val n = ParcelStore.setTakenMany(this, selectedIds.toList(), taken)
        toast(getString(if (taken) R.string.toast_marked_n else R.string.toast_unpicked_n, n))
        selectionMode = false
        selectedIds.clear()
        renderTab(tab)
    }

    private fun confirmBatchDelete() {
        if (selectedIds.isEmpty()) {
            toast(getString(R.string.toast_select_none))
            return
        }
        val n = selectedIds.size
        SheetKit.confirm(this, pal, getString(R.string.confirm_delete_title, n), getString(R.string.confirm_delete_msg), getString(R.string.batch_delete), pal.danger) {
            val removed = ParcelStore.deleteMany(this, selectedIds.toList())
            toast(getString(R.string.toast_deleted_n, removed))
            selectionMode = false
            selectedIds.clear()
            renderTab(tab)
        }
    }

    /** 点右侧圆圈：待取 → 已取（卡片淡出后移走，底部给 3 秒撤回浮窗）；已取 → 待取。 */
    private fun toggleTaken(p: Parcel, sk: SwipeCard) {
        val nowTaken = !p.taken
        sk.card.check.isEnabled = false
        sk.card.check.bind(nowTaken, pal.accent)
        if (nowTaken) {
            val now = System.currentTimeMillis()
            sk.settleRemoval {
                ParcelStore.setTaken(this, p.id, true)
                rerenderKeepScroll()
                showUndo(parcel = p.copy(taken = true, takenAt = now), deleted = false, index = -1)
            }
            toast(getString(R.string.toast_taken))
        } else {
            ParcelStore.setTaken(this, p.id, false)
            rerenderKeepScroll()
        }
    }

    private fun showCardActions(p: Parcel, sk: SwipeCard) {
        val sheet = BottomSheet(this, pal)
        val preview = Ui.tv(this, p.code, 28f, pal.textPrimary, bold = true)
        preview.gravity = Gravity.CENTER
        preview.setPadding(0, dp(10f), 0, dp(2f))
        sheet.content.addView(preview, matchWidth())
        val sub = Ui.tv(this, p.displayStation, 13.5f, pal.textSecondary)
        sub.gravity = Gravity.CENTER
        sub.setPadding(0, 0, 0, dp(10f))
        sheet.content.addView(sub, matchWidth())
        sheet.row(getString(R.string.card_action_copy), null, R.drawable.ic_row_doc, pal.iconBlue) {
            sheet.dialog.dismiss()
            SheetKit.copyToClipboard(this, "取件码", p.code)
            toast(getString(R.string.toast_copied, p.code))
        }
        sheet.row(getString(if (p.taken) R.string.card_action_unpick else R.string.card_action_pick), null, R.drawable.ic_check, pal.iconGreen) {
            sheet.dialog.dismiss()
            if (!p.taken) {
                val now = System.currentTimeMillis()
                sk.settleRemoval {
                    ParcelStore.setTaken(this, p.id, true)
                    rerenderKeepScroll()
                    showUndo(parcel = p.copy(taken = true, takenAt = now), deleted = false, index = -1)
                }
            } else {
                ParcelStore.setTaken(this, p.id, false)
                rerenderKeepScroll()
            }
        }
        sheet.row(getString(R.string.card_action_edit), null, R.drawable.ic_row_doc, pal.iconPurple) {
            sheet.dialog.dismiss()
            EditSheet.show(this, pal, p) { renderTab(tab) }
        }
        sheet.row(getString(R.string.card_action_delete), null, R.drawable.ic_row_box, pal.danger, labelColor = pal.danger) {
            sheet.dialog.dismiss()
            sk.settleRemoval { deleteAndOfferUndo(p) }
        }
        sheet.show()
    }

    /** 菜单里删除：卡片淡出后从存储删掉，并用撤回浮窗给出 3 秒的后悔时间。 */
    private fun deleteAndOfferUndo(p: Parcel) {
        val index = ParcelStore.delete(this, p.id)
        rerenderKeepScroll()
        if (index >= 0) showUndo(parcel = p, deleted = true, index = index)
    }

    private fun showAddMenu() {
        AddMenuSheet.show(
            this, pal,
            onManual = { EditSheet.show(this, pal, null) { renderTab(tab) } },
            onScreenshot = { pickScreenshotFromGallery() },
            onClipboard = { recognizeClipboard() },
            onTextOcr = { SmsRecognizeSheet.show(this, pal) { renderTab(tab) } },
        )
    }

    private fun toast(text: CharSequence) {
        Toast.makeText(applicationContext, text, Toast.LENGTH_SHORT).show()
    }

    // ======================= 截屏识别 / 剪贴板 / 相册 =======================

    /** 回到前台时：如果开启了截屏识别、有权限、且发现了新的截图，自动识别。 */
    private fun maybeOfferScreenshot() {
        if (!ThemeManager.isOcrEnabled(this)) return
        if (!ScreenshotWatcher.hasPermission(this)) return
        val shot = ScreenshotWatcher.latestScreenshot(this, ScreenshotWatcher.lastHandledId(this)) ?: return
        ScreenshotWatcher.markHandled(this, shot.id)
        recognizeUri(shot.uri, getString(R.string.source_screenshot))
    }

    /**
     * 「从相册选截图」：
     * - 开启截屏识别且有读取图片权限、又找到了截图时，直接把最近一张截图交给 OCR；
     * - 否则（关闭截屏识别 / 没授权 / 相册里没有截图）打开系统相册选择器，选一张截图再识别。
     */
    private fun pickScreenshotFromGallery() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        if (ThemeManager.isOcrEnabled(this) && ScreenshotWatcher.hasPermission(this)) {
            val last = ScreenshotWatcher.latestScreenshot(this, -1L)
            if (last != null) {
                ScreenshotWatcher.markHandled(this, last.id)
                recognizeUri(last.uri, getString(R.string.source_screenshot))
                return
            }
        }
        try {
            startActivityForResult(intent, REQ_PICK_IMAGE)
        } catch (_: Exception) {
            toast(getString(R.string.parse_failed))
        }
    }

    private fun recognizeClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        if (text.isBlank()) {
            toast(getString(R.string.clipboard_empty))
            return
        }
        val candidates = CaptureParser.parse(text)
        val detected = Platforms.detect(text)
        OcrResultSheet.show(this, pal, candidates, getString(R.string.source_clipboard), null, onManual = {
            EditSheet.show(this, pal, null, presetSource = detected) { renderTab(tab) }
        }, detectedSource = detected) { renderTab(tab) }
    }

    private fun recognizeUri(uri: Uri, source: String) {
        val dlg = SheetKit.showLoading(this, pal, getString(R.string.ocr_recognizing))
        loading = dlg
        Thread {
            val bitmap: Bitmap? = runCatching { OcrEngine.decodeBitmap(applicationContext, uri) }.getOrNull()
            if (bitmap == null) {
                runOnUiThread { finishLoading(); toast(getString(R.string.parse_failed)) }
                return@Thread
            }
            OcrEngine.recognize(bitmap) { text ->
                runOnUiThread {
                    finishLoading()
                    val candidates = text?.let { CaptureParser.parse(it) } ?: emptyList()
                    val detected = if (text != null) SmsParser.detectSource(text, "", candidates.firstOrNull()?.shortName.orEmpty()) else ""
                    if (text == null) {
                        toast(getString(R.string.parse_failed))
                    } else if (candidates.isEmpty()) {
                        toast(getString(R.string.parse_none))
                    }
                    OcrResultSheet.show(this, pal, candidates, source, onRetry = { pickScreenshotFromGallery() }, onManual = {
                        EditSheet.show(this, pal, null, presetSource = detected) { renderTab(tab) }
                    }, detectedSource = detected) { renderTab(tab) }
                }
            }
        }.start()
    }

    private fun finishLoading() {
        runCatching { loading?.dismiss() }
        loading = null
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            recognizeUri(uri, getString(R.string.source_gallery))
        } else if (requestCode == REQ_SCAN && resultCode == RESULT_OK) {
            val value = data?.getStringExtra(ScanActivity.EXTRA_SCAN_VALUE).orEmpty()
            handleScanValue(value)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_CAPTURE_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                maybeOfferScreenshot()
            } else {
                pickScreenshotFromGallery()
            }
        }
    }

    private fun openScan() {
        if (checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startActivityForResult(Intent(this, ScanActivity::class.java), REQ_SCAN)
        } else {
            ScanActivity.showPermissionDialog(this, REQ_SCAN) {
                openScan()
            }
        }
    }

    private fun handleScanValue(value: String) {
        if (value.isBlank()) return
        // 二维码 / 条形码内容可能是链接（身份码页面）或纯文本（取件码）
        val isUrl = value.startsWith("http://") || value.startsWith("https://") || value.contains("://")
        val candidates = CaptureParser.parse(value)
        val detected = Platforms.detect(value)
        if (candidates.isNotEmpty()) {
            OcrResultSheet.show(this, pal, candidates, getString(R.string.source_scan), null, onManual = {
                EditSheet.show(this, pal, null, presetCode = value.take(24), presetSource = detected) { renderTab(tab) }
            }, detectedSource = detected) { renderTab(tab) }
        } else if (isUrl) {
            val sheet = BottomSheet(this, pal)
            sheet.title(getString(R.string.scan_result_title))
            sheet.paragraph(value, pal.textPrimary, 13.5f, top = 10f)
            sheet.row(getString(R.string.scan_copy), null, R.drawable.ic_row_doc, pal.iconBlue) {
                sheet.dialog.dismiss()
                SheetKit.copyToClipboard(this, "扫码结果", value)
                toast(getString(R.string.toast_copied, getString(R.string.scan_result_title)))
            }
            sheet.actionButton(getString(R.string.scan_close), primary = true) { sheet.dialog.dismiss() }
            sheet.show()
        } else {
            EditSheet.show(this, pal, null, presetCode = value.take(24)) { renderTab(tab) }
        }
    }

    // ======================= 统计 =======================

    private fun renderStats() {
        val header = StatsView.render(
            this, pal, content, statsRange,
            onRangeSelected = { statsRange = it; renderTab(TAB_STATS) },
            onOpenSettings = { SettingsActivity.launch(this@MainActivity) },
        )
        topBar = header.view
        topBarExtraTop = header.extraTop
    }


    // ======================= 顶部固定标题栏 =======================

    /**
     * 把本页的标题栏放进根 FrameLayout 的顶部（在 ScrollView 之外），并直接按状态栏高度设置上内边距，
     * 这样首帧渲染时就不可能和状态栏重叠。列表页另有可滚动的过滤标签行，因此给 ScrollView 留出标题栏高度。
     */
    private fun installTopBar() {
        val bar = topBar ?: return
        // 标题栏背后铺一层「实底 + 下沿渐隐」的纸面遮罩：滚动内容经过标题与状态栏下方时被完整盖住，不会和标题叠在一起
        val cover = LinearLayout(this)
        cover.orientation = LinearLayout.VERTICAL
        cover.isClickable = false
        cover.isFocusable = false
        cover.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        val solidView = View(this)
        solidView.setBackgroundColor(Ui.topScrimSolid(pal))
        cover.addView(solidView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0))
        val fade = View(this)
        fade.background = Ui.topScrim(this, pal)
        cover.addView(fade, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(18f)))
        val scrimH = insetsSafeTop() + dp(54f) + dp(18f)
        rootFrame.addView(cover, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrimH, Gravity.TOP))
        topScrim = cover
        val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        rootFrame.addView(bar, lp)
        val needed = insetsSafeTop() + dp(54f)
        if (scroll.paddingTop != needed) {
            scroll.setPadding(padLeft, needed, padRight, scroll.paddingBottom)
        }
    }
}
