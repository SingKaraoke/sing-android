# Sing! for Android

The Android remote for Sing!: find the karaoke Mac on the Wi‑Fi, pair with the code or the TV's QR, then search, queue, follow the lyrics and control the party. Kotlin, Jetpack Compose, Material 3. It speaks the same protocol as the iPad app (see `protocol/README.md` in sing-apple).

## Build

Needs the Android SDK (platform 37) and a JDK 17+ (Android Studio's bundled one works).

```bash
./gradlew assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. If the path of the repo contains a `!`, which the Kotlin compiler cannot read, it lands in `~/Library/Caches/sing-android/sing-android/app/outputs/apk/release/` instead. Install it with `adb install` or by opening it on the device; no Play Store needed.

`./gradlew testDebugUnitTest` runs the contract tests against payloads recorded from a real Mac.

Keep this folder in a path without `!`: the Kotlin compiler cannot read sources from such paths.

## License

MIT

## Trying it without a Mac

`node tools/fake-mac.mjs` plays a Mac on port 47810 with made-up songs. In an emulator, open `sing://10.0.2.2:47810?code=123456`; `curl 'localhost:47810/mock?s=play'` changes the scene (`idle`, `play`, `result`, `ask`, `quiz`, or any quiz phase such as `board` or `answering`).

The typeface is Roboto Flex (SIL Open Font License 1.1), cut down to Latin with its weight and width axes.
