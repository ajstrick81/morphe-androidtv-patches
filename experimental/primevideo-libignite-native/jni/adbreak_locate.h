// adbreak_locate.h — find libignite's chapteringAdBreak parser by its shape.
//
// The v16 mid-roll kill (ignite_inline_patch.cpp) forces the parser's output
// flag to false. Until 2026-12 the parser was found by ONE pinned address
// measured on 6.24.7 armeabi-v7a (ELF vaddr 0xdc00c0), so every later build
// (6.24.13, 6.24.15, ...) logged a prologue mismatch and kept its mid-rolls, and
// arm64 installs were refused outright. This finds it instead, on both ABIs:
//
//   1. the NUL-terminated string "chapteringAdBreak" in libignite's segments;
//   2. every PC-relative load of that string's address in executable code
//      (Thumb: `ldr rd,[pc,#imm]` ... `add rd,pc`; AArch64: `adrp xd` + `add xd,xd,#imm`);
//   3. for each load, the start of the enclosing function (the nearest
//      preceding prologue: Thumb `push {r4-r7,lr}; add r7,sp,#12`, AArch64
//      `sub sp,sp,#imm; stp x29,x30,[sp,#imm]`);
//   4. the parser's shape between that start and the load: the output pointer
//      saved from r0/x0 and the flag written false by default
//      (Thumb `mov r4,r0` + `movs r0,#0; strb r0,[r4]`, AArch64 `mov xN,x0` + `strb wzr,[x0]`).
//
// Exactly one function must pass, or nothing is returned. On 6.24.15 there are
// two loads of the string (the parser and an options builder); only the parser
// has the default-false store. Measured on 6.24.15+v16.0.1.422: v7a 0xf2dc3c,
// arm64 0x134e4e8, each with one caller that ignores the return value or uses
// it only as the flag address.
//
// Pure functions over byte ranges, no Android APIs: the host test
// (test_adbreak_locate.cpp) runs it on synthetic code and, given the paths, on
// real libignite.so files.

#pragma once

#include <cstddef>
#include <cstdint>

namespace pvlocate {

enum class Arch { Thumb, A64 };

// One loaded segment: `data` holds the bytes at `vaddr` (link-time address).
struct Seg {
    uint64_t vaddr;
    const uint8_t* data;
    size_t size;
    bool exec;
};

struct Result {
    uint64_t parser;   // link-time vaddr of the parser, 0 if not found
    int strings;       // NUL-terminated "chapteringAdBreak" occurrences
    int refs;          // PC-relative loads of any of them
    int candidates;    // functions that passed the shape check
};

Result find_adbreak_parser(const Seg* segs, size_t nsegs, Arch arch);

}  // namespace pvlocate
