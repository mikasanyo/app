#!/usr/bin/env python3
"""生成 Release 用的 update.json。

由 .github/workflows/release.yml 调用，不依赖第三方库。
输入全部来自环境变量，输出 dist/update.json。
"""

from __future__ import annotations

import json
import os
import sys
from pathlib import Path

MAX_RELEASE_NOTES = 2000


def env(name: str, default: str | None = None) -> str:
    value = os.environ.get(name, "").strip()
    if value:
        return value
    if default is not None:
        return default
    raise SystemExit(f"缺少必需的环境变量 {name}")


def main() -> int:
    repository = env("GITHUB_REPOSITORY")
    tag = env("TAG")
    version_code = int(env("VERSION_CODE"))
    version_name = env("VERSION_NAME")
    apk_name = env("APK_NAME")
    sha256 = env("SHA256").lower()
    min_supported = int(env("MIN_SUPPORTED_VERSION_CODE", "1"))
    fallback_url = env("FALLBACK_URL", "https://www.lanzou.com/")

    if version_code <= 0:
        raise SystemExit("versionCode 必须大于 0")
    if len(sha256) != 64:
        raise SystemExit(f"sha256 长度不对：{sha256!r}")

    notes_path = Path("dist/release-notes.md")
    notes = notes_path.read_text(encoding="utf-8").strip() if notes_path.exists() else ""
    if not notes:
        notes = f"版本 {version_name}"
    notes = notes[:MAX_RELEASE_NOTES]

    manifest = {
        "latestVersionCode": version_code,
        "latestVersionName": version_name,
        "minSupportedVersionCode": min_supported,
        "downloadUrl": f"https://github.com/{repository}/releases/download/{tag}/{apk_name}",
        "fallbackUrl": fallback_url,
        "sha256": sha256,
        "releaseNotes": notes,
    }

    out = Path("dist/update.json")
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    print(out.read_text(encoding="utf-8"))
    return 0


if __name__ == "__main__":
    sys.exit(main())