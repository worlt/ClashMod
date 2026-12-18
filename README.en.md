<div align="center">

<img src="app/src/main/ic_launcher-playstore.png" width="96" alt="ClashMod icon">

# ClashMod

[![Android](https://img.shields.io/badge/Android-5.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/lollipop)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?logo=kotlin)](https://kotlinlang.org/)
[![Mihomo](https://img.shields.io/badge/Core-Mihomo-2563EB)](https://github.com/MetaCubeX/mihomo)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)

[简体中文](README.md) · [English](README.en.md)

[Stable v1.0.3](https://github.com/worlt/ClashMod/releases/tag/v1.0.3) · [Migration guide](docs/backup/README.md) · [Changelog](CHANGELOG.md) · [Privacy](PRIVACY_POLICY.md)

</div>

> **ClashMod is an independent Android client based on [Clash Meta for Android](https://github.com/MetaCubeX/ClashMetaForAndroid).** Stable releases are available on [GitHub Releases](https://github.com/worlt/ClashMod/releases/latest).

## Web prototype

[Open the interactive prototype](website/index.html) · [Download for Android](https://github.com/worlt/ClashMod/releases/latest)

The images below show the English website, not Android screenshots. The phone UI prototype on the website uses fictional sample data. The Android app may differ.

| Website introduction | App features | Download information |
| --- | --- | --- |
| ![ClashMod website introduction in English](website/assets/screenshots/website-intro-en.webp) | ![ClashMod app features in English](website/assets/screenshots/website-features-en.webp) | ![ClashMod download information in English](website/assets/screenshots/website-download-en.webp) |

ClashMod is powered by [Mihomo](https://github.com/MetaCubeX/mihomo). Manage local configurations and remote subscriptions, switch proxies, and control per-app routing through Android VPN. Bring your own trusted configuration or subscription. This project does not provide nodes, subscriptions, or proxy services.

## Install

Download an APK from [Releases](https://github.com/worlt/ClashMod/releases). Most recent Android phones use **`arm64-v8a`**. Choose `universal` if you are unsure of your device architecture.

| Device | APK architecture |
| --- | --- |
| 64-bit ARM phone or tablet | `arm64-v8a` |
| 32-bit ARM device | `armeabi-v7a` |
| Intel / AMD Android device or emulator | `x86_64` or `x86` |
| Unknown architecture | `universal` |

Android 5.0 (API 21) or later is required. The stable package ID is `app.clashmod.android`. Back up before upgrading. Stable releases signed with the same key can be installed over the existing app. Alpha builds use a separate package. Export a ZIP before migrating.

Use `SHA256SUMS.txt` on the release page to verify downloads. Stable signing certificate SHA-256:

```text
85333768bc15ceb0de7526894a7ae793198e46a307383675f3b4434118663d26
```

## Migrate a configuration from desktop

1. Export a ZIP from [Clash Verge Rev](https://github.com/clash-verge-rev/clash-verge-rev). Keep the original and securely transfer a copy to your phone. Existing ClashMod backups also work.
2. In the app, open **Settings → Backup and restore → Restore from file**, then select the ZIP without extracting it.
3. Review added, duplicate, and skipped items. Identical configurations are deduplicated. Rename entries individually or in a batch, then choose **Restore**.
4. Check the active configuration, rules, and DNS. Use **Back up to file** on the same page to save the phone's configurations.

Restore writes associated rules, proxies, groups, and merge overrides into the main configuration. A later subscription update may overwrite these changes. Custom JavaScript, desktop preferences, and standalone DNS overrides are skipped. See the [backup compatibility reference](docs/backup/README.md).

> **Backup ZIP files are not encrypted.** They may contain full subscription URLs, proxy credentials, and AGE private keys. Store them securely and never post them in issues, public drives, or chats. Use the [fictional sample](docs/backup/profiles/demo.yaml) when reporting problems.

## Offline rules and network behavior

- The APK bundles GeoIP, GeoSite, ASN, and MRS rule data. Files are extracted when first needed by the core and shared across configurations. Some configurations read rules during import or validation. See [rule data and coverage](docs/RULES.md).
- Subscription updates, external rules, and DNS requests connect to services specified by your configuration. QR scanning uses Google ML Kit. System backups may also contain configurations. Read the [privacy policy](PRIVACY_POLICY.md).
- **ClashMod update reminders are on by default** and check GitHub at most once a day when Home opens. You can open the release page or turn off reminders. Manage this at **Settings → App → ClashMod update reminders**. The app does not download or install updates automatically. **CMFA upstream reminders remain off by default** and have a separate switch on the same settings page.

## Build from source

Install Git, JDK 21, Android SDK 35, NDK, CMake, and 64-bit Go. The Gradle Wrapper is pinned to 8.10.2. In PowerShell, ensure `ANDROID_HOME` or `sdk.dir` in `local.properties` points to the Android SDK before building.

```powershell
git clone --recurse-submodules https://github.com/worlt/ClashMod.git
cd ClashMod
.\gradlew.bat :app:assembleAlphaDebug
```

The APK is under `app/build/outputs/apk/alpha/debug/`. If you downloaded GitHub's source ZIP, clone the repository with its submodules to obtain the pinned Mihomo version. See the [contribution guide](CONTRIBUTING.md) for tests and release builds.

## License and acknowledgements

Thanks to the contributors of CMFA, Mihomo, CVR, and other open-source projects. ClashMod is independently released and maintained and is not officially affiliated with or endorsed by these projects. Project names, trademarks, and logos belong to their respective owners.

ClashMod is distributed under the [GNU GPL version 3](LICENSE), without warranty as permitted by the license. Users are responsible for following applicable laws and service terms. Third-party code and data retain their respective licenses. IP Geolocation by [DB-IP](https://db-ip.com/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)); see [rule sources](docs/RULES.md) for conversion details.

[Upstream and modifications](UPSTREAM.md) · [Third-party notices](NOTICE) · [Security](SECURITY.md) · [Contributing](CONTRIBUTING.md)
