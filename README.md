# Sangbro

> [!WARNING]
> **This app is 100% vibe coded.**
> All code, all tests and this README were written by AI (Claude) from short prompts. No human has reviewed the code.
> Spotify ↔ YouTube Music has been tried on a real phone. Apple Music has only been tried in an emulator. Use at your own risk.

An Android app that opens music links in the app you use yourself. It works with songs, albums and artists from Spotify, Apple Music and YouTube Music.

| Receiver | How links open |
|---|---|
| YouTube Music (default) | Directly on the song |
| Apple Music | Directly on the song |
| Spotify | In a search in Spotify, or directly on the song with your own API keys |

When the app is unsure, it shows up to five suggestions. Links that already belong to the chosen receiver are passed on unchanged.

## Installation
1. Download `sangbro-….apk` from the [latest release](https://github.com/jonasclement/sangbro/releases/latest) on your phone and open it. Android asks for permission to install from unknown sources.
2. Open Sangbro and choose where links should open under **Open links in**.
3. Tap **Turn on links** → **Add link**, and tick every address.
4. If one of the other music apps is installed, turn off supported links there first. Sangbro shows a button for that.

You can also share a link to Sangbro from the share menu.

## Share with someone who uses another service
Share a song, album or artist from your own receiver app to Sangbro, and choose the service your friend uses. Sangbro finds it there and opens the share menu with the new link.

Without your own API keys, Spotify links are shared as a search. See below.

## Spotify API keys
Links to Spotify only go directly to the song with your own keys, because Spotify only allows searches from registered apps. Create an app at [developer.spotify.com/dashboard](https://developer.spotify.com/dashboard) (requires Spotify Premium), and enter its Client ID and Client Secret in Sangbro.
The keys are stored unencrypted in the app's private storage on the phone and are only sent to Spotify.

## How it works
`LinkParser` recognises the link → `SourceLookup` finds the title, artist and duration → the chosen `Receiver` (`YouTubeMusic`, `AppleMusic` or `Spotify`) searches → `Matcher` scores the results.
A confident match opens directly. Otherwise a list is shown.

YouTube Music support uses the web player's internal endpoints and may stop working. If a search fails, the app offers a search in the receiver's own app instead.

## Build
Requires Android SDK 36 and a JDK, such as the one in Android Studio:

    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    ./gradlew testDebugUnitTest assembleDebug

`LIVE=1 ./gradlew testDebugUnitTest --tests '*LiveTest' -i` runs against the real services.

A debug build is signed with the machine's own key. Uninstall it before installing a release, and vice versa.

## Publish a new version
Push a tag like `v1.2.3`:

    git tag v1.2.3
    git push origin v1.2.3

GitHub Actions runs the tests, builds and signs the APK, and attaches it to a release. This requires two repository secrets:

- `SIGNING_KEYSTORE_BASE64`: the keystore file, base64-encoded. The key's alias must be `sangbro`.
- `SIGNING_PASSWORD`: the keystore password.

Keep a copy of the keystore and its password somewhere safe. Without them, installed copies cannot be updated.
