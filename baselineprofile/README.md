# Baseline profile

This module records which classes and methods the app uses at startup, so Android can compile
them ahead of time (via `androidx.profileinstaller` in the app) instead of interpreting them on
the first launches.

Generating it needs a connected device or emulator on API 28 or newer (a rooted emulator or
API 33+ works best). From the repository root, with JDK 17:

```sh
MIXOLOGY_API_BASE_URL=https://<production backend>/ ./gradlew :app:generateReleaseBaselineProfile
```

The plugin builds a non-minified release app, runs `BaselineProfileGenerator` on the device and
writes the result to `app/src/release/generated/baselineProfiles/`. Commit those files; the next
`assembleRelease` (or `bundleRelease`) packs them into the app. Run it again after large
changes to startup or the first screen.

The app starts signed out on a fresh install, so the profile covers launch and the first screen
that shows there. To cover more screens, add steps to the `collect` block.
