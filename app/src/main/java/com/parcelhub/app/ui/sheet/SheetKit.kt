package com.parcelhub.app.ui.sheet

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import com.parcelhub.app.R
import com.parcelhub.app.parser.CaptureParser
import com.parcelhub.app.theme.Palette
import com.parcelhub.app.ui.Ui
import com.parcelhub.app.ui.dp
import com.parcelhub.app.ui.margins
import com.parcelhub.app.ui.matchWidth
import com.parcelhub.app.ui.settings.toast
import com.parcelhub.app.ui.settings.tv
import com.parcelhub.app.ui.wrap

object SheetKit {
    fun typeLabel(type: CaptureParser.Type): String = when (type) {
        CaptureParser.Type.PICKUP -> "取件"
        CaptureParser.Type.FOOD -> "取餐"
    }

    internal fun toast(ctx: Context, text: CharSequence) {
        Toast.makeText(ctx.applicationContext, text, Toast.LENGTH_SHORT).show()
    }

    fun copyToClipboard(ctx: Context, label: String, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            toast(ctx, ctx.getString(R.string.toast_copied, text))
        }
    }

    /** 输入框：圆角浅底、无边框、单行；聚焦时有一圈主题色描边。 */
    fun field(
        ctx: Context,
        pal: Palette,
        hint: String,
        text: String = "",
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        imeAction: Int = EditorInfo.IME_ACTION_DONE,
        heightDp: Float = 54f,
    ): EditText {
        val e = EditText(ctx)
        e.hint = hint
        e.setText(text)
        e.inputType = inputType
        e.imeOptions = imeAction
        e.isSingleLine = true
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
        e.setTextColor(pal.textPrimary)
        e.setHintTextColor(pal.textTertiary)
        e.setBackground(Ui.inputBg(ctx, pal))
        e.setPadding(ctx.dp(16f), 0, ctx.dp(16f), 0)
        e.includeFontPadding = false
        e.layoutParams = ctx.matchWidth().also { it.height = ctx.dp(heightDp) }
        return e
    }

    fun confirm(
        activity: Activity,
        pal: Palette,
        title: String,
        message: String,
        okText: String,
        okColor: Int,
        onOk: () -> Unit,
    ) {
        val sheet = BottomSheet(activity, pal)
        sheet.title(title)
        sheet.paragraph(message)
        sheet.twoButtons(activity.getString(R.string.confirm_cancel), okText, okColor, onOk)
        sheet.show()
    }

    fun showLoading(activity: Activity, pal: Palette, text: String): android.app.Dialog {
        val ctx: Context = activity
        val d = android.app.Dialog(ctx, R.style.AppTheme_SheetDialog)
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL
        box.background = Ui.rounded(ctx, pal.sheet, 22f)
        box.setPadding(ctx.dp(22f), ctx.dp(18f), ctx.dp(26f), ctx.dp(18f))
        val pb = ProgressBar(ctx)
        box.addView(pb, LinearLayout.LayoutParams(ctx.dp(28f), ctx.dp(28f)))
        val t = Ui.tv(ctx, text, 15f, pal.textPrimary)
        box.addView(t, ctx.wrap().margins(ctx, start = 14f))
        val holder = android.widget.FrameLayout(ctx)
        holder.setPadding(ctx.dp(40f), 0, ctx.dp(40f), 0)
        holder.addView(box, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        d.setContentView(holder)
        d.setCancelable(false)
        d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        d.show()
        d.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        return d
    }
}
