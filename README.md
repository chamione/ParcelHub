<div align="center">

<h1>ParcelHub</h1>

<p><strong>纯本地的 Android 取件码聚合 App</strong>：把淘宝、拼多多、京东、抖音、快手、得物里的驿站取件码与门店取餐码，收拢到一个不联网的页面里。</p>

<p>
<img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
<img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.0.21">
<img src="https://img.shields.io/badge/network-none-15694B" alt="No network permission">
<a href="https://github.com/chamione/ParcelHub/releases/latest"><img src="https://img.shields.io/github/v/release/chamione/ParcelHub?color=B8561F&label=release" alt="Latest release"></a>
<a href="LICENSE"><img src="https://img.shields.io/github/license/chamione/ParcelHub?color=4D6A8A" alt="License: Apache-2.0"></a>
</p>

<p>
<a href="https://github.com/chamione/ParcelHub/releases/latest">下载最新版本</a> ·
<a href="#功能">功能</a> ·
<a href="#截图">截图</a> ·
<a href="#隐私与权限">隐私与权限</a> ·
<a href="#下载与安装">下载与安装</a> ·
<a href="#从源码构建">从源码构建</a> ·
<a href="#已知限制">已知限制</a>
</p>

</div>

ParcelHub 是一个纯本地的 Android 取件码聚合 App。底部只有 **待取 / 已取 / 统计** 三个标签，右下角悬浮的「＋ 添加」负责录入，设置中心从统计页右上角的齿轮进入。它不联网、不收集任何数据：取件码、统计和设置只保存在本机的 `SharedPreferences` 里，系统备份与设备迁移已关闭；文字识别和条码识别使用随 APK 内置的 ML Kit 离线模型，全程在本机完成。

## 功能

### 取件清单

- 悬浮的纸片胶囊导航：**待取 / 已取 / 统计**；顶部固定标题栏按状态栏高度留白，背后有「实底 + 下沿渐隐」的纸面遮罩，列表滚动时内容从标题下方柔和淡出。
- 参照快递面单的卡片：快递公司 + 类型标签、时间、取件地址、可选的「快递柜 / 货架」小胶囊；虚线撕线下方是牛皮纸色面单块上的大号特粗取件码。右侧状态圆圈点一下即可在待取 / 已取之间切换，卡片会压暗并把取件码面单换成浅灰底。
- **卡片滑动手势**：右滑把包裹标记为已取，左滑删除（滑动途中卡片抬起、背后露出对应的「已取」/「删除」操作色块，超过 30% 宽度或快速甩动即触发）；手势与右键保留的点击操作并存，垂直滚动不受影响。
- **全部 / 取件 / 取餐** 过滤标签；按时间正序 / 倒序；按来源平台筛选（淘宝、天猫、京东商城、拼多多、抖音、快手、得物、唯品会、小米有品、美团、饿了么，没有平台记录的归「其他」）。
- 多选模式：全选 / 取消全选，批量「标记为已取」「移回待取」「删除」（删除前有确认框）。
- 点卡片弹出操作面板：复制取件码、标记为已取 / 移回待取、编辑、删除。
- **撤回浮窗**：右滑 / 左滑、点状态圆圈或操作面板里改状态、删除之后，底部弹出 3 秒的撤回浮窗，显示刚才的结果与取件码：点「撤回」撤销（已取改回待取、删除的记录原位插回），**单击浮窗进入编辑页，双击取件码小框复制取件码**；停留在底部 3 秒后浮窗自动收起。

### 录入方式

- **粘贴短信文字（推荐）**：直接读取剪贴板里的快递短信，自动识别后逐条确认。
- **文字识别**：全屏编辑页。粘贴或输入短信原文后自动填入 7 个字段——取件码、快递公司、驿站 / 门店、取件地址、物流单号、手机号、短链接；手改过的字段不会被后续自动解析覆盖。
- **从相册选截图 / 截屏识别**：开启后，每次打开 App 自动读取最近一张新截图，用内置 ML Kit 中文 OCR 离线识别，结果逐张列出、可编辑后批量添加。
- **控制中心「截屏识别」磁贴**：在快捷设置点一下即可截取当前屏幕并识别，**图片只留在内存，不保存到相册**；需要先在系统无障碍设置里开启一次「ParcelHub 截屏识别」服务（Android 11+）。
- **扫一扫**：相机预览 + 四角取景框 + 动画扫描线，离线识别条码 / 二维码；是取件码就进入可编辑弹层，是网址则提供复制 / 关闭。
- **手动输入**：填写驿站、取件码、可选的快递柜 / 货架与类型。

