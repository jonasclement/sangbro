# Sangbro

> [!WARNING]
> **Denne app er 100 % vibe coded.**
> Al kode, alle tests og denne README er skrevet af AI (Claude) ud fra korte beskeder. Intet menneske har gennemgået koden.
> Den er kun afprøvet i en emulator, ikke på en rigtig telefon. Brug den på eget ansvar.

Android-app, der åbner links fra Spotify og Apple Music i YouTube Music. Virker med numre, album og kunstnere.

## Installation
1. Byg APK'en (se nedenfor), læg `app/build/outputs/apk/debug/app-debug.apk` på telefonen, og åbn den. Android beder om lov til at installere fra ukendte kilder.
2. Åbn Sangbro, tryk **Slå links til** → **Tilføj link**, og sæt flueben ved alle adresser.
3. Er Spotify eller Apple Music installeret, skal understøttede links først slås fra dér. Sangbro viser en knap til det.

Man kan også dele et link til Sangbro fra delemenuen.

## Sådan virker det
`LinkParser` genkender linket → `SourceLookup` finder titel, kunstner og varighed → `YouTubeMusic` søger → `Matcher` vurderer resultaterne.
Et sikkert match åbnes direkte. Ellers vises en liste.

YouTube Music-søgningen bruger webafspillerens interne endpoint og kan holde op med at virke. Så tilbyder appen en almindelig søgning i YouTube Music.

## Byg
Kræver Android SDK 36 og en JDK, fx den i Android Studio:

    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    ./gradlew testDebugUnitTest assembleDebug

`LIVE=1 ./gradlew testDebugUnitTest --tests '*LiveTest' -i` prøver mod de rigtige tjenester.

APK'en er signeret med maskinens debug-nøgle. Opdateringer skal bygges med samme nøgle.
