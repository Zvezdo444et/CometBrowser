# CometBrowser

[English](README.md) | **Русский**

![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)
![Windows](https://img.shields.io/badge/Platform-Windows-blue?style=flat-square)
![License](https://img.shields.io/badge/License-AGPL--3.0-green?style=flat-square)

Настольный веб-браузер на Java Swing. Рендеринг страниц — через Microsoft Edge WebView2, а вокруг него — свои профили, вкладки, закладки и загрузки.

## Возможности

- Несколько изолированных профилей («планет»): у каждого своё окружение WebView2, куки, кэш и локальное хранилище.
- Вкладки внутри профиля, порядок можно менять перетаскиванием.
- Домашняя страница с закладками и быстрым поиском.
- Менеджер загрузок со всплывающими уведомлениями и прогрессом.
- Своё безрамочное окно: перетаскивание, изменение размера по краям, сворачивание и разворачивание.
- Настройки: папка загрузок, поисковая система, аппаратное ускорение GPU (с автоопределением дискретной видеокарты).
- JSON-конфиги (профили, сессии, закладки, настройки) пишутся атомарно, с резервной копией на случай сбоя.

## Требования

- Java 21
- Windows с установленным Microsoft Edge WebView2 Runtime

## Сборка из исходников

1. Соберите нативный мост WebView2 (`webview2-native/CMakeLists.txt`, нужен WebView2 SDK из NuGet) через `Build.bat` или напрямую CMake — на выходе получится `CometWebView2.dll`.
2. Положите `CometWebView2.dll` в `src/main/resources/native/`.
3. Выполните `mvn package` — соберётся shaded jar (главный класс — `zvezdo4et.cometbrowser.Main`, см. `pom.xml`).

## Лицензия

GNU Affero General Public License v3.0 — см. [LICENSE.txt](LICENSE.txt).
