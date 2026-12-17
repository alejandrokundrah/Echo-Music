<div align="center">

<img src="assets/echo-banner.png" alt="Echo Music" width="100%" />

# Echo Music

**A modern, sleek, open source music player for Android.**
No ads. No tracking. No account needed to listen.

[![License: GPL v3](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3ddc84.svg)](#install)
[![Latest release](https://img.shields.io/github/v/release/alejandrokundrah/Echo-Music?label=release)](https://github.com/alejandrokundrah/Echo-Music/releases/latest)

</div>

---

## What is Echo?

Echo is a music player built around three ideas: listening should feel smooth, it should look good, and nothing should interrupt it. Search, play, read synced lyrics and download for offline listening without signing in to anything. Echo has no account system of its own and runs no server that collects logins or listening data.

## Features

**Listening**
- Ad-free playback with background play
- Search songs, videos, albums and playlists
- Synchronized, word-timed lyrics
- Offline downloads and caching
- Skip silence and audio normalization
- Quick picks that learn from what you play

**Sound**
- Hi-fi playback path with its own FLAC decoder and a windowed-sinc resampler
- Equalizer and effects engine, with live-programmable effects
- USB audio output for external DACs
- A signal-path view that shows what happens to the audio between the file and your ears

**Everywhere you listen**
- Material 3 interface with dynamic color
- Home-screen widgets, including a turntable
- Google Cast and DLNA (the F-Droid/FOSS build ships DLNA, the Google Play Services build adds Chromecast)
- Android TV interface that your phone can link to and control
- Voice commands: "play … on Echo"
- Discord Rich Presence, Last.fm and Libre.fm scrobbling, and song recognition

**Yours to extend**
- Import playlists from other services through installable module packs
- Community modules that change how the app looks or behaves (Settings, then Modules)

## Install

1. On your phone, open the [latest release](https://github.com/alejandrokundrah/Echo-Music/releases/latest).
2. Download the `.apk` that matches your phone. If you aren't sure, pick **arm64**, which fits almost every phone from the last several years. The **universal** build works anywhere but is larger.
3. Open the file. Android will ask you to allow installs from your browser or file manager. Allow it, and switch it off again afterwards if you like.
4. Open Echo. No account is needed to start listening.

Updating works the same way. Install the new APK over the old one and your library stays, and Echo also offers new builds from inside the app.

| Build | Use it when |
| --- | --- |
| **arm64** | Almost every phone. Pick this one. |
| **Universal** | You're not sure, or you're on an emulator. Larger download. |
| **F-Droid / FOSS flavor** | You want no Google Play Services and no self-update permission. |

> [!TIP]
> Only download Echo from this repository's [releases page](https://github.com/alejandrokundrah/Echo-Music/releases). A copy from a random file-sharing or chat link could be modified, and then anything you sign in to would not be safe.

Echo needs **Android 7.0 (API 24) or newer**.

## Privacy and sign-in

You never have to sign in to use Echo. Search, playback, lyrics and downloads all work without an account. Signing in is only for syncing a music-service library, importing playlists, or Discord status.

When you do sign in, Echo opens the service's real login page inside the app, so you type your password into their page, not an Echo form. Echo keeps the session token the service hands back, in the app's private storage on your phone, and never your password. Everything the app does with those tokens is in this repository for you to read.

## Build it yourself

You only need this if you want to change the code.

**You'll need**
- Android Studio (latest stable), which brings JDK 21 and the Android SDK
- Android SDK 37 and NDK `27.0.12077973` (Android Studio offers both on first open)
- About 10 GB of free disk space, since the first build downloads a lot
- A phone with USB debugging on, or an emulator

**Steps**

```bash
git clone https://github.com/alejandrokundrah/Echo-Music.git
cd Echo-Music
```

1. Open the folder in Android Studio once and let it finish syncing. This creates `local.properties` with your SDK path.
2. Build and install on a connected phone:

   ```bash
   ./build.sh --debug -i
   ```

3. Or build the APK only and install it by hand:

   ```bash
   ./build.sh --debug
   adb install -r apk-generated/*-debug.apk
   ```

Use a **debug** build while you experiment, since it builds much faster. It installs next to a normal install without touching it. Judge smoothness on a release build, because debug builds run slower. Run `./build.sh --help` for every option.

**Check your change**

```bash
./gradlew :app:compileArm64FossDebugKotlin   # does it compile?
./gradlew testDebugUnitTest                  # unit tests
```

**Optional keys.** Echo builds fine without these, and only the matching feature is switched off. Put them in `local.properties`, which is never committed:

```properties
LASTFM_API_KEY=...
LASTFM_SECRET=...
DISCORD_CLIENT_ID=...
```

Never commit your keys. Libre.fm works without any key.

**If the build fails**
- Confusing `Unresolved reference` or Hilt errors: delete the `build/` folders and `.gradle/`, then build again.
- A stuck Gradle process: run `./build.sh -k`, then try again.
- Wrong Java: make sure Gradle uses JDK 21 (Android Studio, Settings, Build Tools, Gradle, Gradle JDK).

## Contributing

Fixes and features are welcome.

1. Fork the repo, make a short branch, and keep each pull request to one fix or feature.
2. Match the code around you, and guard newer Android APIs with `SDK_INT`, since Echo supports Android 7.0 and up.
3. Don't trade a feature or an animation for speed. For UI changes, include before and after screenshots.
4. Test on a device, then open the pull request.

AI-assisted code is fine. Code you haven't read, run and understood is not.

Found a bug? [Open an issue](https://github.com/alejandrokundrah/Echo-Music/issues) with your Echo version, Android version, device and what happened. A screenshot and `adb logcat` output help a lot.

## Credits

Echo stands on the work of other open source projects, and this repository keeps their credit as the GPL and their authors ask.

- **[Mochy Music](https://github.com/realidkroo/mochy-music)** by realidkroo, the app Echo grew from.
- **[ViviMusic](https://github.com/vivizzz007Z/vivi-music)** by vivizzz007Z, the base of Mochy.
- **[Metrolist](https://github.com/mostafaalagamy/Metrolist)** by Mostafa Alagamy, for the base framework.
- **[ArchiveTune](https://github.com/rukamori/ArchiveTune)** by Rukamori, for design and architecture inspiration.
- **[RiMusic / InnerTube](https://github.com/fast4x/RiMusic)** by fast4x, for the YouTube Music API wrapper.
- **[SimpMusic](https://github.com/maxrave-dev/SimpMusic)** by maxrave-dev, **[LRCLIB](https://lrclib.net/)** by tranxuanthang, **[LyricsPlus](https://github.com/ibratabian17/LyricsPlus)**, **[Better Lyrics](https://github.com/better-lyrics/api)** and **[lrc.red](https://lrc.red)**, for lyrics.
- **[AutoEq](https://autoeq.app)**, for the equalizer database.

Third-party licenses are listed in `app/src/main/assets/licenses/third_party_notices.txt`.

## Disclaimer

Echo is an independent, unofficial project for personal and educational use, provided as is and without warranty.

- Echo is not sold or monetized.
- Echo is **not affiliated with, endorsed by or sponsored by** YouTube, YouTube Music, Google, Spotify, Apple, Last.fm, Shazam, Discord or any other service it can connect to. All names, logos and brands belong to their owners.
- Echo does not host, store or distribute music. Everything is fetched from third-party services when you ask for it, and those services can change or stop working at any time.
- You are responsible for how you use the app, including the terms of the services you connect and the copyright laws where you live. Please support the artists you listen to.

## License

Echo is released under the [GNU General Public License v3.0](LICENSE). Forks are welcome. Keep the credits above and keep the same license.

## Echo Music for Windows

[`desktop/`](desktop) packages the real Android app (the same APK as on phones) into a Windows installer that runs it in an Android emulator. After each successful "Publish update" run, a workflow builds the installer and attaches it to the `windows-latest` release.
