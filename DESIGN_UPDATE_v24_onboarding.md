# Money Manager v24 — first-run onboarding and visual refresh

## First-run flow

New installs now begin with a branded welcome screen and a guided setup:

1. Choose a language (system, English, or Arabic).
2. Choose the default currency for new entries.
3. Select which supported currencies appear on the Home balance card; the default currency is always included.
4. Pick one to three bottom-bar shortcuts. Home and More remain fixed.
5. Learn how Quick labels speed up expense entry.
6. Learn how Categories organize expenses and reports.
7. Learn where to export an Excel workbook.
8. Learn how backup and restore work, including the warning that backup files are not encrypted.

Selections are stored in the existing DataStore preferences. The walkthrough does not modify financial records. Returning installs with stored settings or existing finance data skip the walkthrough; each tour page also offers Skip.

## Visual direction

The default theme is now a deep charcoal-navy with mint/teal accents, layered surfaces, softer outlines, and rounded cards. The existing light theme and selectable accent colors remain available. Shared cards and navigation surfaces use the refreshed palette, and the Home balance card uses a brighter mint-teal gradient by default.

## Verification

The pure-JVM `:domain:test` task passed (56 tests). The Android module was not compiled in the editing environment because it provides JDK 21 rather than the project's pinned JDK 17 and has no Android SDK installation. Verify Gradle sync and `:app:assembleDebug` in Android Studio with JDK 17 and Android SDK 34 before release.
