# Starcrest

A space-themed hex trading and building board game for 3 or 4 players. Play against computer opponents with different play styles, or pass-and-play with friends on one phone.

**Play:** https://buttercupcreations.github.io/starcrest/

## Install it as an app

Open the link above once while online, then:

- **iPhone:** in Safari, tap Share → Add to Home Screen.
- **Android:** in Chrome, tap ⋮ → Install app.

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
