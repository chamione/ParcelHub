package com.parcelhub.app.links

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.parcelhub.app.R
import com.parcelhub.app.data.Prefs
import com.parcelhub.app.ui.settings.toast

/**
 * 取件入口的直达逻辑：
 * - 身份码：淘宝、拼多多（右上角「身份码」弹出菜单）
 * - 查询快递：淘宝 / 拼多多 / 京东 / 抖音 / 快手 / 得物 待取（首页网格）
 *
 * 每个入口都按「优先唤起已安装的 App 深链 → 微信小程序 → 网页 → 提示无法打开」的顺序尝试，
 * 不依赖任何自有服务器，纯本地完成。
 */
object JumpManager {

    enum class Entry(
        val key: String,
        val titleRes: Int,
        val iconRes: Int,
        val subtitleRes: Int,
    ) {
        TAOBAO_CODE("taobao_code", R.string.entry_taobao_code, R.drawable.ic_app_taobao, R.string.sub_code),
        PDD_CODE("pdd_code", R.string.entry_pdd_code, R.drawable.ic_app_pinduoduo, R.string.sub_code),
        TAOBAO_PENDING("taobao_pending", R.string.entry_taobao_pending, R.drawable.ic_app_taobao, R.string.sub_package),
        PDD_PENDING("pdd_pending", R.string.entry_pdd_pending, R.drawable.ic_app_pinduoduo, R.string.sub_package),
        JD_PENDING("jd_pending", R.string.entry_jd_pending, R.drawable.ic_app_jd, R.string.sub_order),
        DOUYIN_PENDING("douyin_pending", R.string.entry_douyin_pending, R.drawable.ic_app_douyin, R.string.sub_order),
        KUAISHOU_PENDING("kuaishou_pending", R.string.entry_kuaishou_pending, R.drawable.ic_app_kuaishou, R.string.sub_order),
        DEWU_PENDING("dewu_pending", R.string.entry_dewu_pending, R.drawable.ic_app_dewu, R.string.sub_order),
    }

    /** 前 CODE_COUNT 个是身份码入口，其余是首页「查询快递」入口。 */
    const val CODE_COUNT = 2

    private const val PKG_TAOBAO = "com.taobao.taobao"
    private const val PKG_PDD = "com.xunmeng.pinduoduo"
    private const val PKG_JD = "com.jingdong.app.mall"
    private const val PKG_DOUYIN = "com.ss.android.ugc.aweme"
    private const val PKG_DOUYIN_LITE = "com.ss.android.ugc.aweme.lite"
    private const val PKG_KUAISHOU = "com.smile.gifmaker"
    private const val PKG_KUAISHOU_LITE = "com.kuaishou.nebula"
    private const val PKG_DEWU = "com.shizhuang.duapp"
    private const val PKG_WECHAT = "com.tencent.mm"

    private const val WEB_TAOBAO_CODE =
        "https://pages-fast.m.taobao.com/wow/z/uniapp/1011717/last-mile-fe/end-collect-platform/identity-code?x-ssr=true"
    private const val WEB_TAOBAO_PENDING =
        "https://pages-fast.m.taobao.com/wow/z/uniapp/1100333/last-mile-fe/m-end-school-tab/home"
    private const val WEB_PDD =
        "https://m.pinduoduo.net/mdkd/package?entry_source=18&extra_params=from_wx_jump%3D1&p_channel=0"
    private const val WEB_JD = "https://order.jd.com/center/list.action"
    private const val WEB_KUAISHOU =
        "https://app.kwaixiaodian.com/page/kwaishop-trade-order-list-app?layoutType=4&hyId=kwaishopOrder"
    private const val WEB_DEWU = "https://m.dewu.com/"

    private const val WEIXIN_MINI_JD = "weixin://dl/business/?appid=wx91d27dbf599dff74&path=pages/index/index"
    private const val WEIXIN_MINI_PDD = "weixin://dl/business/?appid=wx32540bd863b27570&path=pages/index/index"

    private const val TAOBAO_WRAP =
        "m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fpages-fast.m.taobao.com%2Fwow%2Fz%2Funiapp%2F"

