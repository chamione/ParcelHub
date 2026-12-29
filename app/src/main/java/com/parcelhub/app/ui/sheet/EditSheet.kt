package com.parcelhub.app.ui.sheet

import android.app.Activity
import android.content.Context
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import com.parcelhub.app.R
import com.parcelhub.app.data.Parcel
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.component.Segmented
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.settings.toast
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.wrap

object EditSheet {
    private val TYPE_ORDER = listOf(CaptureParser.Type.PICKUP, CaptureParser.Type.FOOD)

    private fun toast(ctx: Context, text: CharSequence) = SheetKit.toast(ctx, text)

    /** 输入框上方的小标题（与输入框之间留 8dp）。 */
    private fun label(ctx: Context, pal: Palette, text: String, topDp: Float = 18f): TextView {
        val t = Ui.tv(ctx, text, 13f, pal.textSecondary)
        t.layoutParams = ctx.matchWidth().margins(ctx, top = topDp, bottom = 8f)
        return t
    }

    fun show(activity: Activity, pal: Palette, existing: Parcel?, presetStation: String = "", presetCode: String = "", presetType: CaptureParser.Type = CaptureParser.Type.PICKUP, presetSource: String = "", onSaved: () -> Unit) {
        val ctx: Context = activity
        val sheet = BottomSheet(ctx, pal)
        sheet.title(if (existing == null) ctx.getString(R.string.edit_title_add) else ctx.getString(R.string.edit_title_edit))

        val stationField = SheetKit.field(
            ctx, pal, ctx.getString(R.string.field_station_hint),
            existing?.let { if (it.address.isNotBlank()) "${it.brand} · ${it.address}" else it.brand } ?: presetStation,
            imeAction = EditorInfo.IME_ACTION_NEXT,
        )
        // addView 不传 LayoutParams，让 label 自带的上下间距生效
        sheet.content.addView(label(ctx, pal, ctx.getString(R.string.field_station), topDp = 20f))
        sheet.content.addView(stationField)

        val codeField = SheetKit.field(ctx, pal, ctx.getString(R.string.field_code_hint), existing?.code ?: presetCode)
        sheet.content.addView(label(ctx, pal, ctx.getString(R.string.field_code)))
        sheet.content.addView(codeField)

        val lockerField = SheetKit.field(ctx, pal, ctx.getString(R.string.field_locker_hint), existing?.locker ?: "")
        lockerField.imeOptions = EditorInfo.IME_ACTION_DONE
        codeField.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                lockerField.requestFocus()
                true
            } else false
        }
        sheet.content.addView(label(ctx, pal, ctx.getString(R.string.field_locker)))
        sheet.content.addView(lockerField)

        sheet.content.addView(label(ctx, pal, ctx.getString(R.string.field_type)))
        // 类型分段控件靠左：只有 取件 / 取餐 两种
        val seg = Segmented(ctx, listOf(ctx.getString(R.string.field_type_pickup), ctx.getString(R.string.field_type_food)), pal)
        val initType = existing?.type ?: presetType
        seg.select(TYPE_ORDER.indexOf(initType).coerceAtLeast(0))
        val segWrap = LinearLayout(ctx)
        segWrap.addView(seg, ctx.wrap())
        sheet.content.addView(segWrap, ctx.matchWidth())

        sheet.twoButtons(ctx.getString(R.string.btn_cancel), ctx.getString(R.string.btn_save), pal.navActive) {
            val stationRaw = stationField.text.toString().trim()
            val codeRaw = codeField.text.toString().trim()
            val lockerRaw = lockerField.text.toString().trim()
            if (codeRaw.isEmpty()) {
                toast(ctx, ctx.getString(R.string.toast_code_required))
                return@twoButtons
            }
            val type = TYPE_ORDER[seg.selected]
            // 驿站名里的「-」「|」等会干扰显示，统一成「品牌 · 地址」；没有驿站时用「取件」占位
            val (stationFull, short) = CaptureParser.composeStation(stationRaw.ifBlank { "取件" }, "")
            if (existing == null) {
                ParcelStore.add(ctx, stationFull, short, codeRaw, type, locker = lockerRaw, source = presetSource)
            } else {
                ParcelStore.update(ctx, existing.copy(station = stationFull, shortName = short, code = codeRaw, type = type, locker = lockerRaw))
            }
            toast(ctx, ctx.getString(if (existing == null) R.string.toast_added else R.string.toast_saved))
            onSaved()
        }
        if (existing == null && stationField.text.isNullOrBlank()) {
            // 新建时直接聚焦取件码并弹出键盘（驿站留空会使用「取件」占位）；有预设驿站时聚焦驿站
            if (presetCode.isBlank()) {
                codeField.requestFocus()
                sheet.showKeyboardOnOpen = true
            } else {
                stationField.requestFocus()
                sheet.showKeyboardOnOpen = true
            }
        }
        sheet.show()
    }
}