### 取件码解析

- 纯 Kotlin 规则（`parser/` 分包不依赖 Android，可直接单元测试）：支持 `31-7-5190` 三段码、`12-3456` 两段码、关键词码、4 / 5 位纯数字与 `A128` 这类取餐码。
- 从取件码所在行向上回溯最多 8 行推断驿站 / 品牌 / 地址（遇到上一个取件码即停，不会串到上一张卡片）；处理 `【菜鸟驿站】` 括号名、品牌与地址去重、时间日期与首尾噪声标点清理。
- 只有「取件 / 取餐」两种类型：含「寄件 / 寄出 / 已寄 / 寄件码」的行会被跳过；五轮解析后去重。
- 短信解析同时按关键词识别来源平台并写入记录，供列表筛选与统计使用。

### 取件入口

- 首页固定展示「去各平台取件」：淘宝、拼多多、京东、抖音、快手、得物 6 个官方 App 图标入口（3 列 × 2 行）。
- 右上角二维码图标弹出「身份码」菜单：淘宝身份码、拼多多身份码。
- 直达顺序：已安装 App 的深链 → 拉起 App 首页（部分入口在深链失败后先尝试微信小程序：京东待取、拼多多身份码 / 待取）→ 对应的微信小程序 → 网页兜底 → 无法打开时给出提示；抖音 / 快手主 App 未安装时自动尝试极速版。
- 在「设置 → 入口与小组件」里可以隐藏 / 显示入口，并用 ↑ / ↓ 调整 6 个查询入口的顺序（可恢复默认）。

### 统计

- 总览圆环图：按快递公司 / 品牌分段，超过 8 段合并为「其他」；中心显示总件数与完成率。
- 三联面单数字卡（已取 / 待取 / 累计）与汇总卡（完成 N 件、待取 N 件、日均、取件最多的一天）。
- 取件热力图：最近 12 周 × 周一至周日，颜色越深当天取走越多。
- 每日已取柱状图（近 7 天 / 近 30 天 / 全部）与按类型（取件 / 取餐）占比。所有数字都在这台设备上计算。

### 未取件定时提醒

- 每天到点检查本机是否还有待取记录，有才发一条本地通知（点通知打开 ParcelHub）。
- 平时（默认 18:00）与休假（默认 10:00）两种模式，各自保存提醒时间；用分段控件切换，点时间行用系统时间选择器修改。
- 基于 `AlarmManager.setAndAllowWhileIdle`，不申请精确闹钟权限；每次触发后自动安排下一天，设备重启 / 时间或时区变化后自动恢复。

### 桌面小组件

- 4×2 的暖橙 → 玫红渐变卡片：星期、今日新增件数、最多两行待取 `【简称】取件码`（可选显示地址）、「还有 N 件待取」与「打开 ParcelHub」按钮。
- 设置页用同一份 `widget_layout.xml` 实时预览，可开关是否显示待取件与地址；记录变化后自动刷新。

### 外观与卡片

- 浅色 / 深色 / 跟随系统三套完整调色板；切换后设置页即时换肤，回到主界面时重建并保留当前标签页。
- 取件码展示风格三选一：默认 / 自定义名称 / 柔和。
- 卡片信息逐项开关：显示取件地址、显示快递公司、显示快递柜·货架（「完整信息」一键全开 / 全关，取件码永远显示），附带实时「效果预览」。

### 设置中心

- 入口只有一个：统计页右上角的齿轮。独立的不透明 `SettingsActivity`，整页从右侧滑入 / 滑出，返回键逐级退栈。
- 首页两张快捷卡片（外观、截屏识别）+ 五个分组二级页：识别与录入、外观与卡片、取件提醒、入口与小组件、数据与关于。

