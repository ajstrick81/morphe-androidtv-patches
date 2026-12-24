# Ziggo GO phone app 5.31.15512 on a TV: layout notes

`com.lgi.ziggotv`, versionCode 100033051, APKMirror `.apkm`, analysed 2026-12-24. Static analysis
only. Nothing here has been run on a TV yet.

## Scope

Layout only. Sign-in, DRM, network, region and stream-limit checks are untouched, and so is what the
app reports as its OS. This doesn't change where Ziggo GO works. The compiled Dart code
(`libapp.so`) isn't modified. The TV app (`com.ziggo.tv`) has its own
[recon note](2026-12_5.31.15512-recon.md).

## Why it looks wrong

The app chooses its layout from the screen's shortest side in dp:

| Shortest side or width | Size class | Orientation |
|---|---|---|
| under 600 | small | `portraitOnly` |
| 600 and up | medium | `rotating` |
| 1280 and up | large | `rotating` |

A 1080p TV at 320 dpi, or a 4K TV at 640 dpi, has a shortest side of 540 dp. It gets the phone layout,
locked to portrait, on a landscape screen.

The size is read in two places, so changing one isn't enough:

- A Java plugin (`com.libertyglobal.plugins/displayMetrics`, `shortestSide`) sets the tablet flag. It
  returns 600 when the resource `is_tablet_mode` is true. That resource is false by default and true
  from `sw600dp`.
- Flutter's own window size, from the density `FlutterView` reads off the activity.

## The patch: "Fit phone app to TV"

1. Sets `is_tablet_mode` to true. Its only other use is in the player, where it counts the same as
   "is a TV", so it changes nothing there on a TV.
2. Adds `attachBaseContext` to `MainActivity`, giving the activity a density that makes the shortest
   side 720 dp. It runs only on Android TV or a device with no touchscreen, and only makes things
   smaller. Flutter's platform views read the same density, so video should stay in step with the UI.

| Screen | Before | After |
|---|---|---|
| 1080p, 320 dpi | 540 dp | 720 dp (240 dpi) |
| 4K, 640 dpi | 540 dp | 720 dp (480 dpi) |
| 720p, 213 dpi | 541 dp | 720 dp (160 dpi) |
| 1080p, 213 dpi | 811 dp | unchanged |

Evidence line in logcat: `ZiggoPatch: TV layout, density <n>`.

`adb shell wm density 240` (480 on 4K) should have much the same effect without a patch, but it
rescales the whole TV. Undo with `adb shell wm density reset`.

## Open questions for the tester

- Does the app open in landscape at a normal size, and does video fill the screen?
- Do the remote's arrows move a highlight? The patch adds no remote navigation, and static analysis
  couldn't settle whether the phone UI supports it.
