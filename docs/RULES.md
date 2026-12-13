# 离线规则数据

[安装包中的四份数据](../rules)由构建脚本直接打包。导入、DNS、规则校验和运行时均可能触发提取。外部规则提供者、不同格式的数据库和订阅仍可能需要网络。自动更新或配置指定的来源可能替换本地数据。

## 1.0.0 采用的资料

- IP Geolocation by [DB-IP](https://db-ip.com/)，© DB-IP.com，使用 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)。2026 年 12 月的 [IP to Country Lite](https://db-ip.com/db/download/ip-to-country-lite) 和 [IP to ASN Lite](https://db-ip.com/db/download/ip-to-asn-lite) MMDB 解压后分别重命名为 `geoip.metadb` 和 `ASN.mmdb`。地区与 ASN 网段另经转换生成 MRS。数据来源不代表对本项目的背书。
- `geosite.dat` 和规则包中的域名、命名服务网段来自 [MetaCubeX/meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat) 的 2026-12-12 下载快照，见[生成流程](https://github.com/MetaCubeX/meta-rules-dat/blob/main/.github/workflows/run.yml)及其[来源说明](https://github.com/MetaCubeX/meta-rules-dat#readme)。公开版保留域名和选定的命名规则，重新生成国家与 ASN 条目。原包的 SHA-256 为 `ebe43484a4b6fbc8f8d77553ef31a5e8c1aab34a306373d5465225c3eac281ff`。
- 不同数据库对地址归属的判断有差异。内置 GeoIP 数据库按国家或地区代码匹配。依赖服务商名称等扩展分类的配置，请核对相应的 MRS 规则或自行配置兼容数据库。`geo-lite` 中的 CN、JP 与本版完整分类使用同一数据源。

## 核对发行数据

```text
c9d3c3f57a9dc394e754094f5ff8d596857066efd4a5a862afe817bc97b98f66  ASN.mmdb
957d12fe5e1e376fd15e5a576a08bbcb59bce17ec4716fb85accb88d20c2eb35  BundleMRS.7z
83d74f5ddede7aa8a842e4025318f5428e06db969593a9210b92c80b17c09c1d  geoip.metadb
b4a0b15a3f66de28a7f8f6c7bc58e2009c2497b324e6ab853483613b286ce2b8  geosite.dat
```

## 重新生成规则包

常规构建不需要此步骤。更新数据时，先核对来源和许可，再使用支持 7zip 读写的 bsdtar 和 Go 执行转换。把上游 `BundleMRS.7z` 放在仓库根目录下的 `build` 目录，准备好 `rules` 中的两份 DB-IP 文件。以下命令只在 `build` 中生成候选文件。压缩工具和时间戳可能影响字节级结果。

```powershell
$root = (Get-Location).Path
tar -cf build/sites.tar '@build/BundleMRS.7z'
Set-Location core/src/foss/golang
go run -mod=readonly "$root/tools/rules.go" "$root/build/sites.tar" "$root/rules/geoip.metadb" "$root/rules/ASN.mmdb" "$root/build/offline.tar"
Set-Location $root
tar --format 7zip -cf build/candidate.7z '@build/offline.tar'
```

[转换程序](../tools/rules.go)复用固定版 Mihomo 的 IP 集合编码，按 MRS v1 写出规则。替换前请用核心核对域名、地区、ASN 和对应规则包条目，并同步更新此页、[项目来源](../UPSTREAM.md)和[第三方声明](../NOTICE)。
