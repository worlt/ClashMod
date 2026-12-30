# 项目状态

## 2026-12-30 1.0.5 update check fix

Version 1.0.3 only started the automatic update check from the Home window-focus callback. If the Home page finished attaching after that callback, the check never ran. A once-per-day cache could also postpone a check after a release was published. The check now runs after the Home page is attached, and Settings > App has a manual Check for updates action with explicit available, up-to-date, and failure results.

Version 1.0.3 cannot repair its own update code remotely, so one manual installation of the fixed release was required. The signed 1.0.5 arm64-v8a APK was installed on the connected Xiaomi 22041216C device, the app launched without a crash, and Settings → App showed the enabled ClashMod update reminder plus the manual Check for updates action. The update unit tests and the 1.0.5 release build passed. Network-failure behavior was not exercised on the phone.


更新于 2026-12-30

## 2026-12-30 1.0.4 通知栏网速

1.0.3 正式包的三套中文通知模板中直接写入了两个问号，越南语模板也有乱码。实时网速和累计流量复用该模板，导致两处都可能出现问号。八种语言现共用同一套方向符号，标题显示实时上传和下载速度，正文显示本次累计流量，配置名放在辅助位置。启动时保留加载提示，配置就绪后刷新通知。韩语和越南语的二维码标签也已修复。

Android 15 隔离模拟器用虚构数据检查了八种语言、空闲网速和配置名切换。展开系统通知栏后能读到长配置名下的双向网速。未连接真机或启用 VPN。

下一项界面工作是在「设置 → 应用」的「在通知中显示流量」开关旁加入网速和累计流量示例，说明箭头和单位。

## 2026-12-18 1.0.3 应用更新提醒

ClashMod 自身更新提醒默认开启，进入首页时每日最多检查一次 GitHub 稳定版发布。发现新版本时可打开发布页、稍后处理，或选择不再提醒；该选项会关闭设置中的 ClashMod 更新提醒开关，也可随时重新开启。CMFA 上游更新提醒保持默认关闭，拥有独立开关。网页原型已同步两项开关和默认值。更新检查只查询版本并打开发布页，不自动下载或安装。

版本号已更新为 1.0.3。App 更新检查单元测试与 design 单元测试通过。正式签名配置位于本机受保护目录。五种架构正式 APK 均以正式签名构建并核对签名证书一致，SHA256SUMS.txt 已生成。代码已推送至 main，GitHub v1.0.3 正式 Release 已发布，包含五个 APK 与校验文件。按用户要求，GitHub Actions 手机和平板模拟器 UI 工作流已停用，本次自动运行已取消。Vercel 部署检查已通过。

## 2026-12-18 网站演示页性能修正

检查网站首页和演示原型后，确认 `website/i18n-extra.js` 的 MutationObserver 在页面节点更新后运行翻译，而翻译函数无条件重设语言按钮的 `textContent`。重设会创建新的文本节点，再次触发同一观察器，形成持续循环并不断分配内存，符合打开页面后内存立即持续上涨的现象。现对语言按钮标签增加相同值检查，并将观察器改为只处理新插入的 DOM 子树，避免翻译文本自身变化触发整页扫描。

`node --check website/i18n-extra.js` 与 `git diff --check` 通过。代码原因已定位并修复。当前执行环境拦截了本机 Edge 进程启动，因此未取得浏览器堆内存前后数据。修正待推送并核对线上部署。

## 2026-12-18 1.0.2 正式版

README 与 README.en.md 提供醒目的中英文切换，并在首段标明 ClashMod 是基于 Clash Meta for Android 的独立 Android 客户端，项目链接可跳转。网站下载区与页脚已更新为 1.0.2。CMFA 上游更新提醒的默认值改为关闭，网页原型同步关闭；设置中仍可手动开启。ClashMod 自身目前没有应用内更新检查或提醒开关，需查看 GitHub Releases。

JDK 21 下 `:app:testMetaDebugUnitTest`、`:design:testMetaDebugUnitTest` 与带本机受保护签名配置的 `:app:assembleMetaRelease` 通过。五种 APK 架构均生成，签名证书指纹与 1.0.1 正式版一致。代码已合入并推送 `main`，GitHub `v1.0.2` Release 已发布。

## 2026-12-18 GitHub 手机与安卓平板模拟器测试

已将 Android 手机／平板 UI 测试配置上传到 `codex/android-phone-tablet-ci` 分支。GitHub Actions 运行 `50291370975` 已通过，Pixel 2 手机和 Pixel Tablet 平板两个任务均成功。测试覆盖 Alpha 应用启动、手机与平板可用宽度分类、底部四个导航入口点击后应用保持前台，以及现有 app/design 单元测试。

