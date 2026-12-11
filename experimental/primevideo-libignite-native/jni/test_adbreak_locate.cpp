// Host test for adbreak_locate (the chapteringAdBreak parser finder).
//
//   g++ -std=c++17 -Wall -O2 test_adbreak_locate.cpp adbreak_locate.cpp -o t && ./t
//
// Synthetic cases always run (CI). To also check real Prime Video builds, pass
// libignite.so paths with the expected parser vaddr (taken from the APK; the
// binaries are Amazon's and are never committed):
//
//   ./t <libignite.so> <expected-hex> [<libignite.so> <expected-hex> ...]
//
// e.g. 6.24.15+v16.0.1.422: armeabi-v7a 0xf2dc3c, arm64-v8a 0x134e4e8.

#include "adbreak_locate.h"

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <iterator>
#include <vector>

using pvlocate::Arch;
using pvlocate::Seg;

static int g_fail = 0;
static void ok(bool c, const char* m) {
    printf("%s %s\n", c ? "PASS" : "FAIL", m);
    if (!c) g_fail++;
}

static void put16(std::vector<uint8_t>& b, size_t o, uint16_t v) { b[o] = v & 0xff; b[o + 1] = v >> 8; }
static void put32(std::vector<uint8_t>& b, size_t o, uint32_t v) { for (int i = 0; i < 4; i++) b[o + i] = (v >> (8 * i)) & 0xff; }

static const char kStr[] = "chapteringAdBreak";

// ---- Thumb fixture ---------------------------------------------------------
// rodata @0x1000: "\0, chapteringAdBreak=\0chapteringAdBreak\0"
// text   @0x8000: builder fn @0x8000 and parser fn @0x8100, each loading the
//                 bare string's address with ldr rX,[pc,#imm] / add rX,pc.
struct Fix { std::vector<uint8_t> ro, tx; uint64_t str; };

static Fix thumb_fixture(bool parser_default_store) {
    Fix f;
    f.ro.assign(0x100, 0);
    const char dump[] = ", chapteringAdBreak=";
    memcpy(&f.ro[1], dump, sizeof(dump));
    size_t so = 1 + sizeof(dump);
    memcpy(&f.ro[so], kStr, sizeof(kStr));
    f.str = 0x1000 + so;
    f.tx.assign(0x400, 0);
    // literal load: ldr r1,[pc,#imm] at L, add r1,pc at L+2, literal word at P (4-aligned)
    auto load = [&](size_t L, size_t P) {
        uint64_t pv = 0x8000 + L;
        uint32_t imm = (uint32_t)((0x8000 + P - ((pv + 4) & ~3ull)) / 4);
        put16(f.tx, L, (uint16_t)(0x4900 | imm));               // ldr r1, [pc, #imm*4]
        put16(f.tx, L + 2, 0x4479);                              // add r1, pc
        put32(f.tx, P, (uint32_t)(f.str - (0x8000 + L + 2 + 4)));
    };
    // builder: push {r4-r7,lr}; add r7,sp,#12; mov r4,r0; ... (no default store)
    put16(f.tx, 0x00, 0xb5f0); put16(f.tx, 0x02, 0xaf03); put16(f.tx, 0x04, 0x4604);
    load(0x20, 0x80);
    // parser: the 6.24.7 / 6.24.15 prologue, then movs r0,#0; strb r0,[r4]
    const uint8_t pro[] = {0xf0, 0xb5, 0x03, 0xaf, 0x4d, 0xf8, 0x04, 0xbd, 0x88, 0xb0, 0x04, 0x46};
    memcpy(&f.tx[0x100], pro, sizeof(pro));
    if (parser_default_store) { put16(f.tx, 0x11a, 0x2000); put16(f.tx, 0x11c, 0x7020); }
    load(0x136, 0x180);
    return f;
}

// ---- AArch64 fixture -------------------------------------------------------
static uint32_t adrp(unsigned rd, uint64_t pc, uint64_t target) {
    int64_t imm = (int64_t)((target & ~0xfffull) - (pc & ~0xfffull)) >> 12;
    return 0x90000000u | (uint32_t)((imm & 3) << 29) | (uint32_t)(((imm >> 2) & 0x7ffff) << 5) | rd;
}
static uint32_t addimm(unsigned rd, unsigned rn, unsigned imm12) { return 0x91000000u | (imm12 << 10) | (rn << 5) | rd; }

static Fix a64_fixture(bool parser_default_store) {
    Fix f;
    f.ro.assign(0x2000, 0);
    memcpy(&f.ro[0x1d64], kStr, sizeof(kStr));
    f.str = 0x10000 + 0x1d64;
    f.tx.assign(0x400, 0);
    const uint64_t T = 0x40000;
    auto load = [&](size_t o) {
        put32(f.tx, o, adrp(1, T + o, f.str));
        put32(f.tx, o + 4, addimm(1, 1, (unsigned)(f.str & 0xfff)));
    };
    // builder: sub sp,sp,#0x50; stp x29,x30,[sp,#0x20]; (no mov/strb)
    put32(f.tx, 0x00, 0xd10143ff); put32(f.tx, 0x04, 0xa9027bfd);
    load(0x40);
    // parser: 6.24.15 arm64 shape
    put32(f.tx, 0x100, 0xd10143ff); put32(f.tx, 0x104, 0xa9027bfd);
    put32(f.tx, 0x108, 0xaa0003f4);                                 // mov x20, x0
    if (parser_default_store) put32(f.tx, 0x10c, 0x3900001f);       // strb wzr, [x0]
    load(0x158);
    return f;
}

