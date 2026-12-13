# 备份文件对照表

在 **设置 → 备份与恢复 → 从文件恢复** 中直接选择原始 ZIP。下表中的链接打开带注释的虚构样例，方便对照预览里出现的文件名。每个路径都从 ZIP 根目录开始。

| 文件 | 用途 | CMOD 恢复时如何处理 |
| --- | --- | --- |
| [profiles.yaml](profiles.yaml) | 配置清单，记录名称、类型、文件名和当前选中的配置 | 必需。按 `items` 查找配置，以 `current` 关联对应的 `uid`。 |
| [profiles/demo.yaml](profiles/demo.yaml) | 清单中 `file: demo.yaml` 对应的主配置 | 读取配置内容并查重。真实文件名通常由应用生成。 |
| [config.yaml](config.yaml) | 通用覆写，例如运行模式和局域网访问开关 | 存在时合并手机支持的字段，预览会列出跳过的顶层字段。 |
| [verge.yaml](verge.yaml) | CVR 的桌面偏好，例如系统代理和虚拟网卡开关 | 仅在预览中列出。Android 使用本机的 VPN 设置。 |
| [dns_config.yaml](dns_config.yaml) | CVR 的独立 DNS 覆写 | 仅在预览中列出。主配置中的 `dns` 仍随配置导入。 |

CMOD 导出前三类内容。最后两项是 CVR 备份中可能出现的附加文件。这里的说明页只供阅读，手动打包时请把 `README.md` 留在 ZIP 外。

## 怎样看懂恢复预览？

- **发现内容相同的配置**。CMOD 比较合并扩展后的内容。可解析的 YAML 会忽略映射键的排列顺序，规则列表的顺序仍然重要。解析失败时改用统一换行符并去除末尾空白后的文本比较。
- **扩展处理失败**。查看失败的附件名。单个附件解析失败时会跳过该附件，主配置解析或合并输出失败时会回退到原始主配置。依赖这些修改时，请在确认前核对预览。
- **缺少索引或文件**。检查 ZIP 根目录是否直接包含 [profiles.yaml](profiles.yaml)，并核对每个 `file` 是否在 `profiles/` 下有同名文件。多套一层文件夹会改变路径。
- **包含不安全路径**。CMOD 接受 Windows 和 Unix 路径分隔符，会拒绝绝对路径、上级目录引用和规范化后重复的文件路径。请从原应用重新导出。

## 容量与敏感信息

导入时，ZIP 大小和解压后的文件总量分别上限为 128 MiB，最多 2,048 个条目。索引上限为 4 MiB，其余单个文件上限为 32 MiB。导出时，配置正文合计最多 120 MiB。

真实索引可能包含完整订阅地址和 AGE 私钥，配置或覆写也可能包含密码。请用虚构数据反馈问题。详见[隐私说明](../../PRIVACY_POLICY.md)。

[返回 ClashMod 首页](../../README.md) · [备份解析实现](../../app/src/main/java/com/github/kr328/clash/backup/CvrBackupArchive.kt) · [归档测试](../../app/src/test/java/com/github/kr328/clash/backup/CvrBackupArchiveTest.kt)

## 遇到相同配置怎么办？

CMOD 按配置内容查重。假设手机上已有一份「日常」，备份中有一份内容相同的「电脑常用」，恢复后只保留一份。你可以选 **全部保留现有名称**、**全部采用备份名称**，也可以 **逐个选择**。采用备份名称只会重命名手机上的已有配置，原来的订阅地址和更新间隔会保留。

备份内的重复项只导入第一份。同名但内容不同的配置可以同时存在。确认恢复后，支持的通用覆写会合入手机设置，冲突字段以备份为准。能匹配到备份中的当前配置时，CMOD 会选中它。

## 从 CVR 迁移时会发生什么？

| 备份内容 | CMOD 的处理方式 |
| --- | --- |
| 本地配置和远程订阅 | 读取 [profiles.yaml](profiles.yaml) 和 [profiles/ 下的主配置](profiles/demo.yaml)，支持 Windows 路径分隔符。订阅更新间隔少于 15 分钟时关闭自动更新。 |
| 配置关联的规则、节点、分组和合并覆写 | 先应用 `rules`、`proxies`、`groups`，再应用 `merge`。结果写进主配置，后续订阅更新可能覆盖这次合并。 |
| 关联的 JavaScript | 识别 CVR 默认模板并规范顶层键名。自定义脚本会列出并跳过，依赖脚本生成的内容需要另行处理。 |
| [config.yaml](config.yaml) | 合并支持的字段。Windows 控制管道 `external-controller-pipe` 和桌面 `tun` 覆写会跳过，手机端由 Android VPN 服务管理隧道。 |
| [verge.yaml](verge.yaml)、[dns_config.yaml](dns_config.yaml) | 跳过桌面偏好和独立 DNS 覆写。若电脑启用了额外的 DNS 设置，手机的域名解析结果可能有差异。 |

CMOD 按 CVR 的目录布局导出配置索引、主配置和通用覆写。请保留电脑上的原始备份，特别是需要保留独立扩展、脚本或桌面设置时。