## 截图

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home-light.png" width="230" alt="待取列表（浅色）"><br><sub>待取列表 · 浅色</sub></td>
    <td align="center"><img src="docs/screenshots/stats-light.png" width="230" alt="统计（浅色）"><br><sub>统计 · 浅色</sub></td>
    <td align="center"><img src="docs/screenshots/add-menu-light.png" width="230" alt="添加取件码"><br><sub>＋ 添加取件码</sub></td>
    <td align="center"><img src="docs/screenshots/appearance-light.png" width="230" alt="外观与卡片"><br><sub>外观与卡片</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/home-dark.png" width="230" alt="待取列表（深色）"><br><sub>待取列表 · 深色</sub></td>
    <td align="center"><img src="docs/screenshots/stats-dark.png" width="230" alt="统计（深色）"><br><sub>统计 · 深色</sub></td>
    <td align="center"><img src="docs/screenshots/settings-dark.png" width="230" alt="设置中心（深色）"><br><sub>设置中心 · 深色</sub></td>
    <td align="center"><img src="docs/screenshots/recognize-dark.png" width="230" alt="文字识别（深色）"><br><sub>文字识别 · 深色</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/swipe-delete-light.png" width="230" alt="左滑删除"><br><sub>左滑删除 · 浅色</sub></td>
    <td align="center"><img src="docs/screenshots/swipe-undo-light.png" width="230" alt="撤回浮窗"><br><sub>右滑已取后的撤回浮窗</sub></td>
  </tr>
</table>
<p align="center"><img src="docs/screenshots/widget.png" width="300" alt="桌面小组件"><br><sub>桌面小组件（4×2，暂无待取件的状态）</sub></p>

> 截图来自 Android 15 模拟器，其中的取件码与驿站均为模拟数据。

## 隐私与权限

ParcelHub 没有联网能力，也不收集任何数据。

| 项目 | 说明 |
| --- | --- |
| 网络 | 不声明 `INTERNET` 与 `ACCESS_NETWORK_STATE`。ML Kit 的清单默认带入这两个权限，已在 `AndroidManifest.xml` 中用 `tools:node="remove"` 剔除，并用 `aapt2 dump permissions` 校验过发布包 |
| 数据 | 取件记录、设置与统计保存在本机 `SharedPreferences`，卸载即清除；`allowBackup="false"`，`data_extraction_rules` 排除全部云备份与设备迁移 |
| 截屏 | 控制中心截屏得到的整屏位图只在内存中处理，不写入任何文件；无障碍服务配置为 `canRetrieveWindowContent="false"`，只调用系统的 `takeScreenshot`，不读取界面内容、不监听输入 |
| 第三方 SDK | 运行时依赖只有 ML Kit 离线识别库（中文 OCR、条码扫描），没有统计、广告或崩溃上报 SDK。ML Kit 的使用受其自身条款约束，其中个别组件会声明网络权限，本项目已将其从最终安装包中移除 |

可选权限全部按需申请，不开启对应功能就不会弹出权限框：

| 权限 | 用途 | 何时申请 |
| --- | --- | --- |
| `CAMERA` | 扫一扫识别条码 / 二维码 | 打开扫一扫时 |
| `READ_MEDIA_IMAGES`（Android 13+）/ `READ_EXTERNAL_STORAGE`（Android 12 及以下） | 截屏识别读取最近一张截图 | 开启截屏识别时 |
| `POST_NOTIFICATIONS` | 未取件定时提醒的本地通知 | 开启提醒时（Android 13+） |
| `RECEIVE_BOOT_COMPLETED` | 重启后恢复已开启的提醒 | 清单声明；未开启提醒时不会触发 |

## 设计语言

v1.4.3 起整体视觉以「包装纸 / 快递面单」为母题，颜色全部取自应用图标里的那只牛皮纸快递箱：**墨色（胶带）是唯一的主色，琥珀表示待取，松绿表示已取，牛皮纸标签色用来承载取件码**。界面全部是原生 View，颜色统一来自 `attrs.xml` 的 `ThemeOverlay.ParcelHub.Light / Dark` 与 `theme/Palette.kt`。

