<p align="center"><img src="docs/immagini/icona.svg" width="128" alt="Fontivago icon: a cast-iron drinking fountain with a drop"></p>

<h1 align="center">Fontivago</h1>

<p align="center"><b>English</b> · <a href="README.it.md">Italiano</a> · <a href="https://fontivago.tomita.it">Website</a></p>

<p align="center">The nearest drinking fountains, wherever you are: on foot, on a hike or on a bike.</p>

Fontivago is an Android app that shows the public drinking fountains around you on a topographic map, tells you how far
away they are and takes you to the one you tap, with Google Maps or a Garmin bike computer. The data comes from
[OpenStreetMap](https://www.openstreetmap.org), the free map made by its users, and you can improve it from the app too.

It speaks English and Italian, following the phone's language. It is not publicly on Google Play yet: for now you
[build and install it](#building-and-installing) from a PC. More on the website:
[fontivago.tomita.it](https://fontivago.tomita.it).

| The nearest ones | When they overlap | A fountain's page | Reporting a problem | Adding a missing one |
|---|---|---|---|---|
| <img src="docs/immagini/en/mappa.png" width="160" alt="The map with the nearest fountains and their distance"> | <img src="docs/immagini/en/separate.png" width="160" alt="Drops that overlapped, fanned out with a tap and tied by a short line to their real position"> | <img src="docs/immagini/en/fontanella.png" width="160" alt="A fountain's page with the buttons to navigate there"> | <img src="docs/immagini/en/segnala.png" width="160" alt="The list of problems you can report"> | <img src="docs/immagini/en/aggiungi.png" width="160" alt="The page for adding a fountain that is missing from the map"> |

## Why the name

Fontivago joins the Italian *fonte* (spring) and *girovago* (wanderer): it is the app for people out and about who are
looking for water. It grew out of a real need of its author: on a bike, on a hike or on a walk, find the nearest fountain
straight away, with no ads, no complicated searches and no tiny symbols to decipher on a map. You open the app and the
fountains are there. And if one is broken, or missing, you can say so.

## What it does

- **Finds water.** When it opens, the map frames, as closely as it can, where you are and the nearest fountains: large
  drops with the straight-line distance, the first one orange and the others blue. You choose how many, from 1 to 6; all
  the others are small drops. If two or more overlap, a tap fans them out so you can pick one. The map follows you as you
  move; if you move it by hand it stops, and "My location" sets it going again. It also starts again by itself if you have
  moved more than a kilometre, for example when you reopen the app somewhere else.
- **Works without opening it.** The home-screen widget shows the three nearest fountains with distance and direction, and
  a tap starts Google Maps. It does not follow you: after a few minutes it goes back to the "Take me to the nearest"
  button, which searches again and sets off.
- **Tells you what to expect.** Tapping a drop opens the fountain's page: a close-up of the spot and what OpenStreetMap
  knows about it, for example whether it is open all year round, whether a bottle fits and when it was last checked.
- **Takes you there.** "Navigate with Google" opens Google Maps already navigating, in cycling mode. "Navigate with
  Garmin" hands the location to Garmin Connect, which sends it on to the bike computer; the device must be switched on and
  paired with the phone.
- **Reports the ones that don't work.** With the flag you can say that a fountain is broken, closed, somewhere else or
  missing altogether. The app prepares a public note for the OpenStreetMap volunteers, which is only sent when you press
  "Send". The ones reported as unusable turn grey and leave the nearest ones.
- **Adds the ones that are missing.** With the "+" you move the pin to the right spot, choose the kind and press "Add to
  the map": the fountain goes on the public OpenStreetMap map.
- **Works offline too.** The fountains of a wide area, over 100 km across, are downloaded once and stay on the phone; with
  a connection they are refreshed every 7 days. The map background, on the other hand, is only there offline where you
  have already looked at it.

## Good to know

- You need a phone with **Android 13** or later and a 64-bit ARM processor.
- The first time, and whenever you reach a new area, you need a connection and **a few minutes** with the app open.
- OpenStreetMap says where the fountains are, **not that they work**: many are turned off in winter, and for many only
  the position is known. Fontivago cannot tell whether the water is safe to drink.
- To report and add fountains you need your own OpenStreetMap account: what you send is public and shows your username.

## Location and personal data

No ads, no analytics, no server of its own. The location is only used while the app is open, or after a tap on the
widget. The service providing the fountains only sees which area, of roughly 55 km by 40, you are in; the one providing
the map background sees which parts of the map you look at. OpenStreetMap receives a precise point only when you send a
report or a new fountain. You sign in to OpenStreetMap in your browser: the app never sees your password. The full text is
in the [privacy policy](https://marcopreti.it/app/fontivago/privacy.html) (in Italian).

## Where the data comes from

- Fountains: © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), ODbL licence, read through the
  public [Overpass](https://wiki.openstreetmap.org/wiki/Overpass_API) servers.
- Map background: © [OpenTopoMap](https://opentopomap.org) (CC-BY-SA), with OpenStreetMap and SRTM data.
- Map rendering: [MapLibre Native](https://github.com/maplibre/maplibre-native).

## Building and installing

You need JDK 17 and the Android SDK with platform 37, pointed to by `JAVA_HOME` and `ANDROID_HOME`. From the `android/`
folder (on Windows, `.\gradlew.bat`):

```
./gradlew test assembleRelease
```

With USB or wireless debugging switched on on the phone (`adb` is in `platform-tools`, in the SDK folder):

```
adb install -r app/build/outputs/apk/release/app-release.apk
```

For development, `assembleDebug` builds "Fontivago prova", a separate app that leaves the one in use alone. The `play`
build type is the one the author uploads to Google Play: without its key file (`segreti/`, not in the repository) it is
simply not built. The release
build is signed with the debug key of the PC it is built on, so it cannot be updated from another PC without uninstalling
it first. To see which server the fountains came from, and any errors: `adb logcat -d -s Fontivago`.

If you publish your own build, register your own application on OpenStreetMap (in your account settings, under "OAuth 2
applications", with redirect URI `fontivago://osm`) and put its client ID in `OsmAuth.java`.

### The watch test app

An experimental app for round watches with Wear OS 4 or later: just the map with the three nearest fountains, which the
watch downloads by itself, and a tap on a drop starts Google Maps on the watch, in cycling mode. It does not talk to the
phone. To build it on its own: `./gradlew :wear:assembleDebug`. On the watch, switch on ADB debugging and wireless
debugging in the developer options, then pair it with `adb pair` and `adb connect`, and install
`wear/build/outputs/apk/debug/wear-debug.apk`.

## Translations

The app's texts are in `android/app/src/main/res/values/strings.xml` (British English, used for any language without a
translation) and `values-it/strings.xml` (Italian). To add a language, copy `values-it/strings.xml` to
`values-<code>/strings.xml` (for example `values-fr`), translate the texts keeping the placeholders such as `%1$s`, and
send a pull request. `TranslationsTest` checks that every language has the same keys and placeholders as English. Texts
that sound natural are worth more than literal ones.

## Contributing

Bug reports and pull requests are welcome. Please run `./gradlew test lintDebug` before sending a change: both must pass.
The identifiers and comments in the code are in English; some names of files saved on the phone are in Italian on purpose,
and are marked as such.

## How it is made

Java, two modules and a single library: MapLibre. `android/app` is the phone app; `android/wear` is the watch test app,
which at build time takes from `app`, unchanged, the map, the drops, the fountain store, the calculations and the texts
(the list is in `wear/build.gradle.kts`).

| File in `android/app/src/main/java/it/marcopreti/fontivago/` | What it does |
|---|---|
| `MainActivity` | the main screen: location, framing, messages |
| `FountainActivity` | a fountain's page and starting navigation |
| `SettingsActivity` | how many fountains to show, refreshing the list, connecting to OpenStreetMap, privacy policy, installed version |
| `AddFountainActivity` | the "New fountain" page |
| `AddedFountain`, `AddedFountains` | a fountain added from this phone with its tags; all of them and sending them |
| `ReportActivity` | choosing the problem, previewing and sending the note |
| `Report` | a report and the ready-made problems |
| `Reports` | the reports made from this phone, and sending the pending ones |
| `Osm` | the calls to OpenStreetMap |
| `OsmAuth`, `OsmCallbackActivity` | signing in through the browser and coming back to the app |
| `MapActivity` | base of the screens with a map |
| `FountainInfo` | from OpenStreetMap tags to the lines on a fountain's page |
| `FountainMap` | what you see on the map: background, large and small drops, the dot showing where you are |
| `FanOut` | where to move overlapping drops when one is tapped |
| `FountainStore` | the fountains on the phone: reads them back, and downloads them when needed |
| `GridCell` | the grid of areas the fountains are downloaded in, and the query to OpenStreetMap |
| `Fountain` | reads the downloaded list and finds the nearest ones |
| `Framing` | how much ground to show |
| `Widget`, `SearchResult`, `WidgetSearchActivity` | the widget, the last search it shows, and the "Finding your location…" panel that repeats it after a tap |
| `Texts`, `Ui` | how the code reads the texts; texts, buttons and sizes on screen |

| File in `android/wear/src/main/java/it/marcopreti/fontivago/` | What it does |
|---|---|
| `WatchActivity` | the watch's only screen: location, framing, messages, starting Google Maps |
| `WatchFraming` | how far to keep from the edge of the round screen so that the drops are seen whole |

## Licence

The code is released under the [MIT licence](LICENSE). The data shown by the app keeps its own licences: OpenStreetMap
(ODbL) and OpenTopoMap (CC-BY-SA). Fontivago is a personal project, not affiliated with OpenStreetMap, OpenTopoMap, Google
or Garmin.
