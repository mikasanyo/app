# 应用更新检查 Skeleton

一个基于 **Gradle 8.11.1 + AGP 8.7.3 + JDK 17 + Kotlin 2.0.21 + Jetpack Compose** 的 Android 应用骨架。

启动时拉取远程版本清单；有新版本时，用户可以直接在应用内下载 APK 并看到下载进度，下载失败可改用浏览器打开备用地址（例如蓝奏云）。

## 技术栈

| 项目 | 版本 |
| --- | --- |
| Gradle | 8.11.1 |
| Android Gradle Plugin | 8.7.3 |
| JDK | 17 |
| Kotlin | 2.0.21 |
| Compose Compiler | Kotlin 2.0 Compose 插件 |
| Compose BOM | 2024.10.01 |
| compileSdk / targetSdk | 35 |
| minSdk | 24 |

## 功能行为

- 应用启动、`UpdateViewModel` 创建时自动请求一次版本清单。
- 远程 `latestVersionCode` 大于本机 `versionCode` 时弹窗。
- 本机版本低于 `minSupportedVersionCode` 时，标题变为“版本过旧”。
- 点击“下载更新”后在 App 内下载 APK，不跳转浏览器；弹窗显示实时进度、百分比和已下载大小。
- 下载完成后点击“安装更新”，通过 FileProvider 调起系统安装器。
- 下载失败、连接超时或 SHA-256 校验失败时，可以重试，也可以点击“浏览器下载”打开 `fallbackUrl`（例如蓝奏云分享页）。
- 点击“以后再说”会持久化记录当前跳过版本的 `versionCode`：
  - 下次启动仍会检查更新，但同一版本不再自动弹窗；
  - 首页仍保留更新卡片；
  - 点击“检查更新”或更新卡片时，即使已跳过也会正常显示弹窗；
  - 服务端发布更大的 `latestVersionCode` 后会重新自动弹窗。
- 自动检查失败时静默处理；手动检查失败时用 Snackbar 提示。
- 版本判断基于整数 `versionCode`，不解析语义化版本号。

### 关于“后台下载”

当前实现在 `ViewModel` 协程中下载，按返回键或切到后台不会中断；但如果系统杀掉 App 进程，下载会停止。若需要进程被回收后仍继续，需要接入 `WorkManager` 或 `DownloadManager`，并补齐通知/前台服务。

## 目录结构

```text
app-update-skeleton/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/appupdate/
│       │   ├── MainActivity.kt
│       │   ├── data/
│       │   │   ├── UpdateConfig.kt        # 清单 URL
│       │   │   ├── UpdateChecker.kt       # 拉取清单、解析、版本比较
│       │   │   ├── UpdateDownloader.kt    # APK 下载、进度、SHA-256 校验
│       │   │   ├── UpdateManifest.kt      # 数据模型
│       │   │   └── UpdatePreferences.kt   # 跳过版本持久化
│       │   ├── ui/
│       │   │   ├── AppUpdateScreen.kt     # 首页、进度条、更新/失败弹窗
│       │   │   ├── UpdateViewModel.kt     # 检查、下载、跳过状态
│       │   │   └── theme/
│       │   └── util/
│       │       ├── ApkInstaller.kt        # FileProvider + 安装未知来源权限
│       │       └── UrlOpener.kt           # 浏览器下载备用入口
│       ├── res/xml/file_paths.xml
│       └── res/
├── docs/update.json                       # 远程清单示例
├── gradle/libs.versions.toml
└── README.md
```

## 配置更新源

### 1. 清单地址

编辑：

`app/src/main/java/com/example/appupdate/data/UpdateConfig.kt`

```kotlin
object UpdateConfig {
    const val MANIFEST_URL = "https://你的域名/路径/update.json"
}
```

清单必须是 HTTPS，并禁止重定向到 HTTP。

### 2. 清单字段

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `latestVersionCode` | number | 是 | 最新整数 versionCode，必须大于 0 |
| `latestVersionName` | string | 否 | 弹窗显示的新版本号；缺省时使用 versionCode |
| `minSupportedVersionCode` | number | 否 | 最低支持版本，默认 0 |
| `downloadUrl` | string | 是 | 应用内下载的 APK 地址，必须是 HTTPS |
| `fallbackUrl` | string | 否 | 下载失败时用浏览器打开备用地址，可放蓝奏云分享页 |
| `sha256` | string | 否 | APK 的 SHA-256，64 位十六进制；建议填写，下载后自动校验 |
| `releaseNotes` | string | 否 | 更新说明，最多 2000 字符，可包含换行 |

```json
{
  "latestVersionCode": 4,
  "latestVersionName": "1.3.0",
  "minSupportedVersionCode": 1,
  "downloadUrl": "https://mikasanyo.github.io/app/app-update-skeleton-1.3.0-debug.apk",
  "fallbackUrl": "https://www.lanzou.com/",
  "sha256": "3805d262f285abcad586eb4e6359536d0fb7aef2d6ec66c7a5c374df68255024",
  "releaseNotes": "• 支持应用内下载\n• 下载失败可打开蓝奏云"
}
```

`fallbackUrl` 可以改成自己的蓝奏云分享链接；当前示例是蓝奏云首页。`sha256` 在重新构建 APK 后必须同步更新，否则应用会判定安装包校验失败。

### 3. 发布新版本时

1. 修改 `app/build.gradle.kts`：
   ```kotlin
   versionCode = 5
   versionName = "1.4.0"
   ```
2. 使用同一个签名证书构建 APK。
3. 上传 APK，计算 SHA-256 并更新清单中的 `latestVersionCode`、`downloadUrl`、`sha256`。

Windows 计算哈希：

```powershell
Get-FileHash .\app-release.apk -Algorithm SHA256
```

## 安装与签名

- 覆盖安装必须满足：相同 `applicationId`、相同签名、更高 `versionCode`。
- 测试时可以使用 debug APK，但不同电脑的 debug keystore 可能不同；正式发布必须固定 release keystore。
- 应用声明了 `REQUEST_INSTALL_PACKAGES`，首次安装时需要用户在系统设置里允许“安装未知应用”。
- 如果上架 Google Play，请使用 Play In-App Updates；自行下载 APK 安装可能违反商店政策。

## 构建

前置条件：

- JDK 17
- Android SDK Platform 35、Build-Tools 35

在项目根目录创建 `local.properties`（Android Studio 通常会自动生成），或设置 `ANDROID_HOME`：

```properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
```

构建 Debug APK：

```bash
./gradlew :app:assembleDebug
```

Windows：

```bat
gradlew.bat :app:assembleDebug
```

产物位于：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 更新检查的安全边界

- 清单和 APK 只允许 HTTPS，且限制重定向后仍为 HTTPS。
- 清单响应限制 64 KiB，读取超时 8 秒；APK 下载连接超时 15 秒、读取超时 25 秒。
- APK 保存到应用内部 `cache/updates`，通过 `FileProvider` 临时授权给系统安装器，不需要申请存储权限。
- 可选 SHA-256 校验；下载失败会自动删除临时文件。
- 普通 App 无法静默安装，必须经过系统安装确认。
- 系统安装器会校验签名，因此不能覆盖安装不同签名的 APK。
