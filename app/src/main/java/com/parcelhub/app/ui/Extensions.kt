package com.parcelhub.app.ui

import android.content.Context
import android.graphics.Typeface
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/** dp 转像素。 */
fun Context.dp(v: Float): Int = (v * resources.displayMetrics.density).roundToInt()

// ---------- 顶层扩展：布局参数快捷方式与文本字重 ----------

fun Context.matchWidth(): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

fun Context.wrap(): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)

fun LinearLayout.LayoutParams.margins(ctx: Context, top: Float = 0f, start: Float = 0f, end: Float = 0f, bottom: Float = 0f): LinearLayout.LayoutParams {
    topMargin = ctx.dp(top)
    leftMargin = ctx.dp(start)
    rightMargin = ctx.dp(end)
    bottomMargin = ctx.dp(bottom)
    return this
}

fun TextView.bold(): TextView {
    typeface = Typeface.create(typeface, Typeface.BOLD)
    return this
}

fun TextView.medium(): TextView {
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    return this
}
