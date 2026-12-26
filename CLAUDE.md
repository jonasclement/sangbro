# Sangbro

Android app (Kotlin, plain Views, no runtime dependencies) that opens music links in the user's chosen "receiver": YouTube Music, Spotify or Apple Music. The README covers setup and usage.

## Commands
```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew testDebugUnitTest lintDebug assembleDebug
LIVE=1 ./gradlew testDebugUnitTest --tests '*LiveTest' -i   # real services; read the printed results
```
`LINKS="url url" LIVE=1 ...` tries specific links. The live test prints results and never fails on a wrong match.

## How it fits together
- `BridgeActivity` receives links. A link shared (`ACTION_SEND`) from the receiver's own service is converted for another service and passed to the share sheet. Everything else opens in the receiver.
- `Bridge` runs the flow: `LinkParser` → `SourceLookup` → a `Receiver` → `Matcher`.
- To add a service, extend `Service`, `LinkParser`, `SourceLookup`, `Preferences.createReceiver` and the manifest, and add a `Receiver`.

## Things that are easy to get wrong
- YouTube Music has no official API. `YouTubeMusic` uses the web player's endpoints, and its search results vary slightly between calls.
- Spotify search needs the user's own API keys. Without them (`canSearch == false`), links go to a search page. Never build keys into the app.
- Songs missing from the iTunes API are read from the Apple Music page instead.
- `Matcher` separates words that mean another recording (`versionWords`, such as live or remix) from labels to ignore (`noiseWords`, such as remaster). Prefer showing the list over opening the wrong song, and add a test for each mismatch found.
- Never open a music link with a plain VIEW intent: it can come straight back to this app. Use `Launcher`.
- `org.json.JSONException` is checked on Android but not in the unit tests' version, so catch `Exception` around parsing.
- UI text lives in both `values` (English) and `values-da` (Danish).

## Releases
- Pushing a tag like `v1.2.3` from `main` publishes a signed APK through GitHub Actions. The version must go up each time.
- Debug builds have another signature than releases, so one must be uninstalled before the other is installed.
