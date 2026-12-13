# Prime Video live slate: animated redesign preview

`index.html` is the default Prime Video live commercial-break slate (style
`stadium`, see [PRIMEVIDEO_LIVE_SLATE.md](../PRIMEVIDEO_LIVE_SLATE.md)), a
self-contained 1920×1080 page. It is both the design preview and the page the TV
shows: the build copies it into the patch bundle, the patch puts it in the APK
(`assets/morphe/pv_slate.html`), and `PrimeVideoLiveSlateHelper.kt` shows it in
a WebView. A change committed here ships with the next release.

On the TV the patch passes `fps=30`, `h24=1` when the TV uses a 24-hour clock,
and `logo=` (your `pv_slate_logo.png`) or `smile=` (the smile from the app's own
splash screen).

## Try a change on the TV without patching again

```
D=/sdcard/Android/data/com.amazon.amazonvideo.livingroom/files
adb shell mkdir -p $D/pv_overlay
adb push index.html $D/pv_overlay/index.html
adb shell chmod 0775 $D/pv_overlay
adb push pv_slate_logo.png $D/pv_slate_logo.png   # optional
adb shell touch $D/slate_preview                  # shows the slate 15 s after launch
```

The app uses `pv_overlay/index.html` in place of the bundled page while it
exists. The `chmod` matters on Android 11 and later: a folder created by adb is
not readable by the app otherwise (the ESPN overlay hit the same thing). Delete
the folder to go back to the bundled page.

The layout follows the 2026-12 redesign: stadium light banks, diagonal light
beams, clock pill, wordmark, title, glow line, caption and footer. The motion is
the original slate's, ported from the helper:

| Motion | Origin |
|---|---|
| Drifting blue glow behind the title | `MotionBackdropView` |
| Corner hex grid with cells lighting up and fading | `MotionBackdropView` |
| Light streaks gliding across top and bottom | `MotionBackdropView` |
| Rising, twinkling particles | `MotionBackdropView` |
| Highlight sweeping along the glow line every 3.2 s | `GlowLineView` |
| Glint across the smile every 4.5 s | `SmileView` |
| Caption fade (hold 4 s, 0.8 s out, 0.8 s in) | `startFade` |
| Centre block rises and settles on entry | entrance animation |
| Live clock, 12 or 24 hour | clock pill |
| New: lamp flicker, bank bloom breathing, glints running down the beams | redesign |

No network or fonts are loaded, and no logo art is committed. To see the real
logo, put a transparent `pv_slate_logo.png` beside `index.html` (git ignores
it). This is the same file the patch shows on the TV in place of the text
wordmark when it is in the app's files folder. Without it the page falls back to
a text wordmark and a placeholder swoosh.

Query params: `speed` (0 freezes, default 1), `hex=0`, `beams=0`, `h24=1`.
Press **D** for a panel that toggles each layer.

Preview locally: `python3 -m http.server --bind 127.0.0.1` in this folder.