    private val APP_URIS_TAOBAO_CODE = arrayOf(
        "taobao://$TAOBAO_WRAP" + "1011717%2Flast-mile-fe%2Fend-collect-platform%2Fidentity-code%3Fx-ssr%3Dtrue",
        "tbopen://$TAOBAO_WRAP" + "1011717%2Flast-mile-fe%2Fend-collect-platform%2Fidentity-code%3Fx-ssr%3Dtrue",
        "taobao://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fmarket.m.taobao.com%2Fapp%2Fcn-yz%2Fmulti-activity%2FauthCode.html",
        "tbopen://m.taobao.com/tbopen/index.html?h5Url=https%3A%2F%2Fmarket.m.taobao.com%2Fapp%2Fcn-yz%2Fmulti-activity%2FauthCode.html",
    )

    private val APP_URIS_TAOBAO_PENDING = arrayOf(
        "taobao://$TAOBAO_WRAP" + "1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome",
        "tbopen://$TAOBAO_WRAP" + "1100333%2Flast-mile-fe%2Fm-end-school-tab%2Fhome",
    )

    private val APP_URIS_PDD_CODE = arrayOf(
        "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11&refer_page_name=login&refer_page_sn=10169",
        "pinduoduo://com.xunmeng.pinduoduo/mdkd/package?tab=ID_CODE&entry_source=11",
        "pinduoduo://com.xunmeng.pinduoduo/mdkd/package",
    )

    private val APP_URIS_PDD_PENDING = arrayOf("pinduoduo://com.xunmeng.pinduoduo/mdkd/package")

    private val APP_URIS_JD = arrayOf(
        "openjd://virtual?params=%7B%22category%22%3A%22jump%22%2C%22des%22%3A%22orderlist%22%7D",
        "openjd://virtual?params=%7B%22category%22%3A%22jump%22%2C%22des%22%3A%22myJd%22%7D",
        "openjd://",
        "openapp.jdmobile://",
    )

    private val APP_URIS_DOUYIN_PENDING = arrayOf("snssdk1128://ecom_order_list", "snssdk1128://wallet")
    private val APP_URIS_DOUYIN_LITE_PENDING = arrayOf("snssdk2329://ecom_order_list", "snssdk2329://wallet")

    private val APP_URIS_KUAISHOU_PENDING = arrayOf(
        "kwai://webview?url=https%3A%2F%2Fapp.kwaixiaodian.com%2Fpage%2Fkwaishop-trade-order-list-app%3FlayoutType%3D4%26hyId%3DkwaishopOrder",
        "kwai://merchanthome",
        "kwai://mywallet",
        "kwai://",
    )

    private val APP_URIS_KUAISHOU_LITE_PENDING = arrayOf(
        "ksnebula://webview?url=https%3A%2F%2Fapp.kwaixiaodian.com%2Fpage%2Fkwaishop-trade-order-list-app%3FlayoutType%3D4%26hyId%3DkwaishopOrder",
        "ksnebula://merchanthome",
        "ksnebula://mywallet",
        "ksnebula://",
    )

    private val APP_URIS_DEWU_PENDING =
        arrayOf("dewuapp://m.dewu.com/router/order/buyer/orderList?tabId=0")

    fun fromKey(key: String?): Entry? {
        if (key == null) return null
        return Entry.values().firstOrNull { it.key == key }
    }

    /** 全部入口（身份码在前，查件在后）。 */
    fun allEntries(): List<Entry> = Entry.values().toList()

    /** 身份码入口：淘宝、拼多多（右上角弹出菜单里展示）。 */
    fun codeEntries(): List<Entry> = Entry.values().take(CODE_COUNT)

    /** 首页「查询快递」入口：六个平台的待取页（默认顺序）。 */
    fun queryEntries(): List<Entry> = Entry.values().drop(CODE_COUNT)

    // ---------- 首页「查询快递」入口的顺序（只保存在本机） ----------

    /** 解析保存的入口顺序（Entry.key 列表）；没有保存过或数据非法时按默认顺序，缺失项补在末尾。 */
    fun parseEntryOrder(raw: String?): List<Entry> {
        val queries = queryEntries()
        if (raw.isNullOrBlank()) return queries
        val result = ArrayList<Entry>()
        for (part in raw.split(",")) {
            val e = fromKey(part.trim()) ?: continue
            if (e in queries && e !in result) result.add(e)
        }
        for (e in queries) if (e !in result) result.add(e)
        return result
    }

