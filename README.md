<p align="center"><img src="docs/images/icon.svg" width="112" alt="DashMap icon: a small map with a red arrow"></p>

<h1 align="center">DashMap</h1>

<p align="center"><b>Live Google Maps on the Royal Enfield Himalayan 450's round dash, with your phone's screen off. Built to save your battery.</b></p>

<p align="center">
  <img src="docs/images/dash.png" width="360" alt="The Himalayan 450's round dash filled with Google Maps, the route and the time left, above the bike's speed and fuel">
  <img src="docs/images/dash-night.png" width="360" alt="The same dash in its dark colours, with the map above the speed">
</p>
<p align="center"><sub>Real photos from the bike, with Google Maps in satellite view; the normal map works too. Places are blurred for privacy, and marks on the glass are cleaned up.</sub></p>

<p align="center">
  <img src="docs/images/home.png" width="220" alt="DashMap's home screen, dark: Map off and a Start button">
  <img src="docs/images/home-light.png" width="220" alt="DashMap's home screen, light">
  <img src="docs/images/setup-light.png" width="220" alt="DashMap's Setup screen: what to allow, and Android Auto">
</p>

> **This is a personal version.** I made it for my own bike, with only what I need: the map and a long-lasting battery. Features I left out can be added
> on request: [open an issue](https://github.com/manikantaraavi/DashMap/issues) and say what you'd like.

DashMap is an Android app that puts Google Maps, through Android Auto, on the bike's own Tripper dash over its Wi-Fi. No music, no calls, no voice:
just the map and the next turn.

## Features

### 🔋 Battery saving first

- **Screen off, map on.** Press Start, turn the phone's screen off and ride: the live map stays on the dash.
- A light picture made for the dash: 4 a second near turns, 2 a second far from them.
- No video is made while the dash is on its analog screen, which can't show it.
- Optional **Saver map**: far from turns, a new picture every 5 seconds. Live again near a turn.
- The bike's Wi-Fi is used only while the map is on.
- No weather, web pages, recordings or update checks running in the background.

On one 12-minute ride the phone went from 76 % to 74 %, about 5 % an hour while its screen was off. That is one short ride on one phone, so yours will differ.

### 🗺️ The map

- Live Google Maps from Android Auto, filling the whole round dash.
- The app menu and other apps show whole, with nothing cut off. **Fill with every app** in Setup makes the apps fill the dash too.
- Full pace near a turn: from 400 m or 30 seconds before it, whichever comes first, so the faster you ride the sooner it starts.
- Comes back by itself when the bike's Wi-Fi or Android Auto drops.
- The joystick's left and right zoom the map.

### 🔕 Quiet

- A notification shows only the name of its app on the dash. DashMap never reads the message. From 1.1.0 this is only in the [app-names APK](#which-apk).
- The map's voice is silent, and music that Android Auto starts by itself is paused.

### 🔧 Garage

- **What is due next**, in km or months: every line of the maintenance table in the Himalayan 450 owner's manual (India, 2023), 33 items from the chain to the fuel pump strainer. Tap one to log it, or add your own.
- **Service plan and history**, with cost and a photo or PDF of the invoice.
- **Fuel diary**: km per litre from full tank to full tank, and the last 30 days' spend.
- **Glovebox**: insurance, PUC and RC with their end dates, the bike's numbers, and tyre pressure, oil and fluids at a glance.
- Everything stays on the phone and nothing runs in the background, so it costs no battery. A dot on the Garage button says something is due.
- **Backup**: save everything as one file, invoices included, and restore it on another phone. Uninstalling the app deletes the records, so save a copy first.

### 👆 Simple

- One button: **Start**, then **hold to stop**. Stop ends the Android Auto session, and with the [app-names APK](#which-apk) the Google Maps route too.
- Says in plain words what is wrong and what to do: "Switch dash to digital", "Start Android Auto", "Finding dash".
- Glass design, light and dark, with a themed icon that takes your wallpaper's colours.
- No account, no ads. **Share logs** sends a log only when you choose to.

## Left out, on request

DashMap keeps to the map. These are in REau, the app it is built on, and are switched off or removed here:

- Music and album art on the dash
- Caller name, and answering calls from the joystick
- Voice directions and the voice assistant
- Weather and the info ring
- Other languages

Want one back? [Open an issue](https://github.com/manikantaraavi/DashMap/issues). It's a hobby project, so there is no promised date. If you want
everything now, use [REau](https://github.com/Murkiriel/reau) itself.

## What you need

- A Royal Enfield Himalayan 450 with the Tripper dash. Other bikes are not tested.
- An Android 10 or newer phone, with Android Auto and Google Maps.

## Download

| Which | For | Branch |
|---|---|---|
| [**Public release**](https://github.com/manikantaraavi/DashMap/releases/latest) | everyone | `main` |
| [Beta](https://github.com/manikantaraavi/DashMap/releases/tag/beta) | testers: newest work, may have faults | `wip` |
| [1.0.0](https://github.com/manikantaraavi/DashMap/releases/tag/v1.0.0) | only the map, no Garage | `personal` |

Download the `.apk`, open it on the phone and allow the install. What changed is in the [changelog](CHANGELOG.md).
GitHub builds each release from the source here.

**Universal APK:** one file for all phones, ARM 64-bit and older ARM 32-bit (and x86). Android 10 or newer.

### Which APK?

From 1.1.0 there are two, and either installs over the other:

- **DashMap**: the one to take. It asks for no notification access.
- **DashMap … app-names**: also shows which app notified you, and Stop ends the Google Maps route. In India and some other countries Google Play Protect
  may block it when it is downloaded on the phone ("App blocked to protect your device"), as it does with 1.0.0, because of its notification access.
  Install it from a computer instead: `adb install -r` and the file.

## Using it

1. In Android Auto's settings, tap **Version** 10 times to turn on developer mode. Then **⋮ → Start head unit server**. The server has to be on for each ride.
2. In DashMap, open **Setup**, allow what it asks, and add the dash's Wi-Fi name and password.
3. Turn the ignition on, set the dash to its **digital** screen, and press **Start**.

No map after 15 seconds? Check that the dash is on digital, then stop the head unit server and start it again.

**Set your route before you ride, and don't use the phone while riding.**

## Good to know

- Tested on one bike and two phones, so expect rough edges.
- If Android Auto shows a satellite map, that is Google Maps' own setting on the car screen, not the phone's. The dash's small layout hides its gear icon.

## Credits and licence

DashMap is made by [Manikantaraavi](https://github.com/manikantaraavi).

DashMap is a modified version of [REau](https://github.com/Murkiriel/reau) 0.4.1 by Murkiriel, made in December 2026. **The connection to Android Auto and to
the dash is REau's work.** The name, the icon, the screens, the setup and the battery saving on top are DashMap's; the updater, the translations and REau's own
screens were removed.

Free software under the GNU AGPL 3.0 (see `LICENSE` and `NOTICE`), with no warranty. Not affiliated with Royal Enfield or Google.

## Build

JDK 21 and the Android SDK (platform 36.1, build tools 36.0.0), with `sdk.dir` in `local.properties`.

    gradlew :app:assembleRelease -PdashmapDebugSigned=true

Add `-PappNames=true` for the app-names build.

The APK is `app/build/outputs/apk/release/app-release.apk`, signed with this computer's debug key: keep `~/.android/debug.keystore`, or a later build
will not install over it.

GitHub does the same on every push (`.github/workflows/release.yml`): it runs the tests and keeps the APK with the run. A new version number on `main` is
also published in Releases, and what passes on `wip` takes the place of the beta.

Branches: `main` is what passed, `wip` is work being tried out, and `personal` is the maps-only version 1.0.0, without the Garage.

## Code

- `ui/HomeScreen.kt`, `ui/HomeText.kt`, `MainActivity.kt`: the home screen and the setup.
- `garage/`, `ui/GarageScreen.kt`, `ui/GarageSheet.kt`: the bike's services, fuel and papers.
- `settings/MapsOnly.kt`: what is switched off for a maps-only, battery-saving app.
- `service/NotificationRules.kt`, `service/NotificationApps.kt`: which notifications show, by app name only.
- The code's package and the app are both `com.dashmap.app`. A few names saved on the phone still begin with `reau_`, so an update keeps the dash's password and the settings.

Tests: `gradlew :app:testDebugUnitTest`. On Windows some `DashSession` tests that use local UDP time out, as they do in REau itself.
