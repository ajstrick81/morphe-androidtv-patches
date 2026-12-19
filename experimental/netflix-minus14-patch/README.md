# Netflix -14 dialog patch (promoted)

**Status:** moved into `patches/src/` on 2026-12-19 as the opt-in patch
**Suppress Netflix -14 dialog**
(`patches/src/main/kotlin/ajstrick81/morphe/patches/netflix/misc/whitelist/`).
This folder only keeps the record.

## What was learned

- The -14 message is a flag, `nf_service_not_whitelisted_exception=true`, that Netflix
  writes when Android refuses its background `NetflixService` start because the clone
  isn't on the device-idle allow list. `return-void` at index 0 of the setter stops it.
  The refusal itself is unchanged, so nothing new runs in the background.
- The fingerprint (string `nf_service_not_whitelisted_exception` plus a
  `(Landroid/content/Context;)V` signature) statically matches exactly one method in
  13.0.1 build 25028, 13.2.2 build 27249 and 13.2.5 build 29005.
- It was held here until a device run. forumaster ran it on 2026-12-19 on a Fire TV
  Stick 4K Max (AFTKA, Fire OS 7.7.1.3), 13.0.1 build 25028, with CI build `d41d758`
  ([#385](https://github.com/ajstrick81/morphe-androidtv-patches/issues/385#issuecomment-7873987933)).
  A control APK showed -14 after the forced DET job. The test APK showed the same refusal
  and no -14, both after the forced job and after a real reboot.
- 13.2.2 build 27250 (a stable target) wasn't checked separately. If the fingerprint
  doesn't match there, the patch fails at patch time; it can't misfire.

The mechanism and the code locations per build are in
[`docs/analysis/netflix/2026-12_minus14-and-13.2.5-recon.md`](../../docs/analysis/netflix/2026-12_minus14-and-13.2.5-recon.md).
