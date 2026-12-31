# Changelog

The section of a version is what its release says on GitHub.

## 1.1.0

New: the **Garage**, for the bike's upkeep. It has its own button on the home screen.

- **What is due:** all 30 lines of the maintenance table in the Himalayan 450 owner's manual (India, 2023), and the checks it asks for every 1,000 km. Tap one to log it, change how often it is due, or add your own.
- **Service plan and history:** the four free services, with cost, notes and a photo or PDF of the invoice.
- **Fuel diary:** km per litre from full tank to full tank, and the last 30 days' spend.
- **Glovebox:** insurance, PUC and RC with their end dates, the bike's numbers, and tyre pressure, oil and torques from the manual.
- **Backup:** save everything as one file and restore it on another phone.
- A dot on the Garage button when something is late or a paper is about to end.
- Everything stays on the phone, and nothing of it runs in the background.

New on the **dash**:

- The map fills the whole round dash. The app menu and any other app now show whole, with no corners cut off.
- **Setup > On the dash > Fill with every app** makes the other apps fill the dash too. It can be changed while the map is on.

**Installing:** Google Play Protect could block DashMap with "App blocked to protect your device", because it asked for notification access.

- The normal APK no longer asks for it. It shows no app names, and Stop does not end the route in Google Maps: end it there.
- The APK with **app-names** in its name still does both. Play Protect may block it when downloaded on the phone, so install it from a computer: `adb install -r` and the file.

**Name:** the app's code, settings screen and logs now say DashMap, with its developer and GitHub page in Setup. After updating from 1.0.0 you may have to put its icon and its Quick Settings tile back.

The connection to the dash is the same as in 1.0.0.

## 1.0.0

The first public version.

- Live Google Maps from Android Auto on the Himalayan 450's round dash, with the phone's screen off.
- Battery saving first: a light picture made for the dash, full pace only near turns, and an optional Saver map.
- Notifications show the app's name only, never the message.
- No music, calls or voice.
- One button to start, hold to stop, and plain words for what is wrong.
- Glass design in light and dark, with a themed icon.
