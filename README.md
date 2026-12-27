# BlackBox / virtualApp

**Telegram - @ZENINXOP** · [Contact](https://t.me/ZENINXOP) · [YouTube](https://youtube.com/@ZENIN_XYT)

An Android app-cloning and sandbox virtualization project based on VirtualApp. Run and manage cloned applications inside a host app without root.

## What is in the current public version?

- **App cloning and management:** install, launch, update, and remove virtual apps, with split-APK detection and installation handling.
- **Virtual app environment:** virtual users, package and account services, process management, and file-path redirection.
- **Compatibility work:** Java and native fixes for modern Android, including Android 14 parsing, Android 15/16 framework handling, storage fallbacks, and text-input fixes.
- **Google-services integration:** copy available Google packages from the host device, recover APK signer certificates, and improve Google account/service initialization. Compatibility depends on the host's Google packages and the target app.
- **Updated interface:** searchable app selection, refreshed home screen and icons, and improved system-bar spacing.
- **Developer access:** Java/C++ source, ADB management commands, build configuration, and technical documentation.

**Current limits:** minimum Android 5.0; newer Android versions remain experimental. The native engine currently builds for **ARM64**. Xposed is disabled by default on Android 14+ and is not fully compatible. Some apps, ROMs, Google services, and hardware-backed integrity checks may not work. See [known issues](docs/KNOWN-ISSUES.md).

## Public source vs. paid edition

The paid edition is a separate enhanced package. Its additional source and fixes are not all included in this public repository.

| Area | Current public source | Paid edition |
| --- | --- | --- |
| Android compatibility | Core Android support with experimental Android 15/16 patches | Extended Android 5.0–17 compatibility and additional Android 15/16/17 fixes |
| Google services | Host-package integration and initial login/service fixes | Extended GMS, Google login, Play Services, Google Services Framework, and Play Store improvements |
| Engine improvements | Public package, process, user, account, and storage implementation | Additional compatibility work across these services, custom-ROM fixes, and performance optimizations |
| Source access | The source published in this repository | Complete enhanced ZCore/BlackBox source package |
| Support and updates | Public repository updates and issue reports | Direct developer support, application-specific compatibility fixes, and lifetime paid-edition updates |

For custom development, integration help, pricing, delivery details, and compatibility with your exact device/app, [contact @ZENINXOP](https://t.me/ZENINXOP). Confirm the required features before purchasing; Android-version coverage does not guarantee every app or device will work.

## Source and documentation

| Tool | Version |
| --- | --- |
| JDK | 17 |
| Android SDK | 36 for the app, 35 for the engine |
| Android NDK | 21.4.7075529 |
| Gradle / Android Gradle Plugin | 8.7 / 8.5.2 |

Build from source with `./gradlew assembleDebug` or `gradlew.bat assembleDebug` on Windows. APK builds are manual; a separately supplied APK can be added later.

[Build guide](docs/BUILD.md) · [Changelog](docs/CHANGELOG.md) · [Technical fixes](docs/FIXES.md) · [Architecture](docs/ARCHITECTURE.md)

## Contact and support

- **Telegram:** [@ZENINXOP](https://t.me/ZENINXOP)
- **YouTube:** [@ZENINXYT](https://youtube.com/@ZENIN_XYT)
- **Binance ID:** `1293884630`
- **TRX address · TRON / TRC20 network:** `TQdKLfdfvx2M259U6RGRvxSHsKcgEoMQrf`

For paid-edition orders, confirm the amount and payment asset with me on Telegram first.

[Apache License 2.0](LICENSE). Required upstream copyright, license, and attribution notices remain in the source.
