# TsmCardHook

小米钱包（`com.miui.tsmclient`，桌面名「小米智能卡」）**交通卡卡面自定义**的 LSPosed 模块。

双击电源键弹出的交通卡卡片，卡面来自小米 CDN。本模块在运行时拦截卡面的加载链路，把自选图片（960×606 PNG）直接喂给 Glide，从而在不改动 APK、不替换磁盘缓存的前提下换掉卡面；自带一个 Compose + Miuix 管理界面，可以选图、相册式裁切、多卡面管理和一键恢复默认。

## 下载

- 最新预构建 APK：仓库内 [`prebuilt/TsmCardHook-2.7.apk`](prebuilt/TsmCardHook-2.7.apk)（release 构建，已签名，可直接安装）
- 也可以在 [Releases](../../releases) 页面下载对应版本
- 当前版本：**2.7**（versionCode 18），体积约 25 MB（Compose 依赖未压缩）

## 功能

| 功能 | 说明 |
| --- | --- |
| 卡面替换 | 选图 → 相册式裁切（960:606 固定比例）→ 写入小米智能卡私有目录 |
| 本地卡面库 | 多张卡面整图预览、点选切换、右上角删除 |
| 恢复默认 | 删除自定义卡面文件，回到官方 CDN 卡面 |
| 重启作用域 | 一键强停「小米智能卡 / 小米钱包」，让改动立刻生效 |
| 状态面板 | 模块激活状态、本地卡面数、卡面状态、系统/应用/Android/LSPosed 版本、机型 |
| 界面 | Jetpack Compose + Miuix（`top.yukonga.miuix.kmp` 0.9.4），三页横向滑动 + 底部导航，深浅色自适配 |

页面结构：**模块**（状态与信息分块，LazyColumn 可滚动）/ **卡面**（预览 + 应用卡面 + 恢复默认 + 本地卡面列表）/ **设置**（重启作用域 + 信息）。

## 工作原理

目标应用卡面页为 `com.miui.tsmclient.ui.quick.DoubleClickActivity`，加载链路大致是：

```
CardStackAdapter.getView() → SlideView.g(CardInfo)
  → SlideView.c(Context, String url, int, boolean)
  → com.miui.tsmclient.util.h0.i(String)    // 把 url 包成它自己的 GlideUrl
  → Glide.with(...).load(...) → ImageView
```

模块做两件事（`app/src/main/java/com/operit/tsmcardhook/MainHook.java`）：

1. hook `com.miui.tsmclient.ui.widget.SlideView#c(Context, String, int, boolean)`，用 `ThreadLocal` 标记「当前线程正在加载卡面」；
2. hook `com.miui.tsmclient.util.h0#i(String)`（静态，入参 `String`、返回 `Object`），在 `afterHookedMethod` 里把它要返回的 GlideUrl 对象直接换成自定义图片的 `byte[]`，Glide 于是走内置的 `ByteArrayLoader`，不再发起网络请求。

细节：

- 只有处于标记区间内、且传入 url 非空时才替换，避免影响应用内其它 Glide 请求；
- 自定义图片固定读 `/data/user/0/com.miui.tsmclient/files/custom_cardface.png`，文件不存在或读失败则不替换（回落到官方卡面）；
- LSPosed 日志里能看到 `[TsmCardHook] hooked slide=1 h0=1` 与 `[TsmCardHook] cardface => custom bytes, N B`；
- 之所以走「替换 Glide 输入」而不是「替换磁盘缓存」：后者会被应用重新拉取覆盖，也没法随选图即时更新。

模块自身以 root 身份操作目标文件（`CardFaceActivity.kt` 的 `su()`）：

```bash
/system/bin/su -M -c 'cp <选中的卡面> /data/user/0/com.miui.tsmclient/files/custom_cardface.png \
  && chown nfc:nfc <目标> && chmod 644 <目标> \
  && chcon u:object_r:nfc_data_file:s0 <目标>'
/system/bin/su -M -c 'am force-stop com.miui.tsmclient'
```

> `-M`（KernelSU 的 `--mount-master`，在全局挂载命名空间里执行）是必须的：不指定时 su 运行在模块自己的挂载命名空间，看不到 `/data/user/0/com.miui.tsmclient`，`cp` / `rm` 会静默失败（表现为「应用卡面失败」「恢复默认删不掉」）。

## 使用

1. 安装 APK，在 LSPosed 里启用本模块，作用域勾选 **小米智能卡**（`com.miui.tsmclient`），然后重启手机（或强停小米智能卡）。
2. 打开 Root 管理器（实测 KernelSU）授权本模块。
3. 打开「卡面替换」，切到 **卡面** 页：
   - 「选择图片」→ 系统选图 → 裁切页拖动/缩放/旋转/翻转 → 「完成」，图片会自动按 960×606 保存进本地卡面库并选中；
   - 点「应用卡面」写入目标文件并强停小米智能卡；
   - 双击电源键即可看到新卡面；
   - 想还原点「恢复默认」。

## 环境要求

- Android 13+（实测 Android 16 / HyperOS，arm64）
- LSPosed（zygisk 版）已启用本模块
- Root 管理器授权模块，且 `su` 支持 `-M`（KernelSU 已验证；Magisk 请自行确认）
- 小米钱包 / 小米智能卡为系统应用（`/product/app/MITSMClient`）

