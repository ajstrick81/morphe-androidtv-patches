# Receiver-side TvScripts injection — testing runbook

Target: `com.google.android.apps.mediashell` (AndroidMediaShell), LineageOS-style ATVs
receiver in `/product/priv-app/`. Verified on a Mi TV box running LineageOS 17 (2026-11-30).

## What you need

- `adb` over the network (or USB), root shell on the box.
- The original receiver APK set aside for rollback (compare `md5sum` before and after!).
- Tools used by `build/build-receiver-apk.sh`: Java 17, smali/baksmali 2.5.0, uber-apk-signer,
  a personal keystore.

## Install

1. From this directory, run `build/build-receiver-apk.sh`. It writes the signed APK to
   `out/signed/<name>-aligned-signed.apk` and prints its md5. Copy it to
   `out/receiver-signed.apk` so the commands below work as written.
2. Flash (adjust the dm device to yours — check `grep product /proc/mounts`):

```bash
adb root
adb shell 'mount -o remount,rw /dev/block/dm-0 /product'
adb push out/receiver-signed.apk /sdcard/
adb shell 'cat /sdcard/receiver-signed.apk > /product/priv-app/AndroidMediaShell/AndroidMediaShell.apk && sync'
adb shell 'mount -o remount,ro /dev/block/dm-0 /product'
adb shell md5sum /product/priv-app/AndroidMediaShell/AndroidMediaShell.apk   # must equal the built one
adb shell 'svc power reboot'
```

3. After reboot, confirm the flashed md5 took effect **before** asserting anything (a boot can
   be slow; give it time).

## What logcat shows (`adb logcat -v time TvShim:V AMSShim:V *:S`)

```
TvShim: HOOK INSTALADO via Handler(main) - verificador superado
TvShim: addWebContents sesion=<uuid>          ← one line per cast session
TvShim: evals enviados: 20                    ← every 20 evals
```

The hook's log strings are in Spanish, as validated on the device: "HOOK INSTALADO … verificador
superado" = hook installed, passed the verifier; "sesion" = session; "evals enviados" = evals
sent; "start() re-llamado (ya corriendo), wc actualizado" = start() called again (already running),
WebContents updated; "start() lanzo excepcion, continuando put original" = start() threw,
continuing with the original put.

Steady state is **quiet by design**: the callback only logs on a state change
(`hook:pending host=…` → `hook:OK`, or when the page navigates/hides). Before the adaptive
cadence fix the callback produced ~57k lines/hour on a default 1.5 s loop.

## Functional check

- Cast any video from any phone/tab on the LAN: ads gone (including mid-rolls the same client
  shows unpatched), feed shelves free of promoted tiles.
- Cast from a **second** phone while the first plays: expected receiver behaviour is a single
  shared YouTube TV session — both controllers, one WebContents, still no ads.
- Kill the cast; recast: re-registration + `hook:OK` again, no errors.

## Cadence measurement (the adaptive piece)

The registry loop logs a counter every 20 evals; timestamps of those lines give the cadence:

```
14:28:52  hook installed
14:29:22  evals enviados: 20      ← 20 evals in ~30 s  → 1.5 s cadence
14:29:52  evals enviados: 40
…(40 hook:OK responses reached)…
14:33:04  evals enviados: 60      ← 20 evals in ~192 s → 10 s cadence
```

Expected: 1.5 s until the payload reports `hook:OK` 40 times, then 10 s per eval for the
steady state (≈40 CPU wakes/hour instead of ≈2400).

## Rollback

```bash
adb shell 'mount -o remount,rw /dev/block/dm-0 /product'
adb shell 'cat /sdcard/original-receiver.apk > /product/priv-app/AndroidMediaShell/AndroidMediaShell.apk && sync'
adb shell 'mount -o remount,ro /dev/block/dm-0 /product'
adb shell md5sum /product/priv-app/AndroidMediaShell/AndroidMediaShell.apk   # must match the original
adb shell 'svc power reboot'
```

The unpatched APK's md5 should match the file you saved before the first flash — never assert
a "restored" state without that check (a failed remount leaves the old APK in place).
