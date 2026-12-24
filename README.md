<!-- SEO Meta Keywords -->
<!-- assistive touch android, floating button android, accessibility menu, system monitor overlay, RAM monitor, storage monitor, network speed monitor -->

# Assistive Menu Tool

**A customizable floating accessibility button with a built-in System Monitor for Android.**

Assistive Menu Tool puts essential system actions one tap away. Move the floating button anywhere on screen, customize its appearance, and build a quick menu that fits the way you use your device.

> Open Source · No ads · No tracking · MIT License

<p align="center">
  <img src="docs/feature_graphic.jpg" width="100%" alt="Assistive Menu Tool - Floating Accessibility Button for Android" />
</p>

<p align="center">
  <a href="https://f-droid.org/packages/arfoxcode.joaohouto.assistivemenutool/">
    <img src="https://img.shields.io/badge/F--Droid-Available-1976D2?style=for-the-badge&logo=f-droid&logoColor=white" alt="Download on F-Droid" />
  </a>
  <a href="https://github.com/arfoxcode/assistive/releases/latest">
    <img src="https://img.shields.io/github/v/release/arfoxcode/assistive?style=for-the-badge&label=Latest%20Release" alt="Latest Release" />
  </a>
  <a href="LICENSE.md">
    <img src="https://img.shields.io/badge/License-MIT-green?style=for-the-badge" alt="MIT License" />
  </a>
</p>

---

## Overview

Assistive Menu Tool is a free, open-source Android app that displays a draggable floating button above other apps. Tap the button to open a customizable menu of system actions without relying on physical navigation buttons.

Useful for:
- One-handed navigation and quick access to system controls.
- Devices with damaged or hard-to-reach hardware buttons.
- Accessibility workflows.
- Users who want a configurable floating shortcut menu.

## Redesigned app interface

The app settings are organized into three dedicated pages, accessible through a bottom navigation bar. Each page has its own content instead of placing every setting in one long screen.

### Home

- Service status and a switch to start or stop the floating service.
- Permission status for Display over other apps and Accessibility service.
- Battery optimization and Device Administrator status, with shortcuts to the relevant Android settings.

### Customize

- Button shape: Circle or Rounded.
- Background, dot, and border colors.
- Optional border and two-color gradient backgrounds.
- Icon modes: Dot, Preset, and Custom image.
- Idle animation styles: None, Pulse, Breathing, Bounce, and Glow.
- Menu appearance: Follow System, Dark, Light, or Custom.
- Popup menu slots and Favorite Apps.
- System Monitor appearance and theme controls.

### Settings

- App appearance: System, Daylight, or Midnight.
- Floating button opacity and size, including quick size presets.
- Button gestures:
  - Single Tap: Open Menu.
  - Double Tap: Lock Screen.
  - Long Press: Configurable action.

## System Monitor

System Monitor is a movable floating panel that displays live device resource and network information while you use other apps.

### Live information

| Metric | Description |
|---|---|
| Storage | Used and total device data storage, shown as a percentage. |
| RAM | Used and total system memory, shown as a percentage. |
| Network | Active connection type and transfer rates. |
| Download | Received network data per second. |
| Upload | Transmitted network data per second. |

The monitor refreshes its statistics every **2 seconds** while visible. Updates pause when the device screen turns off and resume when the screen turns on.

### Three visual themes

| Theme | Design |
|---|---|
| **Classic** | Compact information rows with clear labels and values. |
| **Cyber** | Neon-inspired colors and segmented progress bars. |
| **Modern** | Rounded dashboard layout with circular usage indicators. |

### Monitor customization

- Select the monitor theme independently from the icon set.
- Choose Classic, Cyber, or Modern icons.
- Customize the monitor background and accent colors.
- Restore the selected theme's default colors.
- Drag the panel to reposition it on screen. Its position is saved.
- Tap the panel to switch between Compact and Detailed layouts.

### Example: Compact monitor

```text
╭────────────────────────────────────────────╮
│  [ SYS / MONITOR ]                         │
│                                            │
│  STO  ▰ ▰ ▰ ▰ ▰ ▰ ▱ ▱ ▱ ▱           62%   │
│  RAM  ▰ ▰ ▰ ▰ ▰ ▱ ▱ ▱ ▱ ▱           48%   │
│                                            │
│  NET  ↑ Download       ↓ Upload            │
╰────────────────────────────────────────────╯
```

*Values above are illustrative, not fixed device readings.*

## Floating button

