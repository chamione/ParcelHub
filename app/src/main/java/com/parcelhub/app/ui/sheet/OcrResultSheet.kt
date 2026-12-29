package com.parcelhub.app.ui.sheet

import android.app.Activity
import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.parcelhub.app.R
import com.parcelhub.app.data.Parcel
import com.parcelhub.app.data.ParcelStore
import com.parcelhub.app.parser.Candidate
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.bold
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.medium
import com.parcelhub.app.ui.settings.toast
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.wrap

object OcrResultSheet {
    private val TYPE_ORDER = listOf(CaptureParser.Type.PICKUP, CaptureParser.Type.FOOD)

    private fun toast(ctx: Context, text: CharSequence) = SheetKit.toast(ctx, text)

    /**
     * 识别结果弹层（剪贴板 / 相册截图 / 扫一扫 / 控制中心截屏共用）。
     * [detectedSource] 是识别出的来源平台（京东商城 / 天猫 / 小米有品…），添加时会写进记录的 source 字段，用于列表筛选。
     * [onRetry] 为 null 时不显示「重新识别」（例如控制中心截屏由调用方自己处理重试）。
     */
    fun show(
        activity: Activity,
        pal: Palette,
        candidates: List<Candidate>,
        source: String,
        onRetry: (() -> Unit)? = null,
        onManual: () -> Unit,
        detectedSource: String = "",
        onDismiss: (() -> Unit)? = null,
        onAdded: () -> Unit,
    ) {
        val ctx: Context = activity
        val sheet = BottomSheet(ctx, pal)
        var dismissedByButton = false
        if (onDismiss != null) {
            sheet.dialog.setOnDismissListener {
                if (!dismissedByButton) onDismiss()
            }
        }
        if (candidates.isEmpty()) {
            sheet.title(ctx.getString(R.string.ocr_result_title), ctx.getString(R.string.ocr_result_empty))
            if (onRetry != null) {
                sheet.actionButton(ctx.getString(R.string.ocr_retry), primary = false) {
                    dismissedByButton = true
                    sheet.dialog.dismiss()
                    onRetry()
                }
            }
            sheet.actionButton(ctx.getString(R.string.action_text_add), primary = true) {
                dismissedByButton = true
                sheet.dialog.dismiss()
                onManual()
            }
            sheet.show()
            return
        }
        sheet.title(ctx.getString(R.string.ocr_result_title), ctx.getString(R.string.parse_pickup, candidates.size) + " · " + source)

        data class Row(val station: EditText, val code: EditText, val locker: EditText, val typeChip: TextView, val root: View, var type: CaptureParser.Type)
        val rows = ArrayList<Row>()

        fun refreshAddButton(btn: TextView, count: Int) {
            btn.text = ctx.getString(R.string.ocr_add_n, count)
        }

        val hintLine = Ui.tv(ctx, ctx.getString(R.string.ocr_result_hint), 12.5f, pal.textSecondary)
        hintLine.setLineSpacing(0f, 1.25f)
        sheet.content.addView(hintLine, ctx.matchWidth().margins(ctx, top = 12f))

        val listCol = LinearLayout(ctx)
        listCol.orientation = LinearLayout.VERTICAL
        sheet.content.addView(listCol, ctx.matchWidth().margins(ctx, top = 12f))
        lateinit var addBtn: TextView

        for (c in candidates) {
            val box = LinearLayout(ctx)
            box.orientation = LinearLayout.VERTICAL
            box.background = Ui.rounded(ctx, pal.card, 18f, 1f, pal.divider)
            box.setPadding(ctx.dp(12f), ctx.dp(12f), ctx.dp(12f), ctx.dp(12f))

            // 第一行：驿站（可编辑）
            val stationField = SheetKit.field(ctx, pal, ctx.getString(R.string.field_station_hint), c.station, heightDp = 48f, imeAction = EditorInfo.IME_ACTION_NEXT)
            stationField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            box.addView(stationField, ctx.matchWidth())

            // 第二行：取件码（可编辑）
            val codeField = SheetKit.field(ctx, pal, ctx.getString(R.string.field_code_hint), c.code, heightDp = 48f, imeAction = EditorInfo.IME_ACTION_NEXT)
            codeField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f)
            codeField.medium()
            box.addView(codeField, ctx.matchWidth().margins(ctx, top = 10f))

            // 第三行：快递柜 / 货架（可编辑，选填）
            val lockerField = SheetKit.field(ctx, pal, ctx.getString(R.string.field_locker_hint), "", heightDp = 48f)
            lockerField.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            box.addView(lockerField, ctx.matchWidth().margins(ctx, top = 10f))

            // 第四行：类型标签（点击在 取件 / 取餐 间切换）+ 删除
            val bottom = LinearLayout(ctx)
            bottom.orientation = LinearLayout.HORIZONTAL
            bottom.gravity = Gravity.CENTER_VERTICAL
            val typeChip = Ui.tv(ctx, SheetKit.typeLabel(c.type), 12.5f, pal.tagText, bold = true)
            typeChip.setPadding(ctx.dp(12f), ctx.dp(6f), ctx.dp(12f), ctx.dp(6f))
            typeChip.background = Ui.rounded(ctx, pal.tagBg, 9f)
            typeChip.isClickable = true
            bottom.addView(typeChip)
            val hint = Ui.tv(ctx, "点类型可切换", 12f, pal.textTertiary)
            bottom.addView(hint, ctx.wrap().margins(ctx, start = 10f))

            val row = Row(stationField, codeField, lockerField, typeChip, box, c.type)
            val remove = Ui.tv(ctx, ctx.getString(R.string.card_action_delete), 13f, pal.danger)
            remove.setPadding(ctx.dp(14f), ctx.dp(6f), ctx.dp(6f), ctx.dp(6f))
            remove.isClickable = true
            remove.setOnClickListener {
                rows.remove(row)
                listCol.removeView(box)
                if (rows.isEmpty()) {
                    sheet.dialog.dismiss()
                    onManual()
                } else {
                    refreshAddButton(addBtn, rows.size)
                }
            }
            bottom.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
            bottom.addView(remove)
            box.addView(bottom, ctx.matchWidth().margins(ctx, top = 10f))

            typeChip.setOnClickListener {
                val next = TYPE_ORDER[(TYPE_ORDER.indexOf(row.type) + 1) % TYPE_ORDER.size]
                row.type = next
                typeChip.text = SheetKit.typeLabel(next)
            }
            rows.add(row)
            listCol.addView(box, ctx.matchWidth().margins(ctx, top = if (rows.size == 1) 0f else 10f))
        }

        addBtn = sheet.actionButton(ctx.getString(R.string.ocr_add_n, rows.size), primary = true) {
            val items = ArrayList<Parcel>()
            for (r in rows) {
                val code = r.code.text.toString().trim()
                if (code.isEmpty()) continue
                val stationRaw = r.station.text.toString().trim().ifBlank { "取件" }
                val (full, short) = CaptureParser.composeStation(stationRaw, "")
                items.add(Parcel(0, full, short, code, r.type, false, 0L, 0L, r.locker.text.toString().trim(), detectedSource))
            }
            val added = ParcelStore.addAll(ctx, items)
            toast(ctx, ctx.getString(R.string.ocr_picked_added, added))
            dismissedByButton = true
            sheet.dialog.dismiss()
            onAdded()
        }
        sheet.show()
    }
}
