package com.parcelhub.app.ui.sheet

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import com.parcelhub.app.R
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.parser.SmsInfo
import com.parcelhub.app.parser.SmsParser
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.medium
import com.parcelhub.app.ui.settings.toast
import com.parcelhub.app.ui.settings.tv

object SmsRecognizeSheet {
    private val SMS_FIELD_ICONS = listOf(
        R.drawable.ic_sms_code,
        R.drawable.ic_truck,
        R.drawable.ic_store,
        R.drawable.ic_location,
        R.drawable.ic_row_doc,
        R.drawable.ic_phone,
        R.drawable.ic_link,
    )

    private val SMS_INPUT_TYPES = intArrayOf(
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_CLASS_TEXT,
        InputType.TYPE_CLASS_TEXT,
        InputType.TYPE_CLASS_TEXT,
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_CLASS_PHONE,
        InputType.TYPE_CLASS_TEXT,
    )

    private fun smsColors(pal: Palette): IntArray {
        return intArrayOf(
            pal.sheet, // 0 页面背景
            pal.field, // 1 输入框底
            pal.field, // 2 按钮底
            pal.moss, // 3 按钮文字 / 图标（松绿）
            pal.moss, // 4 成功徽章底
            pal.dangerBg, // 5 失败徽章底
            pal.danger, // 6 失败徽章文字
            pal.field, // 7 未识别时的「添加」底
            pal.textTertiary, // 8 未识别时的「添加」字
        )
    }

    private fun smsBadge(ctx: Context, pal: Palette, text: String, bg: Int, fg: Int): LinearLayout {
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL
        box.setPadding(ctx.dp(10f), ctx.dp(5f), ctx.dp(12f), ctx.dp(5f))
        box.background = Ui.rounded(ctx, bg, 12f)
        box.addView(Ui.ImageView(ctx, R.drawable.ic_check_ok, fg, 14f), LinearLayout.LayoutParams(ctx.dp(14f), ctx.dp(14f)).also { it.rightMargin = ctx.dp(5f) })
        box.addView(Ui.tv(ctx, text, 12.5f, fg, bold = true))
        return box
    }

    /**
     * 文字识别页：粘贴（或输入）短信原文，自动填入 取件码 / 快递公司 / 驿站店铺 / 取件地址 / 物流单号 / 手机号 / 短链接，
     * 可逐项修改后点右上角「添加」。左边的「取消」关闭；顶部「粘贴短信内容」读取剪贴板并重新识别。
     */
    fun show(activity: Activity, pal: Palette, initialText: String = "", onAdded: () -> Unit) {
        val ctx: Context = activity
        val c = smsColors(pal)
        val bg = c[0]
        val boxBg = c[1]
        val btnBg = c[2]
        val green = c[3]

        val dlg = android.app.Dialog(ctx, R.style.AppTheme_SheetDialog)
        dlg.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dlg.window?.attributes = dlg.window?.attributes?.apply { dimAmount = 0.25f }

        val root = LinearLayout(ctx)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bg)
        root.isClickable = true