    fun orderedEntries(context: Context): List<Entry> =
        parseEntryOrder(Prefs.sp(context).getString(Prefs.KEY_ENTRY_ORDER, null))

    fun setEntryOrder(context: Context, order: List<Entry>) {
        Prefs.sp(context).edit().putString(Prefs.KEY_ENTRY_ORDER, order.filter { it in queryEntries() }.joinToString(",") { it.key }).apply()
    }

    // ---------- 入口的隐藏 / 显示（「取件入口」弹层里长按切换，只保存在本机） ----------

    fun hiddenEntries(context: Context): Set<Entry> {
        val raw = Prefs.sp(context).getString(Prefs.KEY_HIDDEN_ENTRIES, "") ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { fromKey(it.trim()) }.toSet()
    }

    fun setEntryHidden(context: Context, entry: Entry, hidden: Boolean) {
        val current = hiddenEntries(context).toMutableSet()
        if (hidden) current.add(entry) else current.remove(entry)
        // 按 Entry 声明顺序保存，便于单元测试与比较
        val joined = allEntries().filter { it in current }.joinToString(",") { it.key }
        Prefs.sp(context).edit().putString(Prefs.KEY_HIDDEN_ENTRIES, joined).apply()
    }

    /** 首页「查询快递」实际显示的入口：按保存的顺序，去掉被隐藏的。 */
    fun visibleEntries(context: Context): List<Entry> {
        val hidden = hiddenEntries(context)
        return orderedEntries(context).filter { it !in hidden }
    }

    fun packageOf(entry: Entry): String = when (entry) {
        Entry.TAOBAO_CODE, Entry.TAOBAO_PENDING -> PKG_TAOBAO
        Entry.PDD_CODE, Entry.PDD_PENDING -> PKG_PDD
        Entry.JD_PENDING -> PKG_JD
        Entry.DOUYIN_PENDING -> PKG_DOUYIN
        Entry.KUAISHOU_PENDING -> PKG_KUAISHOU
        Entry.DEWU_PENDING -> PKG_DEWU
    }

    private fun appUrisOf(entry: Entry, pkg: String): Array<String> = when (entry) {
        Entry.TAOBAO_CODE -> APP_URIS_TAOBAO_CODE
        Entry.PDD_CODE -> APP_URIS_PDD_CODE
        Entry.JD_PENDING -> APP_URIS_JD
        Entry.TAOBAO_PENDING -> APP_URIS_TAOBAO_PENDING
        Entry.PDD_PENDING -> APP_URIS_PDD_PENDING
        Entry.DOUYIN_PENDING ->
            if (PKG_DOUYIN_LITE == pkg) APP_URIS_DOUYIN_LITE_PENDING else APP_URIS_DOUYIN_PENDING
        Entry.KUAISHOU_PENDING ->
            if (PKG_KUAISHOU_LITE == pkg) APP_URIS_KUAISHOU_LITE_PENDING else APP_URIS_KUAISHOU_PENDING
        Entry.DEWU_PENDING -> APP_URIS_DEWU_PENDING
    }

    private fun webOf(entry: Entry): String = when (entry) {
        Entry.TAOBAO_CODE -> WEB_TAOBAO_CODE
        Entry.PDD_CODE, Entry.PDD_PENDING -> WEB_PDD
        Entry.JD_PENDING -> WEB_JD
        Entry.TAOBAO_PENDING -> WEB_TAOBAO_PENDING
        Entry.DOUYIN_PENDING -> ""
        Entry.KUAISHOU_PENDING -> WEB_KUAISHOU
        Entry.DEWU_PENDING -> WEB_DEWU
    }

    private fun guideOf(context: Context, entry: Entry): String = when (entry) {
        Entry.TAOBAO_PENDING -> context.getString(R.string.guide_open_taobao_pending)
        Entry.PDD_PENDING -> context.getString(R.string.guide_open_pdd_pending)
        Entry.JD_PENDING -> context.getString(R.string.guide_open_jd_pending)
        Entry.DOUYIN_PENDING -> context.getString(R.string.guide_open_douyin)
        Entry.KUAISHOU_PENDING -> context.getString(R.string.guide_open_kuaishou)
        Entry.DEWU_PENDING -> context.getString(R.string.guide_open_dewu)
        Entry.TAOBAO_CODE, Entry.PDD_CODE -> ""
    }

