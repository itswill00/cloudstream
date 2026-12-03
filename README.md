# StreamNest

**StreamNest is an independent, privacy-first fork of CloudStream 3 — a media center with no ads, no tracking, and an extension system you control.**

> By default StreamNest ships without any video sources. Install extensions/repositories to add providers. Do not use extensions that host copyrighted media without permission.

[![Latest release](https://img.shields.io/github/v/release/itswill00/cloudstream?label=download&style=for-the-badge)](https://github.com/itswill00/cloudstream/releases/latest)

## Why this fork?

- **Hardened:** no global TLS bypass, no Android auto-backup of OAuth tokens, PIN-protected profile deletion, bounded WebViews/players, scoped plugin installs.
- **Faster and lighter:** player/WebView/preview leaks fixed, bounded caches, off-main-thread work.
- **Polished:** StreamNest brand hero, redesigned home/search/library surfaces, labelled navigation, Sora typography, theme-aware skeletons and TalkBack labels.
- **Fork-aware updates:** the in-app updater reads releases from this repository, not upstream.
- **Audited:** every release is built from a clean tree with unit and library tests.

Upstream CloudStream remains the source of the extension ecosystem and documentation. All credit for the original app goes to the [CloudStream team](https://github.com/recloudstream/cloudstream).

## Install

1. Download `StreamNest-<version>.apk` from [Releases](https://github.com/itswill00/cloudstream/releases/latest).
2. Allow installation from your browser/file manager when prompted.
3. Open StreamNest → **Extensions** → add a repository → install the providers you use.

StreamNest uses the application id `com.itswill00.streamnest`. Versioning restarted at `1.0.0`, so this is a fresh install: back up your old app, uninstall CloudStream or any pre-reset StreamNest build, then install StreamNest.

**Signing:** StreamNest uses its own release key (SHA-256 `2A:31:7B:F5:4C:59:3A:CE:08:F9:40:E7:E8:42:1F:3D:F5:79:2C:37:54:81:E0:E4:6A:F0:93:FE:F9:1B:72:10`). Back up your data before switching (Settings → Backup); the new package id means Android treats StreamNest 1.x as a separate app.

## Build from source

Requirements: JDK 17, Android SDK platform 37 + build-tools 37.0.0.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk

# Debug
./gradlew :app:assembleStableDebug

# Signed release (keystore stays outside the repo)
export SIGNING_STORE_FILE=/secure/streamnest-release.jks
export SIGNING_KEY_ALIAS=streamnest
export SIGNING_STORE_PASSWORD='...'
export SIGNING_KEY_PASSWORD='...'
./gradlew :app:copyForkReleaseApk

# Output: app/build/outputs/apk/fork/StreamNest-<version>.apk
```

Run the checks before shipping:

```bash
./gradlew :app:testStableDebugUnitTest :library:allTests :desktopApp:compileKotlinJvm
```

## Project layout

| Module | Purpose |
|---|---|
| `app` | Android UI, player, downloads, settings |
| `shared` | Compose design system, shared view models |
| `library` | Extractors, networking, plugin API |
| `desktopApp` | Compose Desktop target |
| `docs` | Dokka documentation |

## Extension development

The plugin API and extractor API are inherited from CloudStream. Use the upstream developer guide: <https://recloudstream.github.io/csdocs/devs/gettingstarted/>. StreamNest keeps the upstream class/package names so existing `.cs3` extensions keep working.

## Contributing

Issues and pull requests for the fork belong here: <https://github.com/itswill00/cloudstream/issues>.

- One logical change per commit, Conventional Commits.
- Run the checks above; do not commit keystores, `local.properties`, or API keys.
- If you add UI, include a TalkBack label and test at 200% font size.

## License

GPL-3.0, inherited from CloudStream. See [LICENSE](LICENSE).
