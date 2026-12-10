// adbreak_locator.h — finds libignite's chapteringAdBreak parser in a mapped
// (or, in the host test, file-loaded) image. Header-only and free of Android
// dependencies so test_adbreak_locator.cpp can run it against real binaries.
//
// Two ways to accept a function, strictest evidence available for each:
//   1. Pinned vaddr + exact prologue. Offsets measured by hand per build.
//   2. Scan: exact prologue AND the function body references the NUL-terminated
//      string "chapteringAdBreak". Survives the code moving between builds. Must
//      match exactly once, otherwise nothing is patched.
//
// Every read is bounds-checked against the segment, so a wrong offset or a
// foreign build reports "not found" instead of faulting.

#pragma once

#include <cstddef>
#include <cstdint>
#include <cstring>

namespace pvlocate {

enum class Isa { Thumb, Arm64 };

constexpr char kFlagName[] = "chapteringAdBreak";  // compared including the NUL
constexpr size_t kBodyWindow = 0x80;               // parser is 0x7c / 0xd0 bytes

// [base + lo, base + hi) is readable. vaddrs are ELF vaddrs; base is load bias.
struct Image {
    const uint8_t* base;
    uintptr_t lo, hi;          // executable PT_LOAD (holds .rodata and .text)
    bool has(uintptr_t v, size_t n) const { return v >= lo && v <= hi && n <= hi - v; }
    uint16_t u16(uintptr_t v) const { uint16_t x; memcpy(&x, base + v, 2); return x; }
    uint32_t u32(uintptr_t v) const { uint32_t x; memcpy(&x, base + v, 4); return x; }
    bool is_flag_name(uintptr_t v) const {
        return has(v, sizeof(kFlagName)) && memcmp(base + v, kFlagName, sizeof(kFlagName)) == 0;
    }
};

// push {r4-r7,lr}; add r7,sp,#12; str r11,[sp,#-4]!; sub sp,#32; mov r4,r0
constexpr uint8_t kThumbPrologue[] = {0xf0, 0xb5, 0x03, 0xaf, 0x4d, 0xf8,
                                      0x04, 0xbd, 0x88, 0xb0, 0x04, 0x46};
// sub sp,sp,#0x50; stp x29,x30,[sp,#0x20]; str x21,[sp,#0x30];
// stp x20,x19,[sp,#0x40]; add x29,sp,#0x20; mrs x21,TPIDR_EL0;
// mov x20,x0; mov x19,x1
constexpr uint8_t kArm64Prologue[] = {
    0xff, 0x43, 0x01, 0xd1, 0xfd, 0x7b, 0x02, 0xa9, 0xf5, 0x1b, 0x00, 0xf9,
    0xf4, 0x4f, 0x04, 0xa9, 0xfd, 0x83, 0x00, 0x91, 0x55, 0xd0, 0x3b, 0xd5,
    0xf4, 0x03, 0x00, 0xaa, 0xf3, 0x03, 0x01, 0xaa};

// v7a: 6.24.7 (v16.0.0.332), 6.24.15 (v16.0.1.422). arm64: 6.24.15.
constexpr uintptr_t kThumbPinned[] = {0x00dc00c0, 0x00f2dc3c};
constexpr uintptr_t kArm64Pinned[] = {0x0134e4e8};

inline bool prologue_at(const Image& im, Isa isa, uintptr_t v) {
    const uint8_t* p = isa == Isa::Thumb ? kThumbPrologue : kArm64Prologue;
    const size_t n = isa == Isa::Thumb ? sizeof(kThumbPrologue) : sizeof(kArm64Prologue);
    return im.has(v, n) && memcmp(im.base + v, p, n) == 0;
}

// Thumb PIC: ldr rX,[pc,#imm] ... add rX,pc
inline bool thumb_refs_flag(const Image& im, uintptr_t fn) {
    uint32_t lit[8] = {};
    bool live[8] = {};
    for (uintptr_t v = fn; v < fn + kBodyWindow; v += 2) {
        if (!im.has(v, 2)) return false;
        const uint16_t op = im.u16(v);
        if ((op & 0xf800) == 0x4800) {                  // ldr rX,[pc,#imm8*4]
            const int r = (op >> 8) & 7;
            const uintptr_t pool = ((v + 4) & ~uintptr_t{3}) + (op & 0xff) * 4u;
            live[r] = im.has(pool, 4);
            if (live[r]) lit[r] = im.u32(pool);
        } else if ((op & 0xfff8) == 0x4478) {           // add rX,pc
            const int r = op & 7;
            if (live[r] && im.is_flag_name(static_cast<uint32_t>(lit[r] + v + 4))) return true;
            live[r] = false;
        }
    }
    return false;
}

// arm64: adrp xN,page ; add xD,xN,#lo12 (adjacent, as the compiler emits them)
inline bool arm64_refs_flag(const Image& im, uintptr_t fn) {
    for (uintptr_t v = fn; v < fn + kBodyWindow; v += 4) {
        if (!im.has(v, 8)) return false;
        const uint32_t a = im.u32(v), b = im.u32(v + 4);
        if ((a & 0x9f000000) != 0x90000000) continue;   // adrp
        if ((b & 0xffc00000) != 0x91000000) continue;   // add (imm, lsl #0)
        if (((b >> 5) & 31) != (a & 31)) continue;
        int64_t pages = static_cast<int64_t>(((a >> 5) & 0x7ffff) << 2 | ((a >> 29) & 3));
        if (pages & (1 << 20)) pages -= (1 << 21);
        const int64_t t = static_cast<int64_t>(v & ~uintptr_t{0xfff}) + pages * 4096 +
                          ((b >> 10) & 0xfff);
        if (t >= 0 && im.is_flag_name(static_cast<uintptr_t>(t))) return true;
    }
    return false;
}

struct Result {
    uintptr_t vaddr;   // 0 = not found
    bool pinned;       // found at a known offset rather than by scan
    int matches;       // scan hits (0 when pinned)
};

inline Result find_parser(const Image& im, Isa isa) {
    const bool thumb = isa == Isa::Thumb;
    const uintptr_t* pins = thumb ? kThumbPinned : kArm64Pinned;
    const size_t npins = thumb ? sizeof(kThumbPinned) / sizeof(*kThumbPinned)
                               : sizeof(kArm64Pinned) / sizeof(*kArm64Pinned);
    for (size_t i = 0; i < npins; i++)
        if (prologue_at(im, isa, pins[i])) return {pins[i], true, 0};

    Result r{0, false, 0};
    const uintptr_t step = thumb ? 2 : 4;
    for (uintptr_t v = (im.lo + step - 1) & ~(step - 1); im.has(v, 4); v += step) {
        // Cheap first-word reject before the full compare.
        if (im.u32(v) != (thumb ? 0xaf03b5f0u : 0xd10143ffu)) continue;
        if (!prologue_at(im, isa, v)) continue;
        if (!(thumb ? thumb_refs_flag(im, v) : arm64_refs_flag(im, v))) continue;
        if (r.matches++ == 0) r.vaddr = v;
    }
    if (r.matches != 1) r.vaddr = 0;   // ambiguous: refuse rather than guess
    return r;
}

}  // namespace pvlocate
