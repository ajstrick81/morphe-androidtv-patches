# Prime Video live slate: animated redesign preview

`index.html` is a self-contained 1920×1080 preview of the redesigned Prime Video
live commercial-break slate (see [PRIMEVIDEO_LIVE_SLATE.md](../PRIMEVIDEO_LIVE_SLATE.md)).
It is a design reference only. The slate on the TV is drawn natively by
`PrimeVideoLiveSlateHelper.kt`, so changes here need porting to that file.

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