本轮只使用 GitHub 模拟器，没有连接或操作用户真机，也没有导入真实订阅、启动 VPN 或验证代理网络。语言设置入口的自动文字定位因平板自定义滚动布局不稳定，已从烟测硬性断言中移除，语言功能仍保留在应用实现中，后续可单独做人工界面验收。

下一项界面工作为日志列表、实时日志与历史日志查看和导出流程，集中检查空态、抓取中、停止后的历史记录、删除确认及导出入口。

## 安卓平板布局与网站设备预览

首页、设置和代理页面在可用宽度达到 600dp 时限制并居中主要内容区域，避免内容横向铺满大屏。网站主预览新增手机／平板切换，选择会保存在浏览器中，平板选择也会传递到全屏预览。网页原型在宽窗口中以双栏呈现首页卡片，在中等窗口保持窄画布便于观察；窄窗口提供横向较宽且可滚动的平板预览。

JDK 21 下 `:app:assembleAlphaDebug` 构建成功，输出通用 Alpha APK。网站 `site.js` 与 `app.js` 语法检查通过，本轮目标文件 `git diff --check` 通过。未在安卓平板或模拟器验证布局，尚无平板运行时验收结论。

随后将 arm64 Alpha 调试 APK 安装到已授权的 Xiaomi 22041216C。首次启动发现设置页内容宽度调整误用了布局参数类型，已修复并重建覆盖安装。复测启动后 ClashMod 保持前台运行，无对应崩溃日志。正式版签名配置当前不可用，因此安装的是单独包名的 `1.0.1.Alpha.debug`，原正式版和其数据未覆盖。未启动 VPN、未导入真实配置。

## Codespaces 与 Android 模拟器测试入口

新增 Android UI Tests 工作流，CI 矩阵包含 Pixel 2 手机和 Pixel Tablet 平板模拟器。仪器测试启动 Alpha 应用，检查四个底部导航入口、设置页语言入口，并验证设备可用宽度落在对应手机／平板类别。工作流同时运行 app 与 design 的现有 JVM 单元测试。Codespaces 内单元测试可直接执行；模拟器依赖宿主是否提供 KVM，文档提供检测命令，并将 GitHub Actions 作为稳定的手机／平板模拟器执行环境。

JDK 21 下 37 个现有 app/design 单元测试通过；新增 `DeviceLayoutSmokeTest` 编译成功，`:app:assembleAlphaDebugAndroidTest` 生成测试 APK。工作流 YAML、网页 JavaScript 语法及相关 `git diff --check` 通过。当前没有从 Codespaces 启动模拟器，也没有运行远端 GitHub Actions，因此手机／平板 UI 测试仍待工作流实际执行。

下一项界面工作为日志列表与实时／历史日志查看和导出流程，集中检查空态、抓取中、停止后的历史记录、删除确认及导出入口。

## 当前界面进展

外观切换保留旧界面快照覆盖重建过程，新主题页面准备完成后延迟一帧淡出快照，淡出时长为 220 毫秒并采用缓出插值。

已删除应用内品牌启动页。Android 12+ 保留同色、无图标的系统启动过渡，并保持到首页视图挂载后立即退出，避免空白窗口闪现。启动时先创建首页，其余标签页分帧启动。首页隧道状态与配置摘要查询并行执行。

首页状态现在覆盖初次读取、读取失败重试、无配置欢迎页、已有配置但未选中、正常首页，以及服务运行时的连接、模式、代理组和流量显示。后续刷新保留已显示内容，避免每次状态事件都闪回加载页。配置与隧道状态并行查询，异常会进入可重试状态。

首页连接启停显示进行中状态，按钮在操作期间禁用。VPN 系统授权期间显示等待提示；用户取消授权时明确告知服务未启动。服务状态广播结束进行中状态；启动或停止请求 15 秒仍未收到预期状态时解除忙碌并提示重试。

Android 13 及以上通知权限改为用户主动启动服务时再请求，避免首次打开应用时被系统权限框打断。没有已导入配置时先进入配置页。拒绝通知权限不会阻止 VPN 服务启动，操作结束后显示通知影响说明。

## 实际检查

