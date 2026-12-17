# 参与 ClashMod

## 反馈问题

疑似安全问题请先阅读[安全反馈](SECURITY.md)。

请写明设备型号、Android 版本、ClashMod 版本和安装包类型，以及操作步骤、预期结果和实际结果。遇到备份问题时，请补充备份来源、迁移方向、失败阶段和已脱敏的错误类型。

例如，“从 CVR 导入 ZIP，选择文件后进入预览，预计新增 2 个配置，实际只识别出 1 个。两个配置名称相同，内容不同。”

如需展示文件结构，请用虚构名称、`example.invalid` 和占位数据制作最小样例。请勿上传真实订阅、二维码、配置文件、备份 ZIP、密钥或完整日志。截图请先遮挡个人信息。详见[隐私说明](PRIVACY_POLICY.md)。

## 修改代码

- 用 Android Studio 或 IntelliJ IDEA 打开仓库，选择项目的代码风格。改动以用户目标为准，相关的界面、状态和交互可以合并完成。
- 优先把新增功能放在独立文件中，通过现有设置页和服务接口接入。涉及上游公共逻辑时，请说明影响范围，方便日后合并 CMFA 更新。
- 提交说明中写明做了什么、如何验证、哪些场景尚未验证。涉及存储、网络请求或导入导出时，请同步核对[隐私说明](PRIVACY_POLICY.md)。

## 构建与验证

按 [README](README.md) 准备开发环境。`local.properties` 存放本机路径，已加入 [Git 忽略列表](.gitignore)。在仓库根目录创建该文件后，将下面的示例路径换成本机的 SDK 安装目录。

```properties
sdk.dir=C:/Android/Sdk
```

1.0.0 的发布构建使用 JDK 21、64 位 Go 1.27.3 和 NDK `28.2.13676358`，后者通过 `local.properties` 中的 `ndk.version` 设置。默认包名前缀为 `app.clashmod.android`，可通过 `custom.application.id` 调整。正式版使用 `app.clashmod.android`。Alpha 默认追加 `.alpha`，保留该后缀可与正式版共存。

下面的命令仅在本次工作需要运行对应测试或生成安装包时使用。界面与文档改动无需默认构建或运行全量测试。

```powershell
.\gradlew.bat :app:testAlphaDebugUnitTest
.\gradlew.bat :app:assembleAlphaDebug
```

修改备份功能时，可复用[归档测试](app/src/test/java/com/github/kr328/clash/backup/CvrBackupArchiveTest.kt)中的虚构 ZIP。只检查本次改动涉及的行为。跨端恢复或联网检查不是普通界面改动的要求。仅修改文档时，检查 Markdown 结构和受影响的链接即可。

## 准备发布材料

核对[变更记录](CHANGELOG.md)、[上游来源](UPSTREAM.md)、[隐私说明](PRIVACY_POLICY.md)及[中文应用介绍](fastlane/metadata/android/zh-CN/full_description.txt)和[英文应用介绍](fastlane/metadata/android/en-US/full_description.txt)。发布包对应的源码应包含新增文件、构建脚本、子模块版本、许可证和署名。正式版采用 `metaRelease` 构建。将同一套 `release.keystore` 和 `signing.properties` 存在仓库外的受保护目录。后者需定义 `keystore.password`、`key.alias` 和 `key.password`。[构建脚本](build.gradle.kts)通过 `clashmod.signingDir` 选取签名目录。未提供签名配置时，正式版产物为未签名 APK。

```powershell
.\gradlew.bat "-Pclashmod.signingDir=$env:USERPROFILE/.android/ClashMod" :app:assembleMetaRelease
```

在 `app/build/outputs/apk/meta/release/` 中核对版本、包名与签名。同一应用后续升级需沿用该签名并递增 `versionCode`。

## 授权与署名

提交贡献表示你有权按本项目的 [GPL-3.0](LICENSE) 条款提供这些修改。请保留已有版权和许可声明，标注复用内容的来源及版本，并按需更新[上游说明](UPSTREAM.md)和[第三方声明](NOTICE)。请将本机路径、签名文件、凭据和个人配置留在仓库之外。