| 角色 | 浅色 | 深色 |
| --- | --- | --- |
| 墨色（主色 / 胶带） | `#16242D`（配琥珀字 `#FBB565`） | `#EDF1F6`（配深字 `#17242D`） |
| 纸面底 | `#F5F2ED → #EFEBE4` | `#141B21 → #0E1216` |
| 卡片 / 描边 | `#FFFEFB` / `#DCD7CF` | `#1B1E22` / `#2C3239` |
| 牛皮纸标签（取件码面单块） | `#F6EAD9` | `#2A2320` |
| 待取 | `#B8561F`（浅底 `#FBE7D8`） | `#EF8F57`（浅底 `#3A2A1D`） |
| 已取 | `#15694B`（浅底 `#DFF2E7`） | `#63C79A`（浅底 `#16302A`） |
| 危险 / 删除 | `#C4372C`（实底 `#C4372C`） | `#FF7B6E`（实底 `#B8554A`） |

- **形态**：面单卡片 20dp 圆角 + 1dp 细描边 + 极轻投影，卡片内小胶囊 8dp、分段控件 10dp、弹层 26dp；虚线撕线与牛皮纸面单块模拟快递面单；统计数字卡是一张三联面单，用 1dp 撕线分格；底部导航是带细描边的纸片胶囊；滑动卡片的「已取 / 删除」操作色块与撤回浮窗沿用同一套圆角与描边。
- **统计配色**：圆环图与来源筛选共用一组低饱和色板（墨蓝 `#1F4E79`、陶土橙 `#B8561F`、松绿 `#15694B`、葡萄紫 `#8A4FA8`、玫红 `#C2477A`、青 `#2A8A99`、赭金 `#D39A1E`、石板蓝 `#4D6A8A`，另有砖红 / 苔绿 / 蓝紫 / 石墨灰），超过 8 段合并为米灰「其他」`#B8B2A6`。
- **字体**：系统中文字体；页面标题 30sp 粗体，取件码 `sans-serif-black`、20–31sp 自动字号。

## 技术栈

- **语言与界面**：Kotlin 2.0.21 + 原生 Android View（全部界面用代码在 `ui/` 分包里构建，无 Compose、无 AppCompat）
- **SDK**：`minSdk 26` / `targetSdk 35` / `compileSdk 35`；`applicationId` 与 `namespace` 为 `com.parcelhub.app`；当前 `versionCode 8` / `versionName 1.4.3`
- **构建**：AGP 8.8.1、Gradle 8.10.2（通过 Wrapper，无需预装 Gradle）、JDK 17
- **离线识别**：ML Kit `text-recognition-chinese:16.0.1`（中文 OCR）与 `barcode-scanning:17.3.0`（条码扫描）。均为 bundled 版本，模型随 APK 打包，不依赖 Google Play 服务下载模型——这也是 APK 约 67 MB 的原因
- **测试**：JUnit 4.13.2，34 个单元测试覆盖解析、数据编解码、统计、入口排序、主题、提醒与滑动手势判定

## 项目结构

