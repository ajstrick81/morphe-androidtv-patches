# Netflix on Fire OS 7 / ARM32: snapshot scanner

This addresses the synchronous memory-scan crash investigated in [#317](https://github.com/ajstrick81/morphe-androidtv-patches/issues/317). It does not change the ad anchors, the ad edits, the subscription, or the household settings.

## Which devices use it

Only **Amazon devices running 32-bit ARM** (`Process.arch === 'arm'` and `ro.product.manufacturer` = `Amazon`) use the snapshot scanner. Every other device (onn, Google TV, Shield, 64-bit builds) keeps the direct `Memory.scanSync` path exactly as before: copying costs roughly 3.5–4.4 GB of reads per launch on the Sticks, and on devices that don't crash, scan speed decides whether the ad kill lands before Netflix fetches its ad list. The onn 4K Plus is also ARM32, which is why the manufacturer is checked too.

The choice is logged once per launch: `snapshot-scan: on (Amazon arm)` or `snapshot-scan: off (arch=…); direct scan`.

## What changes

The scanner copies memory through `process_vm_readv` into one private buffer (256 KiB plus up to 4095 overlap bytes), then calls `Memory.scanSync` only on that copy. An unmapped or protected source becomes a kernel read error rather than a native fault inside Frida's exception recovery. Matches are translated back to the original addresses for the existing patch code.

Short reads are accumulated. Reads spanning a hole can fall back to one page so a readable prefix is retained. Overlap finds boundary matches once, and the scanner excludes its own buffer. If the `process_vm_readv` backend is unavailable or fails its startup check, the scanner logs one diagnostic (`snapshot-scan: unavailable (…); falling back to direct scan`) and uses the direct scanner from then on, so ad removal keeps working. There is no `/proc/self/mem` fallback, because that interface can bypass ordinary page protection.

A copied match records bytes observed at read time; it does not guarantee that the live destination will remain valid. The existing patch consumers and their checks are unchanged. The optional household async scanner's live-memory scanning is outside this fix; its match callback now filters out the snapshot buffer, with host regression coverage for inside-buffer and overlapping matches. The combined configuration was not device-tested.

## Why a newer Frida engine doesn't help

It was suggested in [#317](https://github.com/ajstrick81/morphe-androidtv-patches/issues/317#issuecomment-7404776496) that Frida Gadget 17.20.0+ might fix the crash, because [frida-gum `82818ca`](https://github.com/frida/frida-gum/commit/82818caa70cef714b6f53de382de866cbbeaf86b) removed the Android `sigprocmask()` save and restore from the exceptor. That commit first ships in 17.20.0. It does not change the failing instruction. Checked 2026-12-04 by disassembling the gadgets:

| Gadget | `gum_exceptor_scope_perform_longjmp` | First instruction | Device crash PC |
|---|---|---|---|
| 17.9.1 (default engine, `libgadget.so`) | `+0x40f630` | `push {r7, lr}`, then `sigprocmask`, then `siglongjmp` | `+0x40f630` |
| 16.2.1 (legacy engine, `libgadget-16.2.1.so`) | `+0x5d8670` | `push {r7, lr}`, then `sigprocmask`, then `siglongjmp` | `+0x5d8670` |
| 17.30.2 (official android-arm, SHA-256 `c1106ac44844f3bb7c66388ce53b223d596431cded5c57ec04e6b080806cdad1`) | `+0x4a6824` | `push {r7, lr}`, then `siglongjmp` (via thunk) | not tested |

On ARM, Frida's fault handler resumes `perform_longjmp` on the **faulting thread's own SP**, only aligned to 16 bytes. On the Fire OS 7 Sticks that SP has already run off the 16 KiB signal stack into a read-only page (`fault addr = sp - 8` in the tombstones), so the frame push faults before anything else runs. 17.30.2 removed the `sigprocmask` call but kept the push. Even without it, Android 9's ARM `siglongjmp` in bionic begins with `stmfd sp!, {r0, r1, lr}` before loading the saved SP, so it would fault on the same page.

Any engine whose recovery writes to the faulting stack fails the same way. A real engine-side fix would be upstream: the exceptor would need to move to a known-good stack (such as the SP saved at `setjmp` time) before it calls into `perform_longjmp`. Until that exists, avoiding the fault (this scanner) is the fix, and the default 17.9.1 engine stays as it is for every other device.

## Tested configuration

| Component | Observed configuration |
|---|---|
| Device | Fire TV Stick, AFTSSS / sheldonp |
| OS | Fire OS 7.7.1.7 (PS7717/5746), Android 9 |
| ABI | armeabi-v7a / ARM32 |
| Netflix clone | Android TV 13.0.1 build 25028 |
| Original Netflix | 13.2.3, kept installed and enabled |
| Packaging tools | Morphe Desktop 2.3.0, patch bundle 1.60.0 with the scanner resource replaced |
| Embedded runtime | Frida Gadget 16.2.1, V8; legacy-engine patch enabled |
| Date | 2026-11-21 |

The scanner approach and ad-only path were tested in a locally rebuilt bundle. This PR ports that fix onto the current `main` and adds host-tested large-module and async-isolation refinements. Those final integration refinements, other devices, newer Netflix targets and the default Gadget engine have not been hardware-validated here.

## Build and install

1. Download the exact [Netflix Android TV 13.0.1 build 25028](https://www.apkmirror.com/apk/netflix-inc/netflix-android-tv/netflix-android-tv-13-0-1-build-25028-release/) `.apkm` bundle containing the ARM32 native split. Keep the original Netflix installation enabled.
2. Use a patch bundle built from this change. Until it is included in a release, an older published bundle does not contain this scanner. Build using the repository's normal workflow, or use the `.mpp` artifact from this PR's successful CI run.
3. In Morphe Manager, leave **Optimize for device architecture** off. Enable **Clone Netflix**, **Disable Netflix CertCheck**, both default **Remove Netflix ads** patches and **Remove Netflix ads (legacy engine)**. Leave optional household and fingerprint patches off for the tested configuration.
4. Alternatively, use Morphe Desktop 2.3.0 with Java 21+:

   ```bash
   java -jar morphe-desktop-2.3.0-all.jar patch \
     --patches patches-from-this-change.mpp --exclusive \
     -e 'Clone Netflix' \
     -e 'Disable Netflix CertCheck' \
     -e 'Remove Netflix ads (bundle engine)' \
     -e 'Remove Netflix ads (loader)' \
     -e 'Remove Netflix ads (legacy engine)' \
     --out netflix-clone.apk original-netflix.apkm
   ```

   Keep the signing key generated by the tool for subsequent updates. A different key cannot update an existing clone in place.
5. Enable ADB debugging on the Fire TV and connect from a computer on the same network. Confirm the debugging-key prompt on the TV:

   ```bash
   adb connect FIRE_TV_IP:5555
   adb devices -l
   adb -s FIRE_TV_IP:5555 install -r netflix-clone.apk
   adb -s FIRE_TV_IP:5555 shell am start \
     -n com.netflix.ninja.clone/com.netflix.ninja.MainActivity
   ```

6. Wake the TV before launching. Starting from its screensaver caused an unrelated background-service error in the initial test. Sign in to the clone on the TV; the original app stays installed. See [Amazon's ADB instructions](https://developer.amazon.com/docs/fire-tv/connecting-adb-to-device).

## Check the result

Watch the diagnostic tag, then play a title which previously showed ads:

```bash
adb -s FIRE_TV_IP:5555 logcat -v brief -s KILL
```

Expected evidence includes:

```text
snapshot-scan: on (Amazon arm)
snapshot-scan: backend=process_vm_readv; valid and invalid reads checked
PATCH V3-ADV: ... verify=OK
PATCH V3-MASTER: ... verify=OK t+NN.Ns
ANCHOR MAP: ... ADV=w ... MASTER=1w B=1 ...
```

The `t+NN.Ns` suffix on the MASTER lines is the time since `killads.js` started (about when `killads ready` is logged). For comparison, the direct scanner on an onn 4K Plus lands MASTER at about +8.4 s on v1.62.2. Please include that number when reporting results.

An open app alone does not establish that ad removal is working. In the observed start, the first anchor summary at about 40 seconds still showed no applied hooks; successful hooks followed during the next minute. Some player code is loaded lazily during playback, so an initial pre-roll can still play before the hook lands. Retry the same title after the verification messages. Immediate ad-free playback after every cold start is not established by this test.

The device logged successful V3-ADV and V3-MASTER readbacks followed by `B=1`, and the user confirmed that the previously ad-interrupted playback worked. Pause-ad suppression was not separately visually tested. A 512 KiB native probe checked real byte contents, a copy-boundary match, original-address translation, an invalid address and a `PROT_NONE` middle page; it passed in 17 ms. The complete clone remained active through a 40-second startup observation and a further 45-second observation.

This is one-device evidence, not a long-duration or all-title guarantee. Netflix can change the downloaded player without an APK update. A missing anchor may therefore be a separate compatibility problem after the scanner itself is working.

## Host tests

No Netflix account, APK, ADB connection or Frida host installation is needed:

```bash
node --test testing/test_snapshot_scanner.cjs
node testing/test_killads_scheduler.js
node testing/test_killads_rearm.js
```

The snapshot tests cover boundaries, wildcard matching, address translation, unreadable pages, partial and rejected reads, scratch exclusion, bounded allocation, the fallback after initialization failure, and the Amazon ARM32 gate. The scheduler test checks that non-Amazon devices get the direct scanner. The re-arm test covers the wake and sentinel triggers, restoring state when no fresh copy appears, patching one or two fresh copies, and the Amazon rule that sentinel reads go only through the kernel reader. The native probe and playback observations are additional manual hardware checks, not claims made by the Node tests.

## Revert

Open the original Netflix app, or remove only the clone:

```bash
adb -s FIRE_TV_IP:5555 uninstall com.netflix.ninja.clone
```

That removes the clone's local data, including its login. It does not remove the original app. The installed clone does not need a permanently connected computer; ADB can be switched off after testing.
