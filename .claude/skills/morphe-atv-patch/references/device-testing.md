# Build, patch, install, verify, debug

Paths and the full command set are in `docs/AGENT_PATCH_WORKFLOW.md` §0–§7. This file is the
checklist and the traps. In Git Bash: `ADB=/e/Android/Sdk/platform-tools/adb.exe`.

## Build → patch → install

1. **Bundle:** `export GITHUB_ACTOR= GITHUB_TOKEN=` (defined, even empty, while deps are cached),
   then `./gradlew :patches:build -x test --exclude-task :patches:stub:compileJava`. **Check the
   exit code.** Pick the newest bundle:
   `ls -t patches/build/libs/patches-*.mpp | grep -v 'sources\|javadoc' | head -1`.
2. **Merge** the `.apkm`: `java -jar /c/Tools/APKEditor.jar m -i <bundle>.apkm -o <universal>.apk`.
   `base.apk` alone has no native libs and crashes silently before logcat. Check the `.so` files
   survived.
3. **Patch** from `/e/Morphe/work` with `E:\Tools\morphe-cli-*.jar` (its tmp and keystore live next
   to the jar, so never run a copy on a USB drive). Log full output to `cli.log`, no grep. Look for
   `INFO: Applied: <name>` per patch. Beware CLI flags that are silently ignored (`-e` traps).
4. **Verify the bytes landed** without re-decompiling: an injected string literal should appear in
   `unzip -p out.apk classes*.dex` and not in the original.
5. **Sign** with `testing/keystore/morphe.keystore` so `$ADB install -r out.apk` updates in place.
   `INSTALL_FAILED_UPDATE_INCOMPATIBLE` = different signer: uninstall (loses login) or use the
   Clone patch for a non-removable system app.

## Launch and confirm alive

```bash
$ADB shell monkey -p <pkg> -c android.intent.category.LEANBACK_LAUNCHER 1
$ADB shell pidof <pkg> && echo RUNNING
$ADB logcat -d | grep -iE "FATAL|AndroidRuntime|VerifyError|NoClassDefFound|UnsatisfiedLink"
```

A clean crash scan does **not** mean playback works.

## Rule out device graphics-memory (CMA) starvation first

Spinner + no picture + a clean crash scan is more often the onn's graphics memory than the patch.
Check before and after every playback test:

```bash
ADB=$ADB testing/scripts/devicehealth.sh check   # 0 = pass, 10 = starved
```

Any other exit code is not a verdict; `docs/ONN_PLAYBACK_HEALTH_CMA.md` lists them. To check by
hand:

```bash
$ADB shell cat /proc/meminfo | grep -E "CmaFree|MemAvailable"
$ADB logcat -d | grep -E "aml_cma_alloc.*alloc failed|libdmabufheap allocation failed|api_disconnect failed"
```

Starved: `CmaFree` ~35 MB of 536 MB, `MemAvailable` ~425 MB, plus those log lines. Healthy after
reboot: ~121 MB and ~746 MB. **The fix is `$ADB reboot`, not a rebuild.** Install → force-stop →
relaunch churn causes it, so any result after repeated installs without a reboot is not evidence.

Healthy playback looks like `VDA ServiceDeviceTask INs=`/`OUTs=` climbing in lockstep and a clean
mid-stream `res chg`.

## Verify the effect

Run `$ADB logcat -c`, then capture `$ADB logcat -v time > session.log` in the background while
playing. Confirm everything in the SKILL.md **Done means** list. Specifically:

- **Test matrix:** one DRM movie, one DRM episode, one non-DRM title, a second non-DRM title from
  a different show, live if the app has it, and the reporter's exact title for an issue.
- Tell DRM apart by decoder: `c2.<vendor>.avc.decoder.secure` (+ Widevine lines) = protected;
  plain `c2.<vendor>.avc.decoder` throughout = clear. On a clear title an ad shows no decoder
  switch, so only your evidence line can prove it's gone.
- **Play or seek past the first mid-roll.** A 30-second test proves pre-rolls and start-up only.
- Keep the target `isExperimental = true` until an outside tester confirms it on their device.
- To drive the app yourself (launch, resume, seek, pause) see `docs/AUTONOMOUS_APP_TESTING.md` and
  `experimental/netflix-native-adstrip/autotest/`; keep its hard rules (no blind navigation,
  foreground guard, verify before acting).

## Testing with Adam at the TV

DRM video blanks screenshots, so Adam's eyes are the oracle and logcat is the clock.

- Find a title that **shows the ad on the old build**, then replay the same one on the new build. A
  clean title that was never seen with ads proves little, because the server doesn't always send one.
- Write each report ("ad, 1 of 3") to a timestamped notes file next to the log as it arrives.
- Any restart or crash resets every in-memory patch. Check the process ID before comparing results.
- Installing closes the app. Ask first when something is playing.
- Say which results come from the log and which only from the screen.

## When something breaks

1. **Stock first.** Install the original APK and reproduce under the reporter's exact conditions.
   If stock behaves the same, the patch isn't the cause.
2. **Device health** (above). Reboot, re-test once.
3. **Resolve-only no-op build** before bisecting hooks one at a time: reduce every injection to
   `nop` so fingerprints still resolve but nothing changes. If the symptom persists, the patch is
   a bystander. One build replaces several.
4. **Two patches on one method?** Test each alone and both together (index-0 label `VerifyError`).
5. **Evidence quiet but ads present** → the seam drifted: Path A.
   **Evidence present and ads present** → compare landing time with first use: too late, or a second
   route. See "The patch landed and the ad still shows" in `native.md`.
6. **Ads gone but spinner/black gap/stutter** → cut too far downstream: move to the schedule.

## Monitor scripts

- Anchor leak/error regexes to real ad context (`AD_STARTED`, `onAdEvent…STARTED`,
  `AdsManager;->start`). A loose `Ad.*STARTED` matched "Extra binder thre[ad] [started]".
- Kill detached Git Bash loops from PowerShell
  (`Get-CimInstance Win32_Process | ? CommandLine -match '<script>' | Stop-Process -Force`);
  Git Bash `pkill` doesn't reliably cross the msys → Windows boundary.