```
ParcelHub/
├── app/src/main/java/com/parcelhub/app/      63 个 Kotlin 源文件，按职责分包
│   ├── MainActivity.kt            主界面：待取 / 已取列表、筛选排序与多选、添加与卡片操作、OCR 与扫码结果处理
│   ├── MainActivityHooks.kt       设置页与主界面之间的一次性交还信号（外观重建 / 文字识别 / 扫码结果）
│   ├── data/                      数据层（纯 Kotlin + SharedPreferences）
│   │   ├── Parcel.kt              取件码模型与 v3 行格式编解码（兼容读取 v1 / v2）
│   │   ├── ParcelStore.kt         本机读写、批量 setTakenMany / deleteMany，每次变更后刷新小组件
│   │   ├── Prefs.kt               SharedPreferences 键、默认值与位掩码常量
│   │   └── StatsCalc.kt           统计纯函数：汇总、品牌计数、12 周热力图
│   ├── parser/                    文本解析（纯 Kotlin，无 Android 依赖）
│   │   ├── Candidate.kt           一条候选取件码
│   │   ├── CaptureParser.kt       取件码解析（5 轮规则 + 驿站上下文推断）
│   │   ├── SmsInfo.kt             短信 / 页面文字的完整取件信息
│   │   ├── SmsParser.kt           短信解析、字段映射与来源判断
│   │   └── Platforms.kt           来源平台关键词表
│   ├── theme/                     Palette 调色板 + ThemeManager 主题、展示风格与偏好读写
│   ├── capture/                   截屏识别：CaptureTileService（磁贴）、CaptureActivity（透明过渡页）、
│   │                              ScreenshotAccessibilityService、OcrEngine、ScreenshotWatcher
│   ├── scan/ScanActivity.kt       扫一扫：相机预览 + ML Kit 条码识别
│   ├── links/JumpManager.kt       入口深链 / 小程序 / 网页直达逻辑，隐藏与排序
│   ├── reminder/                  ReminderManager（定时与通知）+ ReminderReceiver（到点、开机、时间变化）
│   ├── widget/                    桌面小组件：WidgetViews（RemoteViews）、ParcelWidgetProvider、WidgetUpdater
│   └── ui/                        全部界面（原生 View，代码构建）
│       ├── Ui.kt / Extensions.kt / CommonViews.kt   公共绘制、布局扩展、小段标题与空状态
│       ├── component/             ToggleView 开关、Segmented 分段控件、DashedLine 虚线
│       ├── home/                  ParcelCard、CheckCircle、SwipeCard（右滑已取 / 左滑删除）、UndoBar（撤回浮窗）、
│       │                          SwipeRule（手势判定）、FloatingNav、HomeEntriesView、QrMenu
│       ├── sheet/                 BottomSheet 容器、SheetKit、AddMenuSheet、EditSheet、OcrResultSheet、
│       │                          SmsRecognizeSheet、InfoSheets
│       ├── stats/                 StatsView + RingChartView / HeatmapView / DailyBarChart / ChartColors
│       └── settings/              SettingsActivity + SettingsNavigator 页面栈 + SettingsHubPage 与 5 个 *SettingsPage
├── app/src/main/res/              颜色 / 文案 / 主题 / 图标 / 小组件布局（仅保留被引用的资源）
├── app/src/test/java/…            8 个测试文件、34 个单元测试
│   └── parser/ data/ links/ theme/ reminder/ ui/home/
├── docs/screenshots/              README 截图
├── tools/
│   ├── generate_assets.py         由 tools/icon_sources 生成启动图标与 6 个官方 App 图标
│   └── icon_sources/              图标源文件 PNG
├── gradle/wrapper/ + gradlew(.bat)  Gradle Wrapper 8.10.2
├── build.gradle.kts / settings.gradle.kts / gradle.properties / .gitignore
└── README.md
```

数据流一览：

```mermaid
flowchart LR
    A["粘贴短信文字"] --> SMS["SmsParser"]
    B["文字识别页（短信原文）"] --> SMS
    C["相册截图 / 控制中心截屏"] --> OCR["ML Kit 离线 OCR"] --> CP["CaptureParser"]
    D["扫一扫"] --> BAR["ML Kit 条码识别"] --> CP
    E["手动输入 / 编辑"] --> STORE
    SMS --> CP
    CP --> STORE[("ParcelStore · SharedPreferences")]
    STORE --> HOME["MainActivity：待取 / 已取 / 统计"]
    STORE --> WIDGET["桌面小组件"]
    STORE --> REMIND["未取件提醒"]
```

## 下载与安装

