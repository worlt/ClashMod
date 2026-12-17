# 项目来源与修改说明

ClashMod 基于 Clash Meta for Android 独立开发。公开仓库从清理后的源码快照开始，上游提交历史可在原仓库查阅。下表记录本次实现参考的固定版本，便于核对来源和后续合并上游修复。

| 项目 | 版本 | 在 ClashMod 中的用途 |
| --- | --- | --- |
| Clash Meta for Android（CMFA） | [`6e635124`，2026-11-18](https://github.com/MetaCubeX/ClashMetaForAndroid/commit/6e635124cc72f8c102b7e76d849c384deba28b3f) | Android 应用基础，保留源码署名和 GPL-3.0 许可证。 |
| Mihomo | [`0455d0d2`](https://github.com/MetaCubeX/mihomo/tree/0455d0d28c4526937380505153e65a843d8612e8) | 网络核心，以 Git 子模块引入。见[子模块定义](.gitmodules)和[核心许可证](https://github.com/MetaCubeX/mihomo/blob/0455d0d28c4526937380505153e65a843d8612e8/LICENSE)。 |
| Clash Verge Rev（CVR） | [`0ab23e89`](https://github.com/clash-verge-rev/clash-verge-rev/tree/0ab23e89596d5931b082b97c1d4331a2500e983e) | 参考其 GPL-3.0 源码中的备份布局、扩展处理顺序和默认脚本模板。Android 端使用 Kotlin 实现。 |
| SnakeYAML | [2.4](https://bitbucket.org/snakeyaml/snakeyaml) | 解析、比较和写出 YAML，使用 Apache License 2.0。见[依赖声明](app/build.gradle.kts)和[第三方声明](NOTICE)。 |

## 怎样核对上游版本？

当前采用的 CMFA 正式版基准为 `v2.11.37`，实际源码取自该版本之后的 `6e635124`，已包含热点 VPN 路由修复。2026-12-13 对比 CMFA `v2.11.38`（`da9ca868`），相差一次更新 Mihomo 子模块和 Go 依赖的提交。本次核对未合入该提交。

[更新检查](app/src/main/java/com/github/kr328/clash/update/CmfaUpdates.kt)按主版本、次版本、修订号逐段比较。完整采用新基准后，同步更新 `BASELINE`、`REVISION` 和本页来源表。仅挑选个别修复时，在此记录选取的提交，保留已完整采用的正式版编号。调整 ClashMod 自身版本号或点「确定」都不会改变 CMFA 基准。

## ClashMod 的修改

截至 2026-12-13，项目使用独立的应用名称、包名、启动图标和快捷设置图块。猫与 Wi-Fi 图案由维护者提供。关于页面会先展示应用信息，再异步加载版本号。

备份入口位于 ClashMod 的设置页。独立的[备份界面控制器](app/src/main/java/com/github/kr328/clash/BackupRestoreActivity.kt)负责文件选择和确认，[归档处理代码](app/src/main/java/com/github/kr328/clash/backup/CvrBackupArchive.kt)负责 ZIP、配置比较和恢复计划，[配置服务](service/src/main/java/com/github/kr328/clash/service/ProfileProcessor.kt)负责检查已有配置、写入和失败回滚。合并 CMFA 更新时，应核对设置入口、配置服务接口和持久化逻辑。

[GeoAssets](core/src/main/java/com/github/kr328/clash/core/GeoAssets.kt) 按需提供四份内置文件。Android 桥接层配合 [Go 构建覆盖文件](core/build.gradle.kts) 修改 Mihomo 的地理数据、资源和规则包读取逻辑，子模块保持原提交。原生库采用直接加载方式打包。

## 内置数据与署名

- IP Geolocation by [DB-IP](https://db-ip.com/). [IP to Country Lite](https://db-ip.com/db/download/ip-to-country-lite) 和 [IP to ASN Lite](https://db-ip.com/db/download/ip-to-asn-lite) 为 2026 年 12 月版，© DB-IP.com，按 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 授权。原 MMDB 解压后分别命名为 `geoip.metadb`、`ASN.mmdb`。国家和 ASN 网段另经转换生成 MRS 条目。DB-IP 未参与或背书本项目。
- `geosite.dat`、域名规则和部分命名服务网段取自 [MetaCubeX/meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat) 的 2026-12-12 下载快照。项目采用 GPL-3.0，原始资料保留各自条款。`BundleMRS.7z` 由本项目重新打包。详见[数据来源、校验与生成方法](docs/RULES.md)。
- 以上说明适用于安装包内的快照。配置指定的下载和更新可能使用其他来源。

## 网站测试图标

`design/src/main/res/drawable/cmod_site_*.xml` 由 [CVR 0ab23e89 的四份 SVG](https://github.com/clash-verge-rev/clash-verge-rev/tree/0ab23e89596d5931b082b97c1d4331a2500e983e/src/assets/image/test) 转为 Android 矢量图，沿用 GPL-3.0 声明，详见 NOTICE。Google、GitHub、YouTube 和 Apple 标识归各自权利人所有，不表示认可或合作。

## CVR 兼容性依据

- ZIP 布局和索引字段参考上游的 [backup.rs](https://github.com/clash-verge-rev/clash-verge-rev/blob/0ab23e89596d5931b082b97c1d4331a2500e983e/src-tauri/src/core/backup.rs) 与 [prfitem.rs](https://github.com/clash-verge-rev/clash-verge-rev/blob/0ab23e89596d5931b082b97c1d4331a2500e983e/src-tauri/src/config/prfitem.rs)。
- 规则、节点、分组、合并覆写及顶层键名处理参考 [clash-verge-config-render](https://github.com/clash-verge-rev/clash-verge-rev/tree/0ab23e89596d5931b082b97c1d4331a2500e983e/crates/clash-verge-config-render/src)。代码和测试中用于识别默认脚本的文本取自该模块的 `ITEM_SCRIPT` 常量。ClashMod 只比对模板内容，跳过自定义脚本。
- `clashmod_age_secret_key` 是 CMOD 在 [profiles.yaml](docs/backup/profiles.yaml) 中写入的私有字段。CVR 重新保存索引时可能丢弃它。依赖 AGE 解密的配置应另行保管密钥。

## Android 依赖与资源

[版本目录](gradle/libs.versions.toml)列出了 Android 组件的声明版本。各模块的构建文件决定用途，解析后的版本可能受传递依赖影响。

| 组件 | 用途 | 许可或条款 |
| --- | --- | --- |
| Kotlin、协程、序列化、AndroidX、Room、Material Components | 应用界面、异步任务和本地数据 | Apache-2.0 |
| [ZXing Core](https://github.com/zxing/zxing/tree/zxing-3.5.3) | 二维码生成 | Apache-2.0，附上游声明 |
| [K-AIDL](https://github.com/Kr328/kaidl)、[RikkaX Preference](https://github.com/RikkaApps/RikkaX) | 服务通信和跨进程偏好设置 | MIT |
| [Quickie](https://github.com/G00fY2/quickie/tree/1.11.0) | 扫码导入 | MIT |
| Google ML Kit Barcode Scanning | Quickie 引入的条码识别组件 | [ML Kit 服务条款与隐私说明](https://developers.google.cn/ml-kit/terms) |

第三方声明与授权文本见 [NOTICE](NOTICE)。Go 模块清单见[桥接层](core/src/main/golang/go.mod)和[核心构建模块](core/src/foss/golang/go.mod)。构建时下载的数据随上游发布更新，各数据集的来源见 [meta-rules-dat 项目说明](https://github.com/MetaCubeX/meta-rules-dat)。

## 许可与历史资料

ClashMod 依照 [GNU GPL 第 3 版](LICENSE) 分发。发布构建时请一并提供对应的修改源码、所用子模块版本、构建所需资料和适用的版权及许可声明。第三方组件沿用各自的许可证。上游项目名称用于说明来源和兼容性，ClashMod 由本项目维护者独立发布和支持。

以下文件保留 CMFA 基线时的原文。当前构建方式和数据处理说明见本项目的 [README](README.md) 与[隐私说明](PRIVACY_POLICY.md)。

- [CMFA 原始 README](docs/upstream/README-CMFA.md)
- [CMFA 原始贡献指南](docs/upstream/CONTRIBUTING-CMFA.md)
- [CMFA 原始隐私政策](docs/upstream/PRIVACY_POLICY-CMFA.md)
