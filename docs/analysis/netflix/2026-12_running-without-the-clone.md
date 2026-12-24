# Netflix without the clone: what forces it, and what can change

*2026-12-24. Static analysis of 13.0.1 build 25028, 13.2.2 build 27249 and 13.2.5 build 29005,
plus an emulator test. **Not run on a TV yet.** The patch is opt-in and lives on
`test/netflix-no-clone` until it has been.*

Two separate things force the clone. A patch can only remove the second.

## 1. Android's install rule

Android won't install an app over one signed with a different key. The stock app has to be fully
uninstalled first.

| Stock Netflix is | Can the patched app take its place? |
|---|---|
| A normal app (`pm list packages -3` lists it) | Yes: uninstall stock, then install |
| Part of the system image (onn 4K Plus) | No, without root. `adb uninstall` returns `DELETE_FAILED_INTERNAL_ERROR`, and removing it for one user (`pm uninstall --user 0`) keeps Android's record of Netflix's key |
| Part of the system image, rooted | A bind mount over the stock APK keeps Netflix's key on record, so every signature question gets the real answer. The ad remover can't load that way today: it needs its files extracted to the app's library folder, and a mount doesn't do that |

**Fire TV: a normal app on at least one model.** forumaster checked a Fire TV Stick 4K Max (1st gen,
AFTKA, Fire OS 7.7.1.3): `pm list packages -3` lists stock Netflix and `-s` doesn't
([#420](https://github.com/ajstrick81/morphe-androidtv-patches/issues/420#issuecomment-8037566439)).
That fits AFTVnews, which wrote in
[October 2021](https://www.aftvnews.com/amazon-is-preloading-netflix-in-the-background-on-fire-tvs-so-that-it-launches-faster/)
that Amazon does not preinstall it. Other models haven't been checked. Our docs still say Netflix is
built in on Fire TV; correct them once the no-clone build has run on one.

## 2. Netflix's native signature check

`RJni_SignatureCheck.cpp` in `libnetflix.so`, called once, from `nativeGibbonStartup`:

1. `getPackageManager().getPackageInfo("com.netflix.ninja", GET_SIGNATURES)`, with the package name
   hard-coded.
2. For each certificate: `hash = 7`, then `hash = hash * 31 + byte` over the DER bytes, in 64 bits.
3. Any hash equal to `0x781a5603151bc894` passes.
4. No match: it calls `NetflixService.onJniEvent(4, -1)`, which only logs
   `Warning: onJniEvent id 4`, and returns **without starting the engine**. By static reading the
   app then stays on its splash screen. It does not crash.

| Build | Check function | Expected value set at | Netflix's certificate matches |
|---|---|---|---|
| 13.0.1 25028 (ARM) | `0xeb0c3c`, called at `0xea49f0` | `0xea49c8` | yes |
| 13.2.2 27249 (Thumb) | `0xd70dc`, called at `0xccd58` | `0xccd3c` | yes |
| 13.2.5 29005 | library is encrypted | not visible | same certificate; check not visible |

The clone passes because the stock app answers the question. That is why stock must stay installed.
Under the original name the answer is the user's own key, so a build with only Clone Netflix turned
off should stop at the splash screen.

The Java side doesn't add a check of its own on 13.2.2: `AndroidManifestUtils` asks for the same
package's signatures but only reads the version from the answer. The DexGuard CertCheck is separate
and still handled by **Disable Netflix CertCheck**.

## The patch: "Run Netflix without the clone"

The answer reaches the app as a parcel that `PackageInfo.CREATOR` unpacks. `NetflixSignature` wraps
that object from the constructor of `NetflixApplication`, before any other app code, and puts
Netflix's public certificate into the answer for `com.netflix.ninja` only.

Alternatives considered:

- **Edit the check in `libnetflix.so`.** Four bytes, but the address changes with every build, and
  the library is encrypted from 13.2.3 on.
- **Answer from the ad-remover script.** Ties starting the app to the ad remover, so a build without
  it wouldn't start.

## What was tested

**The helper on Android 9** (emulator, API 28). A small app named `com.netflix.ninja`, signed with
a throwaway key, asks the native check's question and hashes the answer the same way:

| | Without the helper | With it |
|---|---|---|
| Netflix's hash, asked twice | `6856339d1cd4588c` (the throwaway key) | `781a5603151bc894` (passes) |
| Netflix without `GET_SIGNATURES` | no signatures | no signatures |
| Another app (`android`) | `6b7a44dbad72372f` | `6b7a44dbad72372f`, unchanged |

**Netflix's own start-up code.** `nativeGibbonStartup` from both libraries, run in a CPU emulator
([script and addresses](../../../experimental/netflix-no-clone/README.md)). With the certificate from
a Morphe-signed APK it takes the reject path; with Netflix's it goes on to start the engine. Same
result on 13.0.1 25028 and 13.2.2 27249.

**Patching.** With Clone Netflix off and this patch on, 13.0.1 25028 and 13.2.2 27249 patch with no
failures. The output keeps `com.netflix.ninja`, and the helper is the first instruction of the
constructor.

**A full launch: not achieved.** Two tries on an Android 11 x86 emulator image, which can run ARM
apps, ended before Netflix was installed. Without hardware acceleration, Android's watchdog kills
its own system service for being too slow. It says nothing about the patch. Don't repeat it on a
machine without KVM.

**On a TV: waiting.** The test build is with forumaster on
[#420](https://github.com/ajstrick81/morphe-androidtv-patches/issues/420#issuecomment-8037912926).
Sign-in, playback, ad removal and opening titles from Fire TV's home screen are all untested.
