<div align="center">

<img src="app/src/main/ic_launcher-playstore.png" width="96" alt="ClashMod 图标">

# ClashMod

[![Android](https://img.shields.io/badge/Android-5.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/lollipop)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Mihomo](https://img.shields.io/badge/Core-Mihomo-2563EB)](https://github.com/MetaCubeX/mihomo)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

[简体中文](README.md) · [English](README.en.md)

[下载正式版 v1.0.3](https://github.com/worlt/ClashMod/releases/tag/v1.0.3) · [迁移指南](docs/backup/README.md) · [更新记录](CHANGELOG.md) · [隐私说明](PRIVACY_POLICY.md)

</div>

> **ClashMod 是基于 [Clash Meta for Android](https://github.com/MetaCubeX/ClashMetaForAndroid) 的独立 Android 客户端。** 正式版已发布，见 [GitHub Releases](https://github.com/worlt/ClashMod/releases/latest)。

## 网页原型

[打开网页原型](website/index.html) · [Android 下载](https://github.com/worlt/ClashMod/releases/latest)

**以下页面和图片均为网页原型，不是 Android 实机截图，画面使用虚构演示数据。实际功能与显示以 Android 实机为准。**

| 首页 · 网页原型 | 代理 · 网页原型 |
| --- | --- |
| ![ClashMod 网页原型首页，虚构数据](website/assets/screenshots/home.webp) | ![ClashMod 网页原型代理页，虚构数据](website/assets/screenshots/proxy.webp) |
| 配置 · 网页原型 | 设置 · 深色网页原型 |
| ![ClashMod 网页原型配置页，虚构数据](website/assets/screenshots/profiles.webp) | ![ClashMod 网页原型深色设置页，虚构数据](website/assets/screenshots/settings-dark.webp) |

ClashMod 使用 [Mihomo](https://github.com/MetaCubeX/mihomo) 核心。可管理本地配置和远程订阅、切换节点，并通过 Android VPN 服务设置分应用访问控制。使用前请自行准备可信的配置或订阅。项目不提供节点、订阅或代理服务。

## 安装

在 [Releases](https://github.com/worlt/ClashMod/releases) 下载一个 APK。多数近年的 Android 手机选 **`arm64-v8a`**。如果不确定设备架构，选 `universal`，文件会大一些。

| 设备 | 安装包标识 |
| --- | --- |
| 64 位 ARM 手机或平板 | `arm64-v8a` |
| 32 位 ARM 设备 | `armeabi-v7a` |
| Intel / AMD Android 设备或模拟器 | `x86_64` 或 `x86` |
| 架构未知 | `universal` |

最低系统版本为 Android 5.0（API 21）。正式版包名为 `app.clashmod.android`。升级前建议备份，使用相同签名的新版直接覆盖安装。Alpha 版使用独立包名，迁移时请先导出 ZIP。

发布页的 `SHA256SUMS.txt` 用于核对下载文件。正式版签名证书的 SHA-256 指纹如下。

```text
85333768bc15ceb0de7526894a7ae793198e46a307383675f3b4434118663d26
```

## 从电脑迁移配置

1. 在 [Clash Verge Rev](https://github.com/clash-verge-rev/clash-verge-rev)（CVR）中导出 ZIP，保留原件，将副本安全传到手机。已有 ClashMod 备份也可以直接使用。
2. 打开 **设置 → 备份与恢复 → 从文件恢复**，选择 ZIP，无需解压。
3. 在预览中检查新增、重复和跳过的项目。内容相同的配置只保留一份，名称可批量或逐个选择。确认后点 **恢复**。
4. 核对当前配置、规则和 DNS。需要备份手机上的配置时，在同一页面点 **备份到文件**。

恢复会将关联的规则、节点、分组和合并覆写写入主配置。后续订阅更新可能覆盖这些修改。自定义 JavaScript、桌面偏好和独立 DNS 覆写会跳过。详见[备份文件对照表与兼容范围](docs/backup/README.md)。

> **备份 ZIP 未加密**，可能包含完整订阅地址、节点凭据和 AGE 私钥。请妥善保管，勿上传到 Issue、公开网盘或聊天记录。反馈问题请使用[虚构样例](docs/backup/profiles/demo.yaml)。

## 离线规则与联网行为

- APK 内置 GeoIP、GeoSite、ASN 和 MRS 规则包。核心首次需要某份文件时才提取，多份配置共用。部分配置在导入或校验时就会读取规则。详见[规则数据与适用范围](docs/RULES.md)。
- 订阅更新、外部规则和 DNS 请求会访问配置指定的服务。扫码使用 Google ML Kit，系统备份也可能包含配置。请阅读[隐私说明](PRIVACY_POLICY.md)。
- **ClashMod 自身更新提醒默认开启**，打开首页时每天最多检查一次 GitHub。发现新版本后可打开发布页，或选择不再提醒。可在 **设置 → 应用 → ClashMod 更新提醒** 管理。应用不会自动下载或安装更新。**CMFA 上游更新提醒默认关闭**，可在同一设置页单独开启。

## 从源码构建

准备 Git、JDK 21、Android SDK 35、NDK、CMake 和 64 位 Go。Gradle Wrapper 固定为 8.10.2。用 PowerShell 执行以下命令，构建前确保 `ANDROID_HOME` 或 `local.properties` 中的 `sdk.dir` 指向 Android SDK。

```powershell
git clone --recurse-submodules https://github.com/worlt/ClashMod.git
cd ClashMod
.\gradlew.bat :app:assembleAlphaDebug
```

安装包位于 `app/build/outputs/apk/alpha/debug/`。如果下载的是 GitHub 自动打包的源码 ZIP，请改用带子模块的 Git 克隆取得固定版本的 Mihomo。测试和正式版构建见[贡献指南](CONTRIBUTING.md)。

## 许可与致谢

感谢 CMFA、Mihomo、CVR 和相关开源项目的贡献者。ClashMod 独立发布和维护，与上述项目无官方隶属或背书关系。项目名称、商标和标识的权利归各自权利人所有。

程序按 [GNU GPL 第 3 版](LICENSE) 分发，在许可证允许的范围内不提供担保。使用者应遵守所在地适用法律及服务条款。第三方代码和数据保留各自许可。IP Geolocation by [DB-IP](https://db-ip.com/)（[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)），数据转换说明见[规则来源](docs/RULES.md)。

[上游版本与修改](UPSTREAM.md) · [第三方声明](NOTICE) · [安全反馈](SECURITY.md) · [参与贡献](CONTRIBUTING.md)
