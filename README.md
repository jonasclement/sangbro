# Sangbro

> [!WARNING]
> **Denne app er 100 % vibe coded.**
> Al kode, alle tests og denne README er skrevet af AI (Claude) ud fra korte beskeder. Intet menneske har gennemgået koden.
> Spotify ↔ YouTube Music er afprøvet på en rigtig telefon. Apple Music er kun afprøvet i en emulator. Brug den på eget ansvar.

Android-app, der åbner musiklinks i den app, du selv bruger. Virker med numre, album og kunstnere fra Spotify, Apple Music og YouTube Music.

| Modtager | Sådan åbnes links |
|---|---|
| YouTube Music (standard) | Direkte på nummeret |
| Apple Music | Direkte på nummeret |
| Spotify | I en søgning i Spotify, eller direkte på nummeret med dine egne API-nøgler |

Er appen i tvivl, viser den op til fem forslag. Links til den valgte modtager selv sendes uændret videre.

## Installation
1. Byg APK'en (se nedenfor), læg `app/build/outputs/apk/debug/app-debug.apk` på telefonen, og åbn den. Android beder om lov til at installere fra ukendte kilder.
2. Åbn Sangbro, og vælg under **Åbn links i**, hvor links skal åbne.
3. Tryk **Slå links til** → **Tilføj link**, og sæt flueben ved alle adresser.
4. Er en af de andre musikapps installeret, skal understøttede links først slås fra dér. Sangbro viser en knap til det.

### Spotify som modtager
Spotify tillader kun søgning for registrerede apps. Opret en app på [developer.spotify.com/dashboard](https://developer.spotify.com/dashboard) (kræver Spotify Premium), og indtast dens Client ID og Client Secret i Sangbro.
Nøglerne gemmes ukrypteret i appens private lager på telefonen og sendes kun til Spotify.

Man kan også dele et link til Sangbro fra delemenuen.

## Sådan virker det
`LinkParser` genkender linket → `SourceLookup` finder titel, kunstner og varighed → den valgte `Receiver` (`YouTubeMusic`, `AppleMusic` eller `Spotify`) søger → `Matcher` vurderer resultaterne.
Et sikkert match åbnes direkte. Ellers vises en liste.

YouTube Music bruger webafspillerens interne endpoints og kan holde op med at virke. Fejler en søgning, tilbyder appen i stedet en søgning i modtagerens egen app.

## Byg
Kræver Android SDK 36 og en JDK, fx den i Android Studio:

    export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    ./gradlew testDebugUnitTest assembleDebug

`LIVE=1 ./gradlew testDebugUnitTest --tests '*LiveTest' -i` prøver mod de rigtige tjenester.

APK'en er signeret med maskinens debug-nøgle. Opdateringer skal bygges med samme nøgle.