        // ---- 顶栏：取消 | 添加取件码 | 添加 ----
        val top = LinearLayout(ctx)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(ctx.dp(10f), 0, ctx.dp(10f), 0)
        val cancelBtn = Ui.tv(ctx, ctx.getString(R.string.sms_cancel), 16f, pal.textPrimary)
        cancelBtn.gravity = Gravity.CENTER
        cancelBtn.setPadding(ctx.dp(12f), ctx.dp(10f), ctx.dp(12f), ctx.dp(10f))
        cancelBtn.isClickable = true
        cancelBtn.setOnClickListener { dlg.dismiss() }
        top.addView(cancelBtn, LinearLayout.LayoutParams(ctx.dp(72f), ctx.dp(48f)))
        val titleTv = Ui.tv(ctx, ctx.getString(R.string.sms_title), 18f, pal.textPrimary, bold = true)
        titleTv.gravity = Gravity.CENTER
        top.addView(titleTv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val addBtn = Ui.tv(ctx, ctx.getString(R.string.sms_add), 16f, c[8], bold = true)
        addBtn.gravity = Gravity.CENTER
        addBtn.setPadding(ctx.dp(12f), ctx.dp(10f), ctx.dp(12f), ctx.dp(10f))
        addBtn.background = Ui.rounded(ctx, c[7], 10f)
        addBtn.isClickable = true
        top.addView(addBtn, LinearLayout.LayoutParams(ctx.dp(72f), ctx.dp(40f)))
        root.addView(top, ctx.matchWidth())

        val scroll = ScrollView(ctx)
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        scroll.clipToPadding = false
        val body = LinearLayout(ctx)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(ctx.dp(20f), ctx.dp(8f), ctx.dp(20f), ctx.dp(30f))
        scroll.addView(body, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // ---- 短信内容 标题 + 识别状态 ----
        val contentHead = LinearLayout(ctx)
        contentHead.orientation = LinearLayout.HORIZONTAL
        contentHead.gravity = Gravity.CENTER_VERTICAL
        contentHead.addView(Ui.ImageView(ctx, R.drawable.ic_sms_message, pal.textPrimary, 19f), LinearLayout.LayoutParams(ctx.dp(19f), ctx.dp(19f)).also { it.rightMargin = ctx.dp(7f) })
        contentHead.addView(Ui.tv(ctx, ctx.getString(R.string.sms_section_content), 16f, pal.textPrimary, bold = true))
        contentHead.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        val statusHolder = android.widget.FrameLayout(ctx)
        contentHead.addView(statusHolder, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        body.addView(contentHead, ctx.matchWidth().also { it.topMargin = ctx.dp(6f) })

        // ---- 短信原文 多行文本框 ----
        val smsBox = EditText(ctx)
        smsBox.hint = ctx.getString(R.string.sms_box_hint)
        smsBox.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        smsBox.gravity = Gravity.TOP or Gravity.START
        smsBox.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
        smsBox.setTextColor(pal.textPrimary)
        smsBox.setHintTextColor(pal.textTertiary)
        smsBox.setBackground(Ui.inputBg(ctx, pal))
        smsBox.setPadding(ctx.dp(14f), ctx.dp(12f), ctx.dp(14f), ctx.dp(12f))
        smsBox.minLines = 5
        smsBox.maxLines = 8
        smsBox.isVerticalScrollBarEnabled = true
        body.addView(smsBox, ctx.matchWidth().also { it.height = ctx.dp(148f); it.topMargin = ctx.dp(10f) })

        // ---- 大按钮：粘贴短信内容（绿色文字 / 图标） ----
        val pasteBtn = LinearLayout(ctx)
        pasteBtn.orientation = LinearLayout.HORIZONTAL
        pasteBtn.gravity = Gravity.CENTER
        pasteBtn.isClickable = true
        pasteBtn.isFocusable = true
        pasteBtn.background = Ui.ripple(ctx, btnBg, 18f, if (pal.dark) 0x22ffffff else 0x12000000)
        pasteBtn.addView(Ui.ImageView(ctx, R.drawable.ic_paste, green, 20f), LinearLayout.LayoutParams(ctx.dp(20f), ctx.dp(20f)).also { it.rightMargin = ctx.dp(8f) })
        pasteBtn.addView(Ui.tv(ctx, ctx.getString(R.string.sms_paste_button), 16.5f, green, bold = true))
        body.addView(pasteBtn, ctx.matchWidth().also { it.height = ctx.dp(54f); it.topMargin = ctx.dp(14f) })

        // ---- 取件信息 标题 ----
        val infoHead = LinearLayout(ctx)
        infoHead.orientation = LinearLayout.HORIZONTAL
        infoHead.gravity = Gravity.CENTER_VERTICAL
        infoHead.addView(Ui.ImageView(ctx, R.drawable.ic_row_box, pal.textPrimary, 19f), LinearLayout.LayoutParams(ctx.dp(19f), ctx.dp(19f)).also { it.rightMargin = ctx.dp(7f) })
        infoHead.addView(Ui.tv(ctx, ctx.getString(R.string.sms_section_info), 16f, pal.textPrimary, bold = true))
        body.addView(infoHead, ctx.matchWidth().also { it.topMargin = ctx.dp(22f) })

        // ---- 7 个字段：复用 showEdit 的输入框外观（pal.field + 聚焦描边），白底再盖一层白色就行 ----
        val hints = listOf(
            R.string.sms_field_code_hint, R.string.sms_field_company_hint, R.string.sms_field_station_hint,
            R.string.sms_field_address_hint, R.string.sms_field_tracking_hint, R.string.sms_field_phone_hint, R.string.sms_field_url_hint,
        )
        val fields = ArrayList<EditText>(7)
        val fieldBoxes = ArrayList<LinearLayout>(7)
        for (i in 0 until 7) {
            val row = LinearLayout(ctx)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            val iconTint = if (pal.dark) pal.textSecondary else Ui.mix(pal.textPrimary, pal.textSecondary, 0.45f)
            row.addView(Ui.ImageView(ctx, SMS_FIELD_ICONS[i], iconTint, 20f), LinearLayout.LayoutParams(ctx.dp(20f), ctx.dp(20f)).also { it.rightMargin = ctx.dp(12f) })
            val e = SheetKit.field(ctx, pal, ctx.getString(hints[i]), "", inputType = SMS_INPUT_TYPES[i], imeAction = if (i == 6) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT, heightDp = 52f)
            e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15.5f)
            if (i == 0) e.medium()
            // 白色圆角输入框（深色主题沿用调色板的 field 底色）
            if (!pal.dark) {
                val white = android.graphics.drawable.StateListDrawable()
                white.addState(intArrayOf(android.R.attr.state_focused), Ui.rounded(ctx, pal.card, 14f, 1.5f, pal.accent))
                white.addState(android.util.StateSet.WILD_CARD, Ui.rounded(ctx, pal.card, 14f, 1f, pal.line))
                e.background = white
            }
            row.addView(e, LinearLayout.LayoutParams(0, ctx.dp(52f), 1f))
            fields.add(e)
            fieldBoxes.add(row)
            body.addView(row, ctx.matchWidth().also { it.topMargin = if (i == 0) ctx.dp(12f) else ctx.dp(10f) })
        }

        // ---- 状态 ----
        var muted = false
        // 自动填充时记住「框里当前的值」，用户手改过的框不再被自动识别覆盖
        val autoValues = arrayOf("", "", "", "", "", "", "")

        fun setStatus(ok: Boolean, text: String) {
            statusHolder.removeAllViews()
            if (ok) {
                statusHolder.addView(smsBadge(ctx, pal, text, c[4], Ui.onColor(c[4])))
            } else {
                statusHolder.addView(Ui.tv(ctx, text, 12.5f, pal.textTertiary))
            }
        }

        fun setMuted(m: Boolean) {
            if (muted == m) return
            muted = m
            val fade = if (muted) 0.55f else 1f
            for ((i, row) in fieldBoxes.withIndex()) {
                row.alpha = fade
                fields[i].isEnabled = !muted
            }
        }

        fun updateStatus(info: SmsInfo) {
            val raw = smsBox.text.toString().trim()
            when {
                raw.isEmpty() -> setStatus(false, ctx.getString(R.string.sms_status_idle))
                info.hasCode -> setStatus(true, ctx.getString(R.string.sms_status_ok))
                else -> setStatus(false, ctx.getString(R.string.sms_status_none))
            }
            val enabled = info.hasCode
            addBtn.isEnabled = enabled
            addBtn.setTextColor(if (enabled) green else c[8])
            addBtn.background = Ui.rounded(ctx, if (enabled) btnBg else c[7], 10f)
            setMuted(!enabled)
        }

        fun applyInfo(info: SmsInfo, force: Boolean) {
            val values = listOf(info.code, info.company, info.station, info.address, info.tracking, info.phone, info.url)
            for (i in fields.indices) {
                val cur = fields[i].text.toString()
                if (force || cur == autoValues[i]) {
                    fields[i].setText(values[i])
                    autoValues[i] = values[i]
                }
            }
        }

        var parsing = false

        fun recognize(force: Boolean) {
            val info = SmsParser.parse(smsBox.text.toString())
            applyInfo(info, force)
            updateStatus(info)
        }

        // 用户输入 / 系统粘贴都会走到这里：每次重新识别，未被手改的字段自动填充
        smsBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (parsing) return
                recognize(force = false)
            }
        })

        pasteBtn.setOnClickListener {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty().trim()
            if (text.isEmpty()) {
                toast(ctx, ctx.getString(R.string.sms_paste_empty))
                return@setOnClickListener
            }
            parsing = true
            smsBox.setText(text)
            parsing = false
            // 已识别的字段保留用户修改，只补空项
            recognize(force = false)
        }

        addBtn.setOnClickListener {
            val code = fields[0].text.toString().trim()
            val raw = smsBox.text.toString().trim()
            if (raw.isEmpty() && code.isEmpty()) {
                toast(ctx, ctx.getString(R.string.sms_empty_text))
                return@setOnClickListener
            }
            if (code.isEmpty()) {
                toast(ctx, ctx.getString(R.string.toast_code_required))
                return@setOnClickListener
            }
            val info = SmsInfo(
                code = code,
                company = fields[1].text.toString().trim(),
                station = fields[2].text.toString().trim(),
                address = fields[3].text.toString().trim(),
                tracking = fields[4].text.toString().trim(),
                phone = fields[5].text.toString().trim(),
                url = fields[6].text.toString().trim(),
                source = SmsParser.detectSource(raw, fields[1].text.toString().trim(), fields[2].text.toString().trim()),
            )
            val (full, short) = SmsParser.composeStation(info)
            ParcelStore.add(ctx, full, short, code, CaptureParser.Type.PICKUP, locker = "", source = info.source)
            toast(ctx, ctx.getString(R.string.sms_added))
            dlg.dismiss()
            onAdded()
        }

        // ---- 布局：状态栏留白 + 底部让出导航栏 / 键盘 ----
        val barTop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            dlg.window?.decorView?.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.statusBars() or android.view.WindowInsets.Type.displayCutout())?.top
        } else null
        val statusId = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        val fallbackTop: Int = if (statusId > 0) ctx.resources.getDimensionPixelSize(statusId) else ctx.dp(24f)
        val topInset: Int = if (barTop != null && barTop > 0) barTop else fallbackTop
        top.setPadding(ctx.dp(10f), topInset, ctx.dp(10f), 0)

        fun insetsBottomOf(insets: android.view.WindowInsets): Int {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val ime = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()).bottom
                if (ime > 0) maxOf(ime, bars) else bars
            } else {
                // Android 10 及以下：systemWindowInsetBottom 在键盘弹出时就是键盘高度，否则是导航栏高度
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
        }
        dlg.window?.decorView?.setOnApplyWindowInsetsListener { _, insets ->
            body.setPadding(ctx.dp(20f), ctx.dp(8f), ctx.dp(20f), ctx.dp(30f) + insetsBottomOf(insets))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) android.view.WindowInsets.CONSUMED else {
                @Suppress("DEPRECATION")
                insets.replaceSystemWindowInsets(0, 0, 0, 0)
            }
        }

        dlg.setContentView(root)
        dlg.setOnShowListener {
            val w = dlg.window
            if (w != null) {
                w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
                w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    w.setDecorFitsSystemWindows(false)
                }
                root.requestApplyInsets()
            }
        }
        dlg.show()
        if (initialText.isNotBlank()) {
            parsing = true
            smsBox.setText(initialText)
            parsing = false
            smsBox.setSelection(smsBox.text.length)
            recognize(force = true)
        } else {
            updateStatus(SmsInfo())
        }
    }

    private fun toast(ctx: Context, text: CharSequence) = SheetKit.toast(ctx, text)
}
