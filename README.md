# Starcrest

A space-themed hex trading and building board game for 3 or 4 players. Play against computer opponents with different play styles, or pass-and-play with friends on one phone.

**Play:** https://fireflycreations.github.io/starcrest/

## Install it as an app

Open the link above once while online, then:

- **iPhone:** in Safari, tap Share → Add to Home Screen.
- **Android:** in Chrome, tap ⋮ → Install app. Or [download the Android app](https://github.com/FireflyCreations/starcrest/raw/main/Starcrest.apk) (Android 8 or later).

After the first visit it works offline. It updates itself the next time you open it online.

## What's in the game

- Randomly generated boards in several shapes, plus a fixed starter board.
- Computer opponents: Builder, Tycoon, Raider and Trader.
- **Outer Rim** expansion (optional): haulers across open space, nebula sectors, frontier beacons and a 12-point goal, with a Standard or a fully random Uncharted map.
- **Map of the Day**: a new board and rule twist every day, with stars, streaks and a shareable result.
- Optional **space dust** that hides sectors until you build next to them.
- Achievements, XP ranks and lifetime stats, saved on your device.
- Save, load and copy the game log.

## Files

- `index.html`: the whole game (HTML, CSS and JavaScript in one file).
- `manifest.webmanifest`, `sw.js`, `icons/`: what makes it installable and offline-ready. **Change `VERSION` in `sw.js` every time you change any file.** That is what makes installed apps show the update screen and download the new version. If you forget, installed apps keep the old version.
- `fonts/`: bundled fonts, so it needs no outside services.
- `android/`: the Android app, a thin shell around the live page with a copy of the game inside for a first launch with no internet. `Starcrest.apk` is the finished app.

## Versions and updates

- **The game:** `VERSION` in `sw.js`. Pushing to `main` updates the website, installed web apps and the Android app. No new APK needed.
- **The Android app:** only when something in `android/` changes. Run `android/release.sh "What changed"`. It raises the version, builds, and pushes. The app checks `android/latest.json` when it opens (at most hourly) and installs newer versions.
- The build needs `starcrest.keystore` and `starcrest.pass` in `android/`. They are deliberately not in this repo. Keep a private copy: updates only install when signed with the same key.

## Add-ons and campaign

- **Solar Storms** and **Alien Envoys** are switches under New game, off by default. With them off, the game plays exactly as before.
- **Campaign**: 30 missions in 5 chapters, 3 stars each. Difficulty comes only from announced settings (goals, rivals, supply crates, add-ons); computer players always follow the same rules.
- **After-game recap** can be turned off in the game menu.
- **Tutorial**: a 14-step practice game, offered on first launch and always in the game menu. Its cards and dice are set up for the lessons, and it does not count toward achievements.

**Every update:** bump `VERSION` in `sw.js` and add a matching entry at the top of `NEWS` in `index.html`. Players see it once, after updating.
