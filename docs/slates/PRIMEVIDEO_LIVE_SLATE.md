# Prime Video live commercial-break slate

> **Experimental.** Prime Video 6.24.15 (Android TV) only. Tested during one
> live NBA game on an onn 4K Plus (32-bit); other TVs, clone installs and 50 Hz
> regions haven't been tested yet. Opt-in: select
> "Prime Video live commercial-break slate" when you patch.

During **live** sports, Prime Video stitches the commercials into the game
stream on Amazon's servers, so no patch can remove them. This patch covers each
break with a full-screen slate and mutes the player until the game returns, the
same approach as the ESPN and Paramount+ live slates. VOD (movies, episodes,
replays) is not affected.

## How it knows a break started

Live games are broadcast at 60 frames per second (50 in some regions). The
inserted ads run at 30 (or 25). The patch watches the timing of each video
frame inside the app's player:

- The slate appears after **half a second** of half-rate video, or sooner
  when the stream's clock also jumps back, as it did at the first ad frame of
  every break we measured. On the test game it went up 0.24 to 0.57 s after
  the ads began.
- Some breaks end with one or two more ads that already run at 60 fps. They were
  converted from 24 or 30 fps, so they repeat pictures, and a repeated picture is
  an almost empty frame in the compressed video. Once full-rate video is back, the
  slate lifts after **1.25 s without a repeated picture**, and fades out over the
  game. It never waits longer than **35 s**. Replays or graphics right after a
  break can repeat pictures too, so the game may come back a few seconds late.
- A stream must play at full rate for 10 seconds before it can trigger, so
  ordinary 24/30 fps shows never do.

Short glitches (a reconnect that briefly drops to 30 fps) can flash the slate
for a moment. Raise the delay with `slate_hold_ms` (below) if that bothers you.

## Slate styles

While the slate is up, press any D-pad direction or OK to open the picker. Use
UP/DOWN to move, OK to choose, BACK to close. Your choice is remembered.

| Style | What you see |
|---|---|
| **Prime Video slate** (default) | Animated stadium "We'll Be Right Back" page: stadium light banks, diagonal light beams, drifting glow, hexagons lighting up, light streaks and rising particles, with the current time (your TV's timezone and 12/24-hour setting) in a pill in the top-right corner. Its bottom line slowly fades between *LIVE SPORTS BROADCAST* and *COMMERCIAL BREAK IN PROGRESS*. It is an HTML page shown in a WebView; see [primevideo_overlay/](primevideo_overlay/README.md). If the TV has no WebView, you get the classic slate instead. |
| **Classic slate** | The earlier card, drawn natively: the same motion on a plain navy background, without the stadium. Pick this if the stadium page stutters on your TV. |
| **Live scores** | Rotates through games in progress, from ESPN's public scoreboard. This is the only style that goes online, and only while it's on screen. |
| **Blank** | Plain black. |

No logo art ships with the patch. The "prime video" wordmark is text, and the
smile under it is read at runtime from the app's own splash screen
(`assets/ignite-assets.tar`, `images/splash_HD.png`). To use your own artwork
instead, copy it into the app's files folder (below):

- `pv_slate_logo.png` (or `.jpg`/`.webp`): shown in place of the text wordmark
  and smile, in both slates. Use a transparent PNG of the whole logo.
- `pv_slate_bg.png` (or `.jpg`/`.webp`): background picture for the classic
  slate, cropped to fill
- `pv_overlay/index.html`: your own version of the stadium page, used in place
  of the one in the patch. Change the design without patching again.

## Marker files

Folder: `/sdcard/Android/data/com.amazon.amazonvideo.livingroom/files/`
(clone installs use their own package name). An empty file is enough unless a
value is shown.

| File | Effect |
|---|---|
| `slate_off` | Turns the slate off; breaks play normally. |
| `slate_mode` | `stadium`, `graphic` (classic), `scores` or `blank` (the picker writes this for you). |
| `slate_hold_ms` | Delay before the slate appears, in ms (500–10000, default 500). |
| `slate_leagues` | Scores leagues, comma-separated, e.g. `basketball/nba,football/nfl,basketball/wnba`. |
| `slate_preview` | Shows the slate for 15 s about 5 seconds after the app opens, to check the look without a game. The page is built ahead first, as in a game. Delete it afterwards. |

Example from a PC with adb (PowerShell):

```powershell
adb shell "mkdir -p /sdcard/Android/data/com.amazon.amazonvideo.livingroom/files && touch /sdcard/Android/data/com.amazon.amazonvideo.livingroom/files/slate_preview"
```

## Checking it works

`adb logcat -s MORPHE-PV-SLATE` shows what the patch decided:

- `engine captured` when playback starts
- `cadence armed` once a 60 fps stream is recognised
- `PVLIVE break=on` when a break starts, `PVLIVE full rate back` when the 30 fps
  ads end, and `PVLIVE break=off (...)` when the slate lifts, with the reason and
  how long it waited
- `slate page built ahead in N ms`, shortly after `cadence armed`: the page is ready before the first break
- `slate shown mode=... slate=built ahead|built now` / `slate hidden (...)`
- a `cadence:` counter line every 30 s

Background: the live NBA capture analysis in
[PR #388](https://github.com/ajstrick81/morphe-androidtv-patches/pull/388)
(`docs/analysis/primevideo/live-nba-2026-12-11.md`).