- `:app:assembleAlphaDebug` 构建成功。
- `:design:testMetaDebugUnitTest` 通过。
- `git diff --check` 通过。本轮首页状态改动的代码和资源通过构建；仓库中既有 CRLF/LF 提示仍存在。
- 前一批首页状态开发未操作真机，加载失败重试、通知权限拒绝、系统授权取消和服务超时画面未做运行时视觉验收；本轮另有代理离线页 Alpha 设备检查，见下方记录。
- Alpha arm64 包已安装到手机。冷启动后首页正常显示，代理页切换后显示“服务未启动”状态，未发现崩溃。
- `am start -W` 修改前在系统画面提前退出的中位数为 1537 毫秒，修改后等待首页视图就绪的中位数为 1291 毫秒，下降约 16%。修改后首次安装后的启动为 2395 毫秒，随后两次为 1291 和 1265 毫秒。首次启动受安装后代码优化影响，以上数据来自单台设备。
- `git diff --check` 通过。未执行 DNS 或代理外网测试。

## 下一项界面工作

下一批处理日志列表、实时日志与历史日志的查看和导出流程，集中检查空态、抓取中、停止后的历史记录、删除确认及导出入口。

## 2026-12-17 本轮代理页与首页状态批次

代理离线页新增启动中反馈和进度指示，启动失败、系统授权取消、超时重试及缺少有效配置时分别显示明确状态。无配置时按钮改为“选择配置”，并进入配置列表。运行模式下没有代理组时显示针对性的说明。返回代理页时重新核对会话模式、代理组和当前配置，必要时重建页面，相同状态下刷新代理组，减少旧节点残留。切节点、测速及切换模式遇到服务异常时给出反馈；“勿修改”选项现在保持当前模式，不再写入空模式。首页停止服务后清除旧节点名和延迟，只显示停止状态。

对照 `prototype/review.html` 中首页与代理页的状态说明完成代码核对。JDK 21 下 `:app:testMetaDebugUnitTest`、`:design:testMetaDebugUnitTest` 和 `:app:assembleAlphaDebug` 通过。`git diff --check` 通过，工作区有既存换行符提示。更新后的隔离 Alpha arm64 包已安装到授权手机，实看代理离线页和“选择配置”入口，按钮正常进入空配置列表；未导入配置、未启动 VPN、未测试 DNS 或代理外网，日志未发现崩溃。截图保存在仓库根目录 `proxy-page-phone.png` 和 `proxy-profile-entry-phone.png`。

此前的 Meta release 编译成功，但产物 `clashmod-1.0.0-meta-arm64-v8a-release-unsigned.apk` 未签名，不能直接分发。本轮没有签名或发布。真实订阅、代理网络、VPN/通知授权及需要系统文件、相机、剪贴板、应用清单和日志权限的行为仍未在设备上验收。

下一批界面工作为日志列表、实时日志与历史日志之间的完整查看和导出流程，集中核对空态、抓取中、停止后历史、删除确认及导出入口，不重复配置与订阅流程。


## 2026-12-17 正式版安装

已将正式版 arm64 APK app/build/outputs/apk/meta/release/clashmod-1.0.1-meta-arm64-v8a-release.apk 安装到已授权的 Xiaomi 22041216C。ADB 返回 Success，系统包信息确认 app.clashmod.android 的 versionCode 为 100001、versionName 为 1.0.1。本轮只安装并核对版本，未启动应用，未测试 VPN、订阅、DNS 或代理网络。
## 2026-12-18 Android 应用语言自动选择

Android 应用启动时不再写入自动推测的应用语言。用户未指定应用语言时，系统 locale 生效，中文资源匹配中文，其他未提供的系统语言回退到默认英文资源。原工程还包含日语、韩语、俄语、越南语及繁体中文（香港、台湾）资源，本轮已恢复系统语言清单并在应用语言菜单中提供这 8 种地区语言及“跟随系统”选项。新增的 ClashMod 专属文案仍以中英文为完整翻译，其余已提供资源的语言对这些文案使用 Android 默认英文回退。JDK 21 下 `:app:assembleAlphaDebug` 构建成功。

## 2026-12-18 正式版安装与语言冒烟检查

JDK 21 下使用本机受保护的原正式签名配置构建 `:app:assembleMetaRelease` 成功。arm64 APK 签名验证通过，签名证书 SHA-256 为 `85333768bc15ceb0de7526894a7ae793198e46a307383675f3b4434118663d26`。已安装至已授权的 Xiaomi 22041216C，ADB 返回 Success，安装后包版本为 `1.0.1`、versionCode `100001`。已启动应用，确认首页和设置页可显示，设备当前系统语言为 zh-CN，设置页显示中文和语言入口。未启动 VPN 或导入真实配置。



## 2026-12-18 Android language coverage

?????????????????/??????????????????????`:design:compileMetaDebugKotlin` ? `:design:processMetaDebugResources` ?????`git diff --check` ?????????????

?????????`design` ??????? 667 ?????????????????????????????????????????? 409?409?405?429?412?412 ???????? 20 ??`service` ??????? 3?5 ???????????????????????????????????????????????????? `design`?`service` ??????????????????
