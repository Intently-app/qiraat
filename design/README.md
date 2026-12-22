# The app's look, in one file

`tokens.json` holds the phone app's colours (Night and Dawn), type sizes, spacing, corners and shared
sizes. The app is generated from it. It has the format of the owner's private design system page
(<https://claude.ai/artifact/LanmquQBNb5Gd4taoLXuu2>), which shows the same tokens beside every component.

## Bring a change into the app

1. If the change was made on the page, copy its `project/tokens.json` over `design/tokens.json`. Otherwise
   edit `design/tokens.json` here, and copy it back to the page when the PR has merged.
2. `python3 scripts/build_tokens.py`. It writes `CelestialTokenValues.kt` and the window colours in
   `app/src/main/res/values*/colors.xml`, or stops and names the token it can't use.
3. The look changed on purpose, so record the screenshots again: `./gradlew :shared:recordRoborazziJvm`,
   on a Mac (Linux draws letters differently). The PR's image diff shows every screen that changed.
4. Open the PR as usual. People see the change after the next release.

`./gradlew checkDesignTokens` (part of `qualityGate`) fails when the generated values don't match this
file. It needs `python3`, nothing else.

## Add a token

Add it here with a `usage` note, to the lists at the top of `scripts/build_tokens.py`, and to the class that
carries it (`CelestialColors`, `CelestialSpacing`, `CelestialShapes`, `CelestialType` or `QuranType`). Until
all three agree the script or the compiler stops you.

## What isn't here

- The watch: its palettes come from `scripts/build_palettes.py` and `:core:designsystem`.
- Measures that belong to one component (a 52dp play button); they stay beside that component.
- Motion, and the font files themselves (`shared/src/commonMain/composeResources/font/`).
