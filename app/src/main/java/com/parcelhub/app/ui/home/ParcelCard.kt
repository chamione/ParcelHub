package com.parcelhub.app.ui.home

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.parcelhub.app.R
import com.parcelhub.app.data.Parcel
import com.parcelhub.app.data.Prefs
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.component.DashedLine
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.wrap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 取件卡片：一张「快递面单」。
 * 收起左列，只保留内容列：快递公司 + 类型标签 + 时间 / 取件地址 / 快递柜·货架 / 虚线 / 大号取件码，最右侧圆形勾选。
 * 取件码落在牛皮纸色的面单块上（[Palette.paperLabel]）；待取用琥珀色标签，已取用浅色标签并在面单上压暗取件码。
 * 纸张质感：暖白卡面 + 细线描边 + 轻微投影（不再依赖统一的灰色投影卡片）。
 *
 * 显示哪些信息由 [Prefs.INFO_*] 位掩码（[info] 参数）决定：取件码永远显示；地址 / 快递公司 / 快递柜·货架 三项可各自开关。
 */
class ParcelCard(ctx: Context) : LinearLayout(ctx) {

    private val nameView: TextView
    private val tagView: TextView
    private val timeView: TextView
    private val topLabel: TextView
    private val stationView: TextView
    private val lockerRow: LinearLayout
    private val lockerIcon: ImageView
    private val lockerView: TextView
    private val dashed: DashedLine
    private val codeBox: LinearLayout
    private val codeView: TextView
    val check: CheckCircle
    private val timeFmt = SimpleDateFormat("MM-dd HH:mm", Locale.ROOT)

    var parcel: Parcel? = null
        private set

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        clipToOutline = true
        setPadding(ctx.dp(18f), ctx.dp(15f), ctx.dp(18f), ctx.dp(15f))

        // 内容列
        val mid = LinearLayout(ctx)
        mid.orientation = VERTICAL

        topLabel = Ui.tv(ctx, "", 11f, 0xff7c8590.toInt(), bold = true)
        topLabel.letterSpacing = 0.04f
        topLabel.visibility = GONE
        mid.addView(topLabel, ctx.wrap())

        val head = LinearLayout(ctx)
        head.orientation = HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        nameView = Ui.tv(ctx, "", 17f, 0xff15171b.toInt(), bold = true)
        nameView.maxLines = 1
        head.addView(nameView)
        tagView = Ui.tv(ctx, "", 10.5f, Color.WHITE, bold = true)
        tagView.gravity = Gravity.CENTER
        tagView.setPadding(ctx.dp(7f), ctx.dp(3f), ctx.dp(7f), ctx.dp(3f))
        head.addView(tagView, ctx.wrap().margins(ctx, start = 6f))
        head.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        timeView = Ui.tv(ctx, "", 12.5f, 0xff9aa1ab.toInt())
        timeView.maxLines = 1
        head.addView(timeView, ctx.wrap().margins(ctx, start = 6f))
        mid.addView(head, ctx.matchWidth().margins(ctx, top = 2f))

        stationView = Ui.tv(ctx, "", 12.5f, 0xff666c77.toInt())
        stationView.maxLines = 2
        stationView.setLineSpacing(0f, 1.15f)
        mid.addView(stationView, ctx.matchWidth().margins(ctx, top = 6f))

        // 快递柜 / 货架：小胶囊（仅当该条记录填了柜号且设置里允许显示时出现）
        lockerRow = LinearLayout(ctx)
        lockerRow.orientation = HORIZONTAL
        lockerRow.gravity = Gravity.CENTER_VERTICAL
        lockerRow.setPadding(ctx.dp(8f), ctx.dp(3f), ctx.dp(10f), ctx.dp(3f))
        lockerIcon = ImageView(ctx)
        lockerIcon.scaleType = ImageView.ScaleType.FIT_CENTER
        lockerRow.addView(lockerIcon, LinearLayout.LayoutParams(ctx.dp(13f), ctx.dp(13f)).also { it.rightMargin = ctx.dp(5f) })
        lockerView = Ui.tv(ctx, "", 12f, 0xff666c77.toInt())
        lockerView.maxLines = 1
        lockerRow.addView(lockerView)
        mid.addView(lockerRow, ctx.wrap().margins(ctx, top = 7f))

