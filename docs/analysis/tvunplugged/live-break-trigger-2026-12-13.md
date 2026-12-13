# YouTube TV live: break-trigger probe (2026-12-13)

**Device:** onn 4K Plus "coffey" (armeabi-v7a), YouTube TV `3.83.01` patched with
"Live ad-break slate". **Content:** a live game on a sports channel, four ad breaks
(one with a studio segment first), break edges marked by eye in chat.

**Question:** can the slate be triggered automatically from what the decoder sees,
the way Prime Video live sports are (ads at 30 fps inside a 60 fps game, found on PV live NBA
2026-12-11)?

**Answer: no.** A temporary probe hooked Cobalt's `dev.cobalt.media.MediaCodecBridge`:
`configureVideo` / `configureAudio` (decoder creation) and `private final d(J)V`, which
both `queueInputBuffer` and `queueSecureInputBuffer` call with every sample's
presentation time. Findings:

| Signal | Result |
|---|---|
| Video frame rate | ~59.94 fps through game, studio and ads. |
| Exact frame timing | Timestamps are whole milliseconds (16/17 ms gaps). Over 5 s windows the mean was **16685.62 us, 205/299 long gaps, identical for 166 readings** across game, a break and game again. |
| 1 s window "59.90 vs 59.96" | Looked like a match for three breaks, then flipped mid-ads and stayed "ad-like" into the game. It's rounding noise in the 1 s window (984 vs 985 ms), not content. |
| Audio | `audio/raw` 6 ch 48 kHz, 32 ms frames, throughout. No decoder re-creation at any break edge (only at tune-in). |

So the DAI ads are conformed to the channel's encode and re-timed by the packager
before they reach the client. The probe was removed before shipping.

**Still open (next places to look):** network requests at break edges (ad beacons,
`/api/stats/ads`-style pings, manifest/ad-metadata calls) and Cobalt-side events
from the web app (H5vcc / JS bridge). The slate exposes
`SlateController.setBreakActive(boolean)` for whatever trigger is found.

Raw logs (not committed): `E:\Morphe\work\yttv-break1-1715.log`,
`E:\Morphe\work\yttv-break2-live.log`.