## 构建

- Gradle 9.7.1、AGP 9.1.0、Kotlin / Compose 插件 2.4.20
- `compileSdk = 37.2`（`minorApiLevel = 2`）、`targetSdk = 35`、`minSdk = 33`
- 依赖：`activity-compose` 1.13.0、`foundation` 1.12.1、`top.yukonga.miuix.kmp:miuix-ui / miuix-icons` 0.9.4、`com.vanniktech:android-image-cropper` 4.6.0（CanHub）
- Xposed API 用仓库内 `libs/api-82.jar`（`compileOnly`）
- 签名用仓库内 `debug.jks`（storePassword / keyPassword 均为 `android`，alias `k`），仅供测试

```bash
# 本地 SDK 路径写在 local.properties（sdk.dir=...）或用 ANDROID_HOME 指定
ANDROID_HOME=/path/to/android-sdk gradle :app:assembleDebug
ANDROID_HOME=/path/to/android-sdk gradle :app:assembleRelease
```

`gradle.properties` 里固定了两项：

- `android.enableResourceOptimizations=false`：AGP 9 的 `optimizeReleaseResources` 在此环境下产出为空，会让 release APK 丢掉 `AndroidManifest.xml` 与 `res/`（表现为 `apksigner` 报 `Missing AndroidManifest.xml`），关掉后正常；
- `android.suppressUnsupportedCompileSdk=37.2`：compiledSdk 高于 AGP 声明支持的版本。
- `app/build.gradle.kts` 里 `lint { checkReleaseBuilds = false }`，避免 release 构建时额外下载 lint 依赖。

踩坑记录：

- 在某些环境（无 x86_64 aapt2 执行能力、或 proot）下会报 `aapt2 Daemon startup failed`，可用 `android.aapt2FromMavenOverride=<sdk>/build-tools/<ver>/aapt2` 指到本地二进制；
- 覆盖安装时 `pm install` 直接读 `/sdcard/...` 可能因 SELinux fuse 上下文失败，先 `cp` 到 `/data/local/tmp/` 再 `chmod 644` 后安装即可。

## 目录结构

```
app/src/main/java/com/operit/tsmcardhook/
  MainHook.java          # Xposed 入口：hook SlideView / h0
  CardFaceActivity.kt    # 全部界面与 root 操作（Compose + Miuix）
app/src/main/assets/
  xposed_init           # 指向 com.operit.tsmcardhook.MainHook
app/src/main/res/
  drawable/ic_launcher_foreground.xml   # 自适应图标前景（白卡 + 灰底）
  mipmap-anydpi-v26/ic_launcher*.xml
  values/colors.xml                     # 图标背景 #4A4A4A
  drawable/ic_module_status_check.xml   # 首页状态卡矢量图
libs/api-82.jar          # Xposed API
prebuilt/                # 预构建 release APK
```

## 卡面规格

- 推荐 960×606 PNG（与官方一致）；
- 页面按 centerCrop 显示，重要内容请放在画面中间；
- 裁剪页内置 960:606 固定比例、九宫格参考线、旋转/翻转。

## 已知限制

- 依赖小米钱包具体的类名（`SlideView`、`util.h0`），应用更新后可能需要重新适配；
- 需要 root 才能写入小米智能卡的私有目录；
- 只作用于 `com.miui.tsmclient`，其他钱包/其它卡面场景不涉及；
- `su -M` 是 KernelSU 的参数，换用其它 root 方案时请确认对应写法。

## 更新日志

- **2.7** 未启用时状态卡改为红底红叉（样式对齐 GhostLock）；状态卡图标新增矢量叉
- **2.6** 状态卡改为读取 LSPosed 真实配置（`modules_config.db` 的 `enabled` / `scope`），不再写死「已激活」
- **2.5** 应用图标改为灰底（`#4A4A4A`）+ 白色卡片
- **2.4** 新增自适应应用图标
- **2.3** 修复「应用卡面 / 恢复默认」失效：`su` 改用 `-M`（全局挂载命名空间），并清理调试日志
- **2.1** 修复裁切页按钮消失（改用 `Theme.AppCompat.DayNight.DarkActionBar`，工具栏配色对齐深色）
- **2.0** 裁切改用 CanHub `android-image-cropper`，相册式交互
- **1.9** 本地卡面列表改整图预览；选图后进入裁切
- **1.8** `HorizontalPager` 横向滑动切页，底部导航同步
- **1.7** 页面切换动画
- **1.6** 首页信息加描边分块；修复首页无法滚动
- **1.5** 首页 5 项信息拆成独立 Card
- **1.4** 首页改 LazyColumn，整体可滚动
- **1.3** 去掉系统标题栏；底部三 Tab（模块/卡面/设置）
- **1.2** 去掉顶栏，右上角刷新 + 重启作用域
- **1.1** 迁到 Gradle + Compose + Miuix
- **1.0** 手工构建（javac + d8 + aapt2 + apksigner）打通 hook

## 免责声明

仅供学习与个人使用。修改系统应用数据存在风险，请自行备份；由此产生的一切后果由使用者承担。项目与小米公司无关。