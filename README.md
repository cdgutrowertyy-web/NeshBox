# NeshBOX

NeshBOX is a Java Android WebView shell and offline SWF catalog. The Android
project uses Gradle 8.4 and can be built without Android Studio.

## Build

The GitHub Actions workflow builds the debug APK with JDK 17 and uploads
`app/build/outputs/apk/debug/app-debug.apk` as the `NeshBOX-APK` artifact.
To build locally, install JDK 17, Android SDK platform 34, and Gradle 8.4, then
run:

```sh
gradle assembleDebug
```

## Runtime assets

The self-hosted Ruffle 0.8.0 JavaScript and WebAssembly runtime are included in
`app/src/main/assets/www`, with its MIT and Apache 2.0 license texts.
`index.html` references `app/src/main/assets/www/fonts/newgrounds.otf`; supply
a properly licensed font file at that location to enable the requested
Newgrounds typeface. System font fallbacks are used when it is absent.

The Android app opens its local catalog first. The **OPEN SITE** action loads
`https://androidplatform.net` in the WebView; the JavaScript bridge is removed
while remote content is active. SWF data, cover images, ratings, and medals
are stored in the WebView's IndexedDB database on-device.