        dashed = DashedLine(ctx, 0xffd5cfc5.toInt())
        mid.addView(dashed, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ctx.dp(2f)).margins(ctx, top = 10f))

        // 面单块：牛皮纸底，取件码用特粗黑体印在上面
        codeBox = LinearLayout(ctx)
        codeBox.orientation = VERTICAL
        codeBox.setPadding(ctx.dp(14f), ctx.dp(9f), ctx.dp(14f), ctx.dp(11f))
        codeView = TextView(ctx)
        codeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 31f)
        codeView.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD))
        codeView.includeFontPadding = false
        codeView.letterSpacing = 0.03f
        codeView.maxLines = 1
        codeView.setAutoSizeTextTypeUniformWithConfiguration(20, 31, 1, TypedValue.COMPLEX_UNIT_SP)
        codeBox.addView(codeView, ctx.matchWidth())
        mid.addView(codeBox, ctx.matchWidth().margins(ctx, top = 9f))

        addView(mid, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        check = CheckCircle(ctx)
        addView(check, LinearLayout.LayoutParams(ctx.dp(28f), ctx.dp(28f)).also { it.leftMargin = ctx.dp(10f) })
    }

    fun bind(p: Parcel, pal: Palette, style: Int, customLabel: String, info: Int = Prefs.INFO_ALL) {
        parcel = p
        val dark = pal.dark
        val primary = pal.textPrimary
        val secondary = pal.textSecondary
        val muted = pal.textTertiary
        val cardColor = pal.card
        val rippleColor = if (dark) 0x1fffffff else 0x0f000000

        val showAddress = info and Prefs.INFO_ADDRESS != 0
        val showCompany = info and Prefs.INFO_COMPANY != 0
        val showLocker = info and Prefs.INFO_LOCKER != 0

        background = Ui.ripple(context, cardColor, 20f, rippleColor, 1f, pal.line)
        elevation = if (p.taken) context.dp(0.5f).toFloat() else context.dp(1.5f).toFloat()
        dashed.visibility = View.VISIBLE

        // 标题：快递公司 / 品牌（显示快递公司）
        val brand = p.brand
        nameView.text = brand.ifBlank { "取件码" }
        nameView.visibility = if (showCompany) VISIBLE else GONE
        nameView.setTextColor(if (p.taken) secondary else primary)

        timeView.text = timeFmt.format(Date(if (p.taken && p.takenAt > 0) p.takenAt else p.createdAt))
        timeView.setTextColor(muted)

        // 地址行（显示取件地址）；地址被隐藏时，已取卡片仍保留一个「已取」标记
        val addressLine = p.address
        val addressVisible = showAddress && addressLine.isNotBlank()
        stationView.text = when {
            addressVisible -> addressLine
            p.taken -> "已取"
            else -> ""
        }
        stationView.setTextColor(secondary)
        stationView.visibility = if (addressVisible || p.taken) VISIBLE else GONE
        tagView.text = p.typeLabel

        // 快递柜 / 货架（显示快递柜/货架，且该记录填了柜号）
        val lockerText = p.locker.trim()
        val lockerVisible = showLocker && lockerText.isNotBlank()
        lockerRow.visibility = if (lockerVisible) VISIBLE else GONE
        if (lockerVisible) {
            lockerView.text = lockerText
            val lc = if (p.taken) muted else secondary
            lockerView.setTextColor(lc)
            lockerRow.background = Ui.rounded(context, pal.field, 8f)
            lockerIcon.setImageDrawable(Ui.tinted(context, R.drawable.ic_row_grid, lc))
        }

        // 自定义名称：显示在卡片顶部（已取卡片也显示）
        val showTop = style == Prefs.STYLE_LABEL && customLabel.isNotBlank() && !p.taken
        topLabel.visibility = if (showTop) VISIBLE else GONE
        topLabel.text = customLabel
        topLabel.setTextColor(muted)

        // 取件码永远显示：落在牛皮纸面单块上；已取后换成普通浅底并压暗
        codeView.text = p.code
        val labelBg = if (p.taken) pal.field else pal.paperLabel
        val labelStroke = if (p.taken) pal.field else pal.line
        codeBox.background = Ui.rounded(context, labelBg, 12f, 1f, labelStroke)
        codeView.setTextColor(if (p.taken) muted else primary)
        dashed.setLineColor(if (p.taken) pal.divider else pal.line)

        if (p.taken) {
            tagView.background = Ui.rounded(context, if (dark) 0xff2d333a.toInt() else 0xffece7df.toInt(), 6f)
            tagView.setTextColor(if (dark) 0xffb9c0c9.toInt() else 0xff7b818a.toInt())
        } else if (style == Prefs.STYLE_SOFT) {
            // 柔和：浅底 + 较暗的文字（不用默认的墨色实心标签）
            tagView.background = Ui.rounded(context, pal.mossBg, 6f)
            tagView.setTextColor(pal.moss)
        } else {
            tagView.background = Ui.rounded(context, pal.tagBg, 6f)
            tagView.setTextColor(pal.tagText)
        }
        // 待取卡片：未勾选圆圈用琥珀色，提示「点一下取走」；已取卡片：松绿实心勾
        check.bind(p.taken, if (p.taken) pal.moss else pal.cork)
    }
}
