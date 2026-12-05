package com.example.appupdate.data

/**
 * 更新清单的 HTTPS 地址。
 *
 * 上线前请替换为你自己的地址，例如托管在对象存储、GitHub Pages 或自有服务器上的 JSON。
 * 清单格式见项目根目录的 docs/update.json。
 */
object UpdateConfig {
    const val MANIFEST_URL = "https://mikasanyo.github.io/app/update.json"
}
