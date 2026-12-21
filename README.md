# CometBrowser

**English** | [Русский](README.ru.md)

![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square) ![Windows](https://img.shields.io/badge/Platform-Windows-blue?style=flat-square) ![License](https://img.shields.io/badge/License-AGPL--3.0-green?style=flat-square)

CometBrowser is a Windows browser built with Java Swing and Microsoft Edge WebView2. Keep work and personal accounts open side by side in separate profiles called **orbits**. The interface is in Russian.

[Download CometBrowser.exe](https://github.com/Zvezdo444et/CometBrowser/releases/latest/download/CometBrowser.exe) · [All releases](https://github.com/Zvezdo444et/CometBrowser/releases)

## Features

- **Orbits** — each orbit has its own tabs, cookies, cache and local storage. Drag orbits and tabs to reorder them. Double-click an orbit to rename it.
- **Start page** — search the web, enter an address or open a bookmark. Bookmarks are shared across orbits.
- **Downloads** — track progress, open a completed file or select it in File Explorer.
- **Settings** — choose a search engine, download folder and theme. Hardware acceleration is available on supported systems.
- **Session recovery** — CometBrowser saves profiles, tabs, bookmarks and settings in `%APPDATA%\CometBrowser` and keeps backup copies of the JSON files.

## Version 1.8

- Preview [Midnight](docs/midnight.png) or [Sunset](docs/sunset.png) without reloading open tabs. Save to keep the theme or press Esc to revert.
- Before deleting an orbit, check its name and how many tabs will close. Cancel is the default action. The last orbit cannot be deleted.
- Download rows now fit the status text and both action buttons. The folder button selects the downloaded file even after you change the default download folder.
- CometBrowser checks GitHub for new releases at startup. To check manually, open **Настройки → Проверить обновления**.

## Installation

Use 64-bit Windows with the Microsoft Edge WebView2 Runtime and a 64-bit Java runtime. Choose one file from [Releases](https://github.com/Zvezdo444et/CometBrowser/releases/latest).

- **CometBrowser.exe** requires Java 23 or later. Run the file directly. If Java is not detected, set `JAVA_HOME` to the Java installation directory.
- **CometBrowser-1.8.jar** requires Java 21 or later. Run `java -jar CometBrowser-1.8.jar`.

To update, close CometBrowser and replace the old application file. Your orbits and settings stay in the application data directory.

## Building from source

Run `mvn package` with JDK 21 or later. The result is `target/CometBrowser-1.8.jar` with its dependencies and the native bridge included. To package a Windows executable with jexe and its GUI template, run `jexe build jexe.toml` from the repository root.

To rebuild the native bridge, use CMake and the x64 Microsoft WebView2 SDK. Point `WEBVIEW2_SDK_DIR` at the directory containing `include` and `lib/x64`. Build the project in `webview2-native`, copy `CometWebView2.dll` to `src/main/resources/native/` and run Maven again.

## License

GNU Affero General Public License v3.0 — see [LICENSE.txt](LICENSE.txt).