    private fun hasMiniProgram(entry: Entry): Boolean = when (entry) {
        Entry.JD_PENDING, Entry.PDD_CODE, Entry.PDD_PENDING -> true
        else -> false
    }

    private fun miniProgramOf(entry: Entry): String = when (entry) {
        Entry.PDD_CODE, Entry.PDD_PENDING -> WEIXIN_MINI_PDD
        else -> WEIXIN_MINI_JD
    }

    private fun isInstalled(context: Context, pkg: String): Boolean {
        if (pkg.isEmpty()) return false
        return try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 打开某个入口。返回 true 表示已经成功拉起某个 App / 小程序 / 网页；
     * 返回 false 时已弹出「暂时无法打开…」提示。
     */
    fun jump(context: Context, entry: Entry): Boolean {
        var pkg = packageOf(entry)
        var installed = isInstalled(context, pkg)

        // 抖音 / 快手：主 App 未安装时尝试极速版
        if (!installed && entry == Entry.DOUYIN_PENDING && isInstalled(context, PKG_DOUYIN_LITE)) {
            pkg = PKG_DOUYIN_LITE
            installed = true
        }
        if (!installed && entry == Entry.KUAISHOU_PENDING && isInstalled(context, PKG_KUAISHOU_LITE)) {
            pkg = PKG_KUAISHOU_LITE
            installed = true
        }

        // 1) 已安装 App 的深链
        for (uri in appUrisOf(entry, pkg)) {
            if (tryOpen(context, uri, pkg)) {
                toast(context, guideOf(context, entry))
                return true
            }
        }

        // 2) 已安装 App：先试微信小程序，再拉起 App 首页
        if (installed) {
            if (hasMiniProgram(entry) && openMiniProgram(context, entry)) return true
            if (tryOpenInstalledApp(context, pkg)) {
                toast(context, guideOf(context, entry))
                return true
            }
        }

        // 3) 未安装 App：尝试对应的微信小程序
        if (openMiniProgram(context, entry)) return true

        // 4) 网页兜底
        val web = webOf(entry)
        if (web.isNotEmpty()) {
            if (installed && tryOpen(context, web, pkg)) return true
            if (tryOpen(context, web, null)) return true
        }

        toast(context, context.getString(R.string.toast_no_app, context.getString(entry.titleRes)))
        return false
    }

    private fun buildImplicit(uri: Uri, pkg: String?): Intent {
        val intent = Intent(Intent.ACTION_VIEW, uri)
        if (!pkg.isNullOrEmpty()) intent.setPackage(pkg)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return intent
    }

    private fun tryOpen(context: Context, uriString: String?, pkg: String?): Boolean {
        if (uriString.isNullOrEmpty()) return false
        try {
            val uri = Uri.parse(uriString)
            if (!pkg.isNullOrEmpty() && start(context, buildImplicit(uri, pkg))) return true
            if (start(context, buildImplicit(uri, null))) return true
            val resolved = context.packageManager.resolveActivity(buildImplicit(uri, pkg), 0)
            val activityInfo = resolved?.activityInfo
            if (activityInfo != null) {
                val intent = Intent(Intent.ACTION_VIEW, uri)
                intent.component = ComponentName(activityInfo.packageName, activityInfo.name)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                return start(context, intent)
            }
        } catch (_: RuntimeException) {
            // 部分 App 的 scheme 解析异常，直接尝试下一个候选
        }
        return false
    }

    private fun start(context: Context, intent: Intent): Boolean {
        return try {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun tryOpenInstalledApp(context: Context, pkg: String): Boolean {
        return try {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            start(context, launch)
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun openMiniProgram(context: Context, entry: Entry): Boolean {
        if (!hasMiniProgram(entry)) return false
        if (!isInstalled(context, PKG_WECHAT)) return false
        return tryOpen(context, miniProgramOf(entry), PKG_WECHAT)
    }

    private fun toast(context: Context, message: String?) {
        if (message.isNullOrEmpty()) return
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    }
}