- **Drag anywhere** — position the button where it is comfortable.
- **Automatic edge snap** — moves toward the nearest screen edge after dragging.
- **Adjustable opacity and size** — configure visibility and touch target.
- **Shape and color controls** — personalize the outer button, center dot, and border.
- **Gradient background** — use two colors with linear or radial styles.
- **Icon options** — use the default dot, a preset icon, or an image from your gallery.
- **Idle animations** — choose None, Pulse, Breathing, Bounce, or Glow.

## Menu actions

The floating menu provides quick access to system actions. Available actions include:

| Category | Actions |
|---|---|
| Navigation | Home, Back, Recents, Lock Screen, Screenshot |
| Volume | Volume Up, Volume Down, Volume Panel |
| Sound and mode | Silent Mode, Vibrate Mode |
| Connectivity | Wi-Fi, Mobile Data, Bluetooth, Airplane Mode |
| Tools | Flashlight, Notifications, Quick Settings, System Panel, System Monitor |
| Apps | Favorites, Open Settings, Hide Button |

The exact actions available can depend on Android version and granted permissions.

## Menu layout and shortcuts

- Configure up to **9 popup slots**.
- Choose a **menu style** (Classic, Cyber, or Modern) with an optional accent color.
- Assign a system action or an app shortcut to a slot.
- Keep up to **9 favorite apps** for quick launching.
- Use the System Panel for quick controls such as Wi-Fi, mobile data, Bluetooth, airplane mode, sound mode, flashlight, and volume.

## Reliability

- Device Administrator support for additional service protection and lock-screen functionality.
- Battery optimization exclusion request to reduce the chance of Android stopping the service.
- Automatic restart support after service interruption.
- Boot receiver to restore service after device restart.

Android manufacturers may apply additional background restrictions. Availability and behavior can vary by device and Android version.

## Screenshots

The interface is being refreshed to reflect the redesigned Home, Customize, and Settings pages and the three System Monitor themes. Updated screenshots will be added here as the matching image assets are published in the repository.

## Requirements

| Item | Value |
|---|---|
| Minimum Android | Android 7.0 (API 24) |
| Target Android | Android 16 (API 36) |
| Language | Kotlin |
| UI toolkit | Jetpack Compose and Material 3 |

## Permissions

| Permission | Purpose |
|---|---|
| Display over other apps | Display the floating button and System Monitor overlay. |
| Accessibility service | Perform supported global system actions. |
| Ignore battery optimizations | Request an exemption from battery restrictions. |
| Device Administrator | Optional device protection and lock-screen support. |
| Camera | Flashlight functionality on supported devices. |
| Bluetooth | Bluetooth-related controls where supported. |
| Notification policy access | Silent or Do Not Disturb-related actions. |
| Receive boot completed | Restore the service after reboot. |
| Schedule exact alarm | Support service restart scheduling. |

**Privacy:** The Accessibility service is intended to perform system actions. It is configured not to retrieve window content. Assistive Menu Tool does not need to read the contents of other apps to provide its floating menu.

## Project structure

Main source package:

```text
app/src/main/java/arfoxcode/joaohouto/assistivemenutool/
├── MainActivity.kt
├── FloatingButtonService.kt
├── AssistiveMenuAccessibilityService.kt
├── SystemMonitorOverlay.kt
├── SystemStatsReader.kt
├── MonitorTheme.kt
├── MonitorFormat.kt
├── MonitorSettingsSection.kt
├── MenuAction.kt
├── SettingsRepository.kt
├── AppShortcut.kt
├── BootReceiver.kt
├── ServiceRestartReceiver.kt
└── ui/theme/
```

## Build

### Debug APK

```bash
./gradlew assembleDebug
```

The APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Release

Release builds can be generated with:

```bash
./gradlew assembleRelease
./gradlew bundleRelease
```

Configure signing credentials using the repository's supported local keystore properties or CI environment variables before producing a signed release.

## Support

The app is free and has no ads. If it helps you, you can [support the developer on Ko-fi](https://ko-fi.com/arfoxcode).

## Contributing

Contributions, bug reports, and suggestions are welcome. Please open an issue or pull request with a clear description of the proposed change.

## Credits

Based on the original [Assistive Menu Tool](https://github.com/joaohouto/assistive) by João Couto.

Extended and maintained by [arfoxcode](https://github.com/arfoxcode).

## License

MIT License. See [LICENSE.md](LICENSE.md).

Copyright (c) 2026 João Couto  
Copyright (c) 2026 arfoxcode
