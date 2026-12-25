# Netflix ad-delivery trace

Read-only logger for "ads are back" reports. Never ship it.

| File | What it does |
|---|---|
| `adtrace.js` | Appended to the bundled `killads.js`; logs under the `ADTRACE` tag (what each line means is in its header) |
| `build-trace-apk.sh` | Adds it to an already patched APK and re-signs it |
| `playback.sh` | Logs playback state and position from the PC every 2 s |
| `test_adtrace.js` | Host simulation: `node experimental/netflix-ad-trace/test_adtrace.js` |

## Finding, 2026-12-25 (13.2.3 build 27285, onn 4K Plus, household patch on)

Ads returned because the ad kill never ran. `adkDefer()` in `killads.js` holds it back while
`!hhLanded() && (first 60 s || hhBusy())`. In a launch without playback only one of the three
household edits landed, so `hhLanded()` stayed false, and the household scans kept `hhBusy()`
true, so the 60 s limit never released it. `STATE` still showed `adKillWaiting=1 passes=0` at
t+165 s, while `LEAK` showed the ad-break code present, unpatched and still matching the V3
anchor. With the household patch off, the same build landed the ad kill at t+9.5 s (2026-12-22).

A break was then captured live. The first ad started at 09:53:31.1 and the ad kill landed at
09:53:37.4, 359 s after launch, when the household scans happened to leave a gap. Delivery is
the known path: `adInsertionType: "dynamic"`, with three 30 s `type: "ad"` segments
(`s0:ad-0-0` to `s0:ad-0-2`) placed in the playback plan before the title. No new ad path was
seen, so this is an ordering problem, not anchor drift.

With the kill landed, the next title in that process had an ad list in memory and showed no ads.
After a restart the kill was late again and the next two titles had ads. `adkFirst()` in
`killads.js` now lands the ad kill right after the household gate; with it, two titles that had
shown ads played without ads or markers (kill at t+15.6 s).

## Finding, 2026-12-25: a second pause-ad route

A pause ad showed although `PATCH B` had landed before the first pause. `CODE` lines captured with
the ad on screen showed a second controller that fetches `pinotPlaymodePausePageV2` and never reads
`displayAd`. `PATCH B-PAGE` in `killads.js` makes that page read as null. See section 6 of
`docs/NETFLIX_ATV_SYSTEM_DESIGN.md`.

## Saving the code itself

`DUMP` writes the whole script around a pause-ad hit. The app's own new files can't be read over
adb, so create empty ones first:

```sh
adb shell 'D=/sdcard/Android/data/com.netflix.ninja.clone/files; mkdir -p $D; chmod 777 $D
  for i in $(seq 1 16); do : > $D/pausead_$i.js; chmod 666 $D/pausead_$i.js; done'
```

Dumps are Netflix's code: keep them local and never commit them.
