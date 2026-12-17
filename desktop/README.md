# Echo Music for Windows

This is the real Echo Music app, the same APK as on phones, running in an Android emulator, so every screen, setting, module and design matches the phone.

- The installer (built by `.github/workflows/windows.yml`) bundles the latest universal APK from the release.
- First start installs Java and the Android emulator into `%LOCALAPPDATA%\Echo Music` (about 2 GB), creates a virtual phone and installs the app. Later starts take seconds.
- Needs 64-bit Windows 10/11 on an Intel/AMD PC with virtualisation on, plus the Windows Hypervisor Platform feature (the launcher offers to turn it on).
- The app updates itself with its built-in updater, like on a phone. Log: `%LOCALAPPDATA%\Echo Music\launcher.log`.