前往 [Releases](https://github.com/chamione/ParcelHub/releases) 下载最新 APK（当前为 [`ParcelHub-v1.4.3-debug.apk`](https://github.com/chamione/ParcelHub/releases/tag/v1.4.3)），或直接安装到已连接的设备：

```powershell
adb install -r ParcelHub-v1.4.3-debug.apk
```

- **系统要求**：Android 8.0（API 26）及以上；APK 内含 `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64` 原生库。
- **签名说明**：Release 中的 APK 使用 Android 调试密钥（debug 签名），适合个人安装体验，不适合正式分发。以后若换用 release 签名包，由于签名不同，需要先卸载 debug 包才能安装。
- **体积**：约 67 MB（69,763,945 字节），因为中文 OCR 与条码识别模型随包内置。
- **校验（SHA-256）**：

```text
f062c2bc1ce982cf42a5ed46dedac83530ccd14ca3f565b0850aaefd5c562b2a  ParcelHub-v1.4.3-debug.apk
```

## 从源码构建

需要：JDK 17、Android SDK（Platform 35 与 Build-Tools 35）。Gradle 由 Wrapper 提供（8.10.2），无需预装。

1. 克隆仓库：

   ```powershell
   git clone https://github.com/chamione/ParcelHub.git
   cd ParcelHub
   ```

2. 在项目根目录创建 `local.properties`（已被 `.gitignore` 忽略），写入 SDK 路径：

   ```properties
   sdk.dir=<你的 Android SDK 路径>
   ```

3. 让 Gradle 使用 JDK 17：设置环境变量 `JAVA_HOME`，或在用户级 `~/.gradle/gradle.properties` 里加一行 `org.gradle.java.home=<你的 JDK 17 路径>`（不随项目提交）。

4. 构建与测试：

   ```powershell
   .\gradlew.bat --no-daemon :app:assembleDebug
   .\gradlew.bat --no-daemon :app:testDebugUnitTest
   ```

   macOS / Linux 下把 `.\gradlew.bat` 换成 `./gradlew`。APK 产物在 `app\build\outputs\apk\debug\app-debug.apk`（debug 签名，约 67 MB）。

5. 安装到模拟器 / 真机：

   ```powershell
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

首次构建需要联网下载 Gradle 发行包与 ML Kit 依赖（几十 MB），之后可离线构建。正式分发前请用自己的 release keystore 签名；`keystore.properties` 与 `keystore/` 已在 `.gitignore` 中排除。若想重新生成图标资源，安装 Pillow 后运行 `python tools/generate_assets.py`（只读取 `tools/icon_sources/` 里的 PNG）。

## 已知限制

- **OCR 准确度取决于端侧模型**：不同 App 的截图排版差异较大，偶尔会把「驿站」误读成「降站」之类；识别结果会逐张列出、可直接修改，确认前建议核对驿站与地址。
- **扫一扫**：相机预览与条码识别代码已编译通过，但模拟器没有摄像头与真实条码，尚未做端到端验证，需要在真机上确认。
- **取件入口直达**：各平台的深链 scheme 可能随版本调整；模拟器上没有安装这些 App，只验证了「未安装时给出提示」以及淘宝入口的网页兜底。微信小程序（京东、拼多多）与抖音 / 快手极速版需要真机环境验证。
- **桌面小组件**：已在 Android 15 模拟器启动器上确认可渲染；点击跳转与各厂商启动器尚未逐一验证。
- **快递柜 / 货架**：数据模型里是可选字段，可在手动输入、编辑、OCR 结果弹层中填写；OCR 暂不会自动推断柜号。
- **控制中心截屏识别**：Android 11+ 可用，需要先在系统无障碍设置里开启一次服务，磁贴需手动从控制中心编辑页拖入；受 `FLAG_SECURE` 保护的页面（银行、支付等）截出来是空白；连续快速触发时系统有最短间隔限制。
- **未取件定时提醒**：`setAndAllowWhileIdle` 在省电 / 待机状态下可能延迟几分钟到几十分钟；部分厂商 ROM 的电池优化会限制后台广播，如收不到提醒请允许自启动或关闭电池优化。Android 13+ 需要通知权限。
- **输入法适配**：已在 Android 15 模拟器上验证底部弹层的键盘跟随、输入框滚动与自动聚焦；各厂商 ROM 的输入法高度 / 动画不同，个别机型若仍遮挡输入框，可先收起键盘再点输入框。
- **来源平台识别**：基于短信 / 截图 / 剪贴板 / 扫一扫文字中的关键词；手动输入与旧记录归入「其他」，同一品牌但文案里没有平台关键词时不会自动归类。

## 声明

- **参考对象**：早期需求中提供的参考 APK（取件快码 1.17）与几张同类产品截图，仅借鉴了「取件入口直达」的交互，以及版式、配色、信息层级与开关结构；品牌图标、启动图标、文案与整体实现均为 ParcelHub 自有。
- **商标与图标**：6 个「去各平台取件」图标取自各 App 在 Google Play / App Store 公开的商店图标，仅用于识别入口；淘宝、天猫、拼多多、京东、抖音、快手、得物、唯品会、微信、菜鸟等名称与图标归各自权利人所有，本项目与上述平台没有任何官方关联。
- **许可**：本项目以 [Apache License 2.0](LICENSE) 发布，可自由使用、修改与再分发（包括商用），但须保留许可证与版权声明，并保留涉及的文件改动说明；许可证不授予商标使用权，也不附带任何担保。许可证正文与版权归属见根目录的 [LICENSE](LICENSE) 文件。
