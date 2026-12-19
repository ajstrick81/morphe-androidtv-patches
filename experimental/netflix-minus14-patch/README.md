# Netflix -14 dialog patch (held, not shipping)

**Status:** prototype, held until it has run on a device (decision 2026-12-19).
Nothing here is built or shipped. CI only builds `patches/src/`.

## What it is

A Morphe bytecode patch, **Suppress Netflix -14 dialog**, for the clone's one-time
"This device is not optimized for Netflix (-14)" message after a reboot
([#385](https://github.com/ajstrick81/morphe-androidtv-patches/issues/385)).

- `Fingerprints.kt`: finds the method that writes the shared pref
  `nf_service_not_whitelisted_exception=true`, by that string plus a
  `(Landroid/content/Context;)V` signature. No access flags.
- `SuppressNotWhitelistedDialogPatch.kt`: puts `return-void` at index 0 of it, so
  the flag is never set and the dialog never shows. The background service start
  is still refused, as it is today.

The mechanism and the code locations per build are in
[`docs/analysis/netflix/2026-12_minus14-and-13.2.5-recon.md`](../../docs/analysis/netflix/2026-12_minus14-and-13.2.5-recon.md).

## What has been checked

- Statically: the fingerprint matches exactly one method in 13.0.1 build 25028,
  13.2.2 build 27249 and 13.2.5 build 29005.
- **Not checked:** 13.2.1 build 27207 and 13.2.2 build 27250 (our targets), a
  compile, a patch run, or a device run.

## To ship it

1. Move both `.kt` files to
   `patches/src/main/kotlin/ajstrick81/morphe/patches/netflix/misc/whitelist/`
   (the package line already matches) and let CI build it.
2. Patch a supported build and run the test in the recon notes
   ([Testing the patch](../../docs/analysis/netflix/2026-12_minus14-and-13.2.5-recon.md#testing-the-patch)):
   the `jobscheduler` reproduction, then a real reboot. Both should show no -14.
3. Update the Netflix FAQ and README, which currently give only the allow-list
   workaround, and the patch list in `docs/NETFLIX_ANNOUNCEMENT.md`.
