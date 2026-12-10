// ignite_inline_patch.h — PV v16 (engine v16.0.0.x) native mid-roll kill.
//
// libignite moved the ad pipeline native (Rust->WASM "Megablast"). The mid-roll
// ad break is gated by a single boolean `chapteringAdBreak` option parsed for
// each "PlayFromUtcTimeWithOptions". See experimental/primevideo-libignite-native/
// v16-recon/RECON_NOTES.md for the full decompiled chain:
//   FUN_00841374 -> FUN_00dd00c0 (parser) -> FUN_00dcefd6 -> FUN_00dd6d88
//                 -> FUN_00ded1c8 (actuator: flag TRUE keeps break params +0x40/+0x44,
//                    FALSE zeroes them = NO break).
//
// This overwrites the parser's entry with a stub forcing chapteringAdBreak :=
// false, on armeabi-v7a and arm64-v8a. The function is found by known offset or,
// failing that, by scanning for it (adbreak_locator.h). No hook library
// (ShadowHook/ByteHook fail on this Onn ROM — see CMakeLists.txt).

#pragma once

namespace pvinline {

enum class PatchResult {
    NotMapped,    // libignite not loaded yet: call again later
    Applied,      // stub written
    Unsupported,  // parser not identified (or not writable): don't retry
};

// Locate libignite's parser and neutralize it. If the function can't be
// identified unambiguously, nothing is written. Call until != NotMapped.
PatchResult apply_adbreak_patch();

}  // namespace pvinline
