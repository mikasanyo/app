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
├── .github/workflows/release.yml          # 打标签自动发版
├── scripts/generate_update_manifest.py    # 生成 update.json
├── docs/update.json                       # 清单格式示例（非线上数据源）
├── gradle/libs.versions.toml
└── README.md
```

## 配置更新源

### 1. 清单地址

清单默认就放在本仓库的 Release 里，代码里已经配好：

`app/src/main/java/com/example/appupdate/data/UpdateConfig.kt`

```kotlin
object UpdateConfig {
    const val MANIFEST_URL =
        "https://github.com/mikasanyo/app/releases/latest/download/update.json"
}
```

`releases/latest/download/` 是 GitHub 提供的固定地址，永远指向最新一个正式 Release，所以**这个常量不随版本变化**，换账号或换仓库时改一次就行。清单必须是 HTTPS，重定向后也必须仍是 HTTPS。

如果你想改用对象存储或自有域名托管清单，把这里换成对应地址即可，其余逻辑不用动。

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
  "downloadUrl": "https://github.com/mikasanyo/app/releases/download/v1.3.0/app-update-skeleton-1.3.0.apk",
  "fallbackUrl": "https://www.lanzou.com/",
  "sha256": "3805d262f285abcad586eb4e6359536d0fb7aef2d6ec66c7a5c374df68255024",
  "releaseNotes": "• 支持应用内下载\n• 下载失败可打开蓝奏云"
}
```

仓库里的 `docs/update.json` 只是**格式示例**，App 并不会去读它；线上真正生效的是 Release 里那份由工作流生成的 `update.json`。`fallbackUrl` 换成自己的蓝奏云分享页即可。`sha256` 在重新构建 APK 后必须同步更新，否则应用会判定安装包校验失败——用工作流发版可以避免这个坑。

### 3. 发布新版本时

已配置好 GitHub Actions，标准流程只有三步：

1. 改 `app/build.gradle.kts` 里的 `versionCode` 和 `versionName`，提交并推送。
2. 打一个和 `versionName` 一致的标签：
   ```bash
   git tag -a v1.4.0 -m "• 支持应用内下载"
   git push origin v1.4.0
   ```
3. 等 Actions 跑完。它会：
   - 校验标签和 `versionName` 是否一致（不一致直接失败）；
   - `assembleRelease` 构建 APK；
   - 计算 SHA-256；
   - 生成 `update.json`，`downloadUrl` 指向本次 Release 的 APK；
   - 建 Release 并上传 APK + `update.json` 两个文件。

更新说明取 `release-notes.md`（仓库根目录，可选）或标签注释，都没有时用「版本 x.y.z」。

**签名配置（必须做，否则覆盖安装会失败）**

在仓库 Settings → Secrets and variables → Actions 里加四个 secret：

| Secret | 内容 |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | keystore 文件的 base64（`base64 -w0 release.jks`） |
| `RELEASE_KEYSTORE_PASSWORD` | keystore 密码 |
| `RELEASE_KEY_ALIAS` | 别名 |
| `RELEASE_KEY_PASSWORD` | key 密码 |

没配这些 secret 时工作流仍能跑，但会退回 debug 签名，产物**无法覆盖安装**已有的正式包，只能手动卸载重装。

本地构建也可以放一个 `keystore.properties`（已加入 `.gitignore`）：

```properties
storeFile=release.jks
storePassword=***
keyAlias=release
keyPassword=***
```

**手动发版**（不用 Actions 时）

构建 APK 后，在 GitHub 页面上新建 Release、上传 APK，再把 `update.json` 作为第二个附件传上去即可，`downloadUrl` 写成 Release 的下载地址。Windows 算哈希：

```powershell
Get-FileHash .\app-release.apk -Algorithm SHA256
```

## 分发方式

**一个仓库就够，不需要拆两个。** 源码放仓库，APK 和 `update.json` 放 Release，各归其位。

为什么不把 APK 提交进仓库（包括用 GitHub Pages 托管）：

- APK 一旦 commit，即使之后删除也永久留在 Git 历史里，仓库越滚越大，clone 越来越慢；Git 对单文件超过 100 MB 直接拒绝。
- Pages 站点有 1 GB 总量和每月约 100 GB 带宽的软限制，且 CDN 缓存约 10 分钟，发版后清单可能延迟。
- APK 属于构建产物，本来就不该进版本控制，`.gitignore` 里的 `*.apk` 就是这个意思。

为什么用 Releases 而不是 Packages：

- Releases 面向「给人下载的成品文件」，任意文件类型、单文件上限 2 GiB、公开仓库下载流量不计费，还有更新说明和版本页。
- Packages 面向包管理器消费的依赖（npm / Maven / NuGet / Gradle / Docker 等），APK 不是任何一种包格式；而且 Packages 的读取通常要求认证，App 里匿名下载走不通。

一点现实提醒：GitHub 的 Release 下载在国内经常很慢甚至失败，所以 `fallbackUrl` 指向蓝奏云不是可选项。稳妥做法是主源用蓝奏云、Release 当镜像，或者反过来。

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
