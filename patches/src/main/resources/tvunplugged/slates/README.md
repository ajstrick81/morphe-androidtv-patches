# YouTube TV slate clips: source and attribution

These clips are bundled into the YouTube TV app (`com.google.android.youtube.tvunplugged`)
by the opt-in **Live ad-break slate** patch. During a live commercial break, the patch
shows one of them full-screen and mutes the channel.

## Source and credit

All footage, branding and on-screen text belong to **YouTube / Google**. They are YouTube
TV's own "Enjoy the zen, we'll be right back" house-ad loops, as published on YouTube:

| Scene | File(s) | Original | YouTube video |
|---|---|---|---|
| Pool | `10_pool.mp4` | YTTV-HouseAd-AW-03 | [`NLbtYWnPg34`](https://www.youtube.com/watch?v=NLbtYWnPg34) |
| Beach | `20_beach.mp4` | YTTV-HouseAd-AW-04 | [`VZ7K4XQuH9c`](https://www.youtube.com/watch?v=VZ7K4XQuH9c) |
| Stream | `30_stream.mp4` | YTTV-HouseAd-AW-05 | [`wyhHrckEfY0`](https://www.youtube.com/watch?v=wyhHrckEfY0) |
| Rainforest | `40_rainforest.mp4` | YTTV-HouseAd-AW-06 | [`esKQap0ocHY`](https://www.youtube.com/watch?v=esKQap0ocHY) |
| Sunrise | `50_sunrise.intro.mp4`, `50_sunrise.hold.mp4` | YTTV-HouseAd-AW-02 | [`PnE-rktV-Bg`](https://www.youtube.com/watch?v=PnE-rktV-Bg) |

## Where they play

Only inside the YouTube TV app the footage comes from, and only on the viewer's own
device, while that app shows a live commercial break. The patch doesn't download,
upload or share them anywhere.

## What was and wasn't changed

**Not changed:** the scenes, the YouTube TV logo, the "Enjoy the zen, we'll be right
back" banner, and the overall look. Nothing was added: no new logos, text, watermarks
or credits of our own.

**Technical processing only**, done with ffmpeg (with help from Google's Gemini model in
the Antigravity CLI), so the clips loop cleanly on a 4K TV:

- light denoise and deband to remove compression noise
- upscaled from 1920x1080 to 3840x2160 (spline36)
- the audio trimmed to match the video length exactly
- each clip cut into a short loop unit whose end crossfades into its start, so the TV's
  player can repeat it with no visible jump
- **Sunrise only:** the sunrise plays once (`intro`), then a hold loop (`hold`) keeps the
  risen sun and horizon still while the clouds above keep moving. This is the clip's own
  final scene, extended for as long as the break lasts.
- encoded as HEVC (Main, CRF 22) with AAC audio

## Why bundling

The project owner chose to bundle these clips with the patch, and nothing is fetched at
runtime (the project's "stay local" rule). The owner's reasons: the clips are YouTube
TV's own publicly posted house ads, they are credited here to YouTube, their design is
unchanged, and they only ever play inside the YouTube TV app they came from.
