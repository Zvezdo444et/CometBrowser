# CometBrowser

**English** | [Русский](README.ru.md)

![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)
![Windows](https://img.shields.io/badge/Platform-Windows-blue?style=flat-square)
![License](https://img.shields.io/badge/License-AGPL--3.0-green?style=flat-square)

Desktop web browser on Java Swing. Pages are rendered by Microsoft Edge WebView2; around it there are its own profiles, tabs, bookmarks and downloads.

## Features

- Several isolated profiles ("planets"): each has its own WebView2 environment, cookies, cache and local storage.
- Tabs within a profile; the order can be changed by dragging.
- Start page with bookmarks and quick search.
- Download manager with pop-up notifications and progress.
- Its own frameless window: dragging, resizing by the edges, minimizing and maximizing.
- Settings: download folder, search engine, GPU hardware acceleration (with automatic discrete GPU detection).
- JSON configs (profiles, sessions, bookmarks, settings) are written atomically, with a backup copy in case of failure.

## Requirements

- Java 21
- Windows with Microsoft Edge WebView2 Runtime installed

## Building from source

1. Build the native WebView2 bridge (`webview2-native/CMakeLists.txt`, needs the WebView2 SDK from NuGet) via `Build.bat` or CMake directly — the output is `CometWebView2.dll`.
2. Put `CometWebView2.dll` into `src/main/resources/native/`.
3. Run `mvn package` — this builds a shaded jar (main class `zvezdo4et.cometbrowser.Main`, see `pom.xml`).

## License

GNU Affero General Public License v3.0 — see [LICENSE.txt](LICENSE.txt).
