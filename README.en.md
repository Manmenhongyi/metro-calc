# METRO CALC

[简体中文](README.md) | **English**

A Metro-style Android calculator written in native Java, modeled after the classic Windows Phone calculator. Supports a portrait standard mode and a landscape scientific mode.

![Device screenshot](docs/screenshot_calc.jpg)

## Features & Design

| Aspect | Implementation |
| --- | --- |
| Visual style | Pure black background, dark-gray keys (`#262626` / `#333333`), large white text, green `=` accent key (`#8BC34A`); solid color blocks, orthogonal grid, no rounded corners/shadows/gradients/borders; operators and function keys share the same palette, 6dp key spacing |
| Typography | `sans-serif-condensed` bold, sentence case (top-level titles lowercase: `metro calc`, `settings`), right-aligned large display, font scale 56 / 40 / 28 / 18 / 16 / 14 sp; trimmed decimals (max 6 digits, 11-character budget), very large/small numbers use `1.2×10⁶` scientific notation (rendered with `SuperscriptSpan` + `RelativeSizeSpan` to avoid font misalignment), auto-scaling display prevents line wrapping |
| Expression area | Expression preview sits just above the result, right-aligned and bottom-aligned, with 12dp clearance for the 3D flip animation and WP8.1-style whitespace above |
| Portrait layout | Square key cells (`squareCells`); all remaining vertical space goes to the upper computation area, adapting to tall full-screen devices |
| Continuous expressions | Type multi-operator expressions with live preview at standard precedence; preview is dimmed and silent, and pressing `=` commits the result with a Y-axis 3D flip flash-in; negatives use a leading minus |
| Portrait standard mode | 4×5 grid (one row freed after removing memory keys), `C / ⌫ / % / ÷`, four arithmetic operators, `0` as a 2×1 tile |
| Landscape scientific mode | `layout-land` 8×5 grid: 3 scientific columns (`Deg/Rad/Grad`, `Sin/Cos/Tan`, `Ln/Log/10^x`, `n!/√/x²`, `π/e/x^y`) + a full empty separator column + 4 standard columns; compact tiles keep symbols fully visible; display and keypad each take half the available height (weight split), cells sized to fit 5 rows so nothing overflows on any device |
| Exact constants | `π`, `e` participate as symbolic constants; `ln(e)=1` is exact, and rational multiples of π in radians for `sin/cos/tan` are evaluated exactly via `a+b·π` rational arithmetic plus a π/12 special-angle table, with no floating-point drift |
| History | Swipe down on the upper computation area to open the history drawer; swipe up to close (long lists still scroll), or press any key or system Back to return; history persists in a local SQLite database (`HistoryStore`, capped at 200 entries) and survives restarts; long-press the result to copy it (Toast confirmation); tap any history entry to restore that calculation (including scientific-notation large/small results) and continue computing from its result |
| Page navigation | Single Activity with two pages: WP8 pivot-style side-by-side titles `calc` / `settings` (active page white, the other gray, tap to switch with a 160ms color-blend highlight; both pages stay rendered so the first switch never flickers); directional slide transitions (settings slides in from the right, calc slides out left, reversed on return) over 280ms with a deceleration curve; calc page is the calculator, settings page is a Windows 8 Metro panel (accent group labels, full-width tile rows, Win8 rectangular toggle — white border, black track, fill follows the equals-key accent, white rectangular thumb, custom `MetroToggle` supporting tap and drag — and press-scale feedback); the toggle can use the Android 12+ system wallpaper color, applying it to every accent element (the `=` key, General/History/About group labels, Developer links, and the about Version banner), fixed classic green when off; the panel is grouped into `General` / `History` / `About` (About last, with a Developer tile row below: GitHub profile and QQ add-friend links); the `Clear history` row wipes all history (confirmation dialog, Cancel white / Clear red, dialog fixed dark theme unaffected by system light mode); the about page (ring-gear icon) lists the changelog and open-source licenses |
| Animations | Breathing Live Tile display refresh, Y-axis 3D flip, key 0.95→1.0 press-scale bounce, history drawer slide in/out |
| Full-screen adaptation | Handles status bar, navigation bar and notches via `WindowInsets`; grid fills available width/height across screen ratios |

## Project Configuration

| Item | Value |
| --- | --- |
| Language | Java 17 |
| Application ID | `com.mmhy.metrocalc` |
| Android Gradle Plugin | 8.7.3 |
| Gradle | 9.7.1 (Wrapper) |
| compileSdk / targetSdk | 35 |
| minSdk | 24 (Android 7.0) |

## Key Files

- `app/src/main/java/com/mmhy/metrocalc/CalculatorEngine.java` — pure-Java engine (recursive-descent precedence parsing, live preview, scientific functions, history, state snapshot)
- `MetroGridLayout.java` / `MetroTile.java` — adaptive orthogonal grid and solid-color tiles (breathing/flip/scale/dim)
- `MainActivity.java` — single Activity, two pages (pivot calc/settings), dual-layout binding, preview & confirmed result, pull-down history
- `AboutActivity.java` / `HistoryStore.java` / `ThemeHelper.java` / `InsetsHelper.java` — about page, SQLite history persistence, wallpaper color, full-screen insets
- `app/src/main/res/layout/activity_main.xml` — portrait standard layout
- `app/src/main/res/layout-land/activity_main.xml` — landscape scientific layout
- `app/src/test/java/com/mmhy/metrocalc/ExampleUnitTest.java` — 25 unit tests

## Build

Requires JDK 17 and Android SDK Platform 35 (build-tools 35.0.0). `local.properties` already sets `sdk.dir`; command-line builds need `JAVA_HOME` pointing to JDK 17:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

The APK is at `app\build\outputs\apk\debug\app-debug.apk`.

## Notes

- The project path contains Chinese characters; `gradle.properties` sets `android.overridePathCheck=true` to pass the AGP path check.
- Verified locally with JDK 17 + Android SDK 35: `assembleDebug` and `testDebugUnitTest` both succeed, and all 25 unit tests pass.

## Changelog

- **1.8** — Wallpaper accent now applies to every accent element (group labels, developer links, about banner); fixed tap-to-restore for scientific-notation history entries; clear-history dialog uses a fixed dark theme and stays legible in system light mode; density-specific PNG launcher icons; arrow back label & lowercase about title; project is now GPL licensed.
- **1.7** — Expression row no longer repeats the result after `=`; tap a history entry to restore that calculation; new app icon; fixed invisible history text in light mode.
- **1.6** — SQLite history persistence, clear-history confirmation, copy result via long press.
- Earlier versions: see the in-app About page changelog.

## License

This project is released under the **GNU General Public License v3.0 (GPL-3.0)**. See the `LICENSE` file in the repository root.

You are free to use, modify and redistribute this project under the GPL-3.0 terms; derivative works must also be open-sourced under GPL-3.0. This project is provided "as is", without warranty of any kind.
