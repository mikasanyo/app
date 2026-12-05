package com.example.appupdate.data

/**
 * 更新清单的 HTTPS 地址。
 *
 * 默认指向本仓库最新 Release 里的 update.json 资源：
 * https://github.com/mikasanyo/app/releases/latest/download/update.json
 *
 * `releases/latest/download/` 是 GitHub 提供的固定地址，永远指向最新一个正式 Release，
 * 所以打包进 App 的这个常量不需要随版本变化。发布新版本时由 GitHub Actions 自动生成
 * update.json 并挂到 Release 上，清单地址保持不变。
 *
 * 如果你改用对象存储、自有服务器或 CDN 托管清单，把这里换成对应地址即可。
 * 清单格式见仓库根目录的 docs/update.json。
 */
object UpdateConfig {
    const val MANIFEST_URL =
        "https://github.com/mikasanyo/app/releases/latest/download/update.json"
}