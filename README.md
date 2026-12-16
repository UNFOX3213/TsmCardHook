# TsmCardHook

小米钱包（`com.miui.tsmclient`）交通卡卡面自定义的 LSPosed 模块。

通过拦截卡面加载链路，把自定义图片（960×606 PNG）注入到「双击电源键」弹出的交通卡卡片上，不改动 APK、不联网拉取。

## 功能

- 卡面替换：选择本地图片 → 相册式裁切（CanHub Android-Image-Cropper）→ 写入小米智能卡私有目录
- 本地卡面库：多张卡面直接预览、选择、删除
- 恢复默认：删除自定义卡面，回到官方 CDN 卡面
- 重启作用域：一键强停「小米智能卡 / 小米钱包」
- 界面：Jetpack Compose + Miuix（`top.yukonga.miuix.kmp`），三页横向滑动（模块 / 卡面 / 设置）

## 工作原理

目标应用卡面页为 `com.miui.tsmclient.ui.quick.DoubleClickActivity`，链路大致为：

```
CardStackAdapter.getView() → SlideView.g(CardInfo)
  → SlideView.c(Context, String url, int, boolean)
  → com.miui.tsmclient.util.h0.i(String)  // 返回自定义 GlideUrl 对象
  → Glide 加载
```

模块 hook `com.miui.tsmclient.util.h0.i(String)`，在 `after` 钩子里通过 `setResult(byte[])` 直接返回自定义图片字节，使 Glide 走 `ByteArrayLoader`：

- 仅当 `SlideView.c(...)` 执行期间（ThreadLocal 标记）才生效，避免影响其它 Glide 请求；
- 自定义图片位于 `/data/user/0/com.miui.tsmclient/files/custom_cardface.png`，不存在时不替换。

模块自身通过 root（KernelSU 的 `su -M`，即全局挂载命名空间）来读写该文件：

```
cp 选中卡面 → /data/user/0/com.miui.tsmclient/files/custom_cardface.png
chown nfc:nfc、chmod 644、chcon u:object_r:nfc_data_file:s0
am force-stop com.miui.tsmclient
```

## 环境要求

- Android 13+（实测 Android 16 / HyperOS，arm64）
- LSPosed（zygisk 版）已启用本模块，作用域勾选「小米智能卡」
- Root 管理器授权本模块（实测 KernelSU）
- 小米钱包 / 小米智能卡为系统应用（`/product/app/MITSMClient`）

## 构建

- Gradle 9.7.1、AGP 9.1.0、Kotlin/Compose 插件 2.4.20
- compileSdk 37.2（minor 2）、targetSdk 35、minSdk 33
- Xposed API 使用仓库内的 `libs/api-82.jar`（`compileOnly`）

```bash
ANDROID_HOME=/path/to/android-sdk gradle :app:assembleDebug
```

签名使用仓库内的 `debug.jks`（storePassword/keyPassword 均为 `android`，alias `k`），仅供测试。

## 卡面规格

- 960×606 PNG，页面以 centerCrop 显示，重要内容请放在画面中间；
- 裁剪页内置 960:606 固定比例与九宫格参考线。

## 免责声明

仅供学习与个人使用。修改系统应用数据存在风险，请自行备份；由此产生的一切后果由使用者承担。