static pvlocate::Result run(const Fix& f, uint64_t ro_va, uint64_t tx_va, Arch a) {
    Seg s[2] = {{ro_va, f.ro.data(), f.ro.size(), false}, {tx_va, f.tx.data(), f.tx.size(), true}};
    return pvlocate::find_adbreak_parser(s, 2, a);
}

// ---- real ELF ----------------------------------------------------------------
static bool real(const char* path, uint64_t expect) {
    std::ifstream in(path, std::ios::binary);
    std::vector<uint8_t> b((std::istreambuf_iterator<char>(in)), std::istreambuf_iterator<char>());
    if (b.size() < 64 || memcmp(b.data(), "\x7f" "ELF", 4) != 0) { printf("FAIL %s: not an ELF\n", path); return false; }
    bool is64 = b[4] == 2;
    uint16_t mach; memcpy(&mach, &b[18], 2);
    Arch arch = mach == 183 ? Arch::A64 : Arch::Thumb;   // EM_AARCH64 = 183, EM_ARM = 40
    std::vector<Seg> segs;
    uint64_t phoff; uint16_t phnum, phent;
    if (is64) { memcpy(&phoff, &b[0x20], 8); memcpy(&phent, &b[0x36], 2); memcpy(&phnum, &b[0x38], 2); }
    else { uint32_t p; memcpy(&p, &b[0x1c], 4); phoff = p; memcpy(&phent, &b[0x2a], 2); memcpy(&phnum, &b[0x2c], 2); }
    for (unsigned i = 0; i < phnum; i++) {
        const uint8_t* ph = &b[phoff + (size_t)i * phent];
        uint32_t type; memcpy(&type, ph, 4);
        if (type != 1) continue;   // PT_LOAD
        uint64_t off, va, fsz; uint32_t flags;
        if (is64) { memcpy(&flags, ph + 4, 4); memcpy(&off, ph + 8, 8); memcpy(&va, ph + 16, 8); memcpy(&fsz, ph + 32, 8); }
        else { uint32_t o, v, fs; memcpy(&o, ph + 4, 4); memcpy(&v, ph + 8, 4); memcpy(&fs, ph + 16, 4); memcpy(&flags, ph + 24, 4); off = o; va = v; fsz = fs; }
        segs.push_back({va, &b[off], (size_t)fsz, (flags & 1) != 0});
    }
    auto r = pvlocate::find_adbreak_parser(segs.data(), segs.size(), arch);
    printf("%s %s (%s): parser=0x%llx expected=0x%llx strings=%d refs=%d candidates=%d\n",
           r.parser == expect ? "PASS" : "FAIL", path, arch == Arch::A64 ? "arm64" : "thumb",
           (unsigned long long)r.parser, (unsigned long long)expect, r.strings, r.refs, r.candidates);
    return r.parser == expect;
}

int main(int argc, char** argv) {
    {
        auto r = run(thumb_fixture(true), 0x1000, 0x8000, Arch::Thumb);
        ok(r.parser == 0x8100 && r.strings == 1 && r.refs == 2 && r.candidates == 1,
           "thumb: parser found, builder and the \", chapteringAdBreak=\" string ignored");
        r = run(thumb_fixture(false), 0x1000, 0x8000, Arch::Thumb);
        ok(r.parser == 0 && r.refs == 2 && r.candidates == 0, "thumb: no default-false store, nothing returned");
        Fix f = thumb_fixture(true);
        memcpy(&f.ro[0x40], kStr, sizeof(kStr));   // a second copy of the string, unreferenced
        r = run(f, 0x1000, 0x8000, Arch::Thumb);
        ok(r.parser == 0x8100 && r.strings == 2, "thumb: extra unreferenced string copy is harmless");
        f = thumb_fixture(true);
        memcpy(&f.tx[0x200], &f.tx[0x100], 0x100);  // two functions with the parser's shape
        // re-point the copy's literal at the string (its add pc moved by 0x100)
        put32(f.tx, 0x280, (uint32_t)(f.str - (0x8000 + 0x236 + 2 + 4)));
        r = run(f, 0x1000, 0x8000, Arch::Thumb);
        ok(r.parser == 0 && r.candidates == 2, "thumb: two matching functions, refuse to guess");
        Fix none = thumb_fixture(true);
        memset(none.ro.data(), 0, none.ro.size());
        r = run(none, 0x1000, 0x8000, Arch::Thumb);
        ok(r.parser == 0 && r.strings == 0 && r.refs == 0, "thumb: no string (v15.5), nothing returned");
    }
    {
        auto r = run(a64_fixture(true), 0x10000, 0x40000, Arch::A64);
        ok(r.parser == 0x40100 && r.strings == 1 && r.refs == 2 && r.candidates == 1, "arm64: parser found, builder ignored");
        r = run(a64_fixture(false), 0x10000, 0x40000, Arch::A64);
        ok(r.parser == 0 && r.candidates == 0, "arm64: no strb wzr,[x0], nothing returned");
    }
    for (int i = 1; i + 1 < argc; i += 2) {
        if (!real(argv[i], strtoull(argv[i + 1], nullptr, 16))) g_fail++;
    }
    printf(g_fail ? "\n%d FAILED\n" : "\nALL PASS\n", g_fail);
    return g_fail ? 1 : 0;
}
