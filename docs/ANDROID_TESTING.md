# Android testing

ClashMod uses three levels of checks. Unit tests cover logic without launching Android. Instrumented smoke tests install the Alpha build on an emulator, launch it, visit all four main tabs, and verify the language setting entry. GitHub Actions runs that smoke test against a phone-sized and a tablet-sized virtual device.

## Run checks in Codespaces

Codespaces does not have a repository-specific dev container yet. Before running Gradle, the Codespace needs the same toolchain used by CI, including JDK 21, Android SDK platform 35, NDK 28.2.13676358, CMake 3.22.1, and the project's patched Go toolchain. The checked-in workflow contains the setup steps for those dependencies. Once they are available, open a terminal at the repository root and run:

```bash
./gradlew --no-daemon :app:testAlphaDebugUnitTest :design:testAlphaDebugUnitTest
```

To try the instrumented test inside a Codespace, first check whether the Codespace exposes KVM and an Android emulator is installed:

```bash
emulator -accel-check
adb devices
```

If a booted emulator is listed by `adb`, run:

```bash
./gradlew --no-daemon :app:connectedAlphaDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.deviceClass=phone
```

Codespaces instances do not have a documented, uniform KVM guarantee. Emulator startup and speed therefore depend on the selected Codespace host and development-container setup. The phone/tablet GitHub Actions workflow is the repeatable emulator check. From the repository's GitHub Actions page, run **Android UI Tests** with `workflow_dispatch`, or open a pull request to run it automatically.

## Scope and limits

The tablet virtual device checks large-screen startup, navigation, and visibility of the language setting. It does not prove compatibility with every tablet manufacturer, aspect ratio, Android release, stylus, foldable posture, VPN implementation, or OEM power policy. VPN and subscription tests must use isolated fixtures and should not use personal subscriptions or credentials. Real tablet acceptance remains a separate step.
