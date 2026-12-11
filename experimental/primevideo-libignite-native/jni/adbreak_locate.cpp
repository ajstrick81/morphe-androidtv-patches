// adbreak_locate.cpp — see adbreak_locate.h.

#include "adbreak_locate.h"

#include <cstring>

namespace pvlocate {
namespace {

constexpr char kName[] = "chapteringAdBreak";   // sizeof includes the NUL
constexpr int kMaxStrings = 8;
constexpr uint64_t kMaxBack = 0x100;            // prologue must be this close before the load

// Bytes at [va, va+n) if one segment holds them all.
const uint8_t* at(const Seg* s, size_t ns, uint64_t va, size_t n) {
    for (size_t i = 0; i < ns; i++) {
        if (va >= s[i].vaddr && va + n <= s[i].vaddr + s[i].size)
            return s[i].data + (va - s[i].vaddr);
    }
    return nullptr;
}

uint16_t h16(const uint8_t* p) { return (uint16_t)(p[0] | (p[1] << 8)); }
uint32_t w32(const uint8_t* p) { return (uint32_t)p[0] | ((uint32_t)p[1] << 8) | ((uint32_t)p[2] << 16) | ((uint32_t)p[3] << 24); }

bool is_target(const uint64_t* t, int nt, uint64_t v) {
    for (int i = 0; i < nt; i++) if (t[i] == v) return true;
    return false;
}

// ---- Thumb ------------------------------------------------------------------
// push {r4-r7,lr} = f0 b5, add r7,sp,#12 = 03 af
bool thumb_prologue(const uint8_t* p) { return h16(p) == 0xb5f0 && h16(p + 2) == 0xaf03; }

// Between start and ref: `mov r4,r0` (0x4604) and `movs r0,#0; strb r0,[r4]` (0x2000, 0x7020).
bool thumb_shape(const uint8_t* fn, size_t len) {
    bool mov = false, store = false;
    for (size_t o = 0; o + 4 <= len; o += 2) {
        if (h16(fn + o) == 0x4604) mov = true;
        if (h16(fn + o) == 0x2000 && h16(fn + o + 2) == 0x7020) store = true;
    }
    return mov && store;
}

// ---- AArch64 ----------------------------------------------------------------
bool a64_prologue(const uint8_t* p) {
    return (w32(p) & 0xffc003ffu) == 0xd10003ffu          // sub sp, sp, #imm
        && (w32(p + 4) & 0xffc07fffu) == 0xa9007bfdu;     // stp x29, x30, [sp, #imm]
}

// Between start and ref: `mov xN, x0` (orr xN, xzr, x0) and `strb wzr, [x0]`.
bool a64_shape(const uint8_t* fn, size_t len) {
    bool mov = false, store = false;
    for (size_t o = 0; o + 4 <= len; o += 4) {
        uint32_t w = w32(fn + o);
        if ((w & 0xffffffe0u) == 0xaa0003e0u) mov = true;
        if (w == 0x3900001fu) store = true;
    }
    return mov && store;
}

}  // namespace

Result find_adbreak_parser(const Seg* segs, size_t ns, Arch arch) {
    Result r{0, 0, 0, 0};

    // 1. String addresses. A match must start a string (preceded by NUL or a
    //    segment start) so ", chapteringAdBreak=" and tail-merged copies don't count.
    uint64_t str[kMaxStrings];
    for (size_t i = 0; i < ns && r.strings < kMaxStrings; i++) {
        const uint8_t* d = segs[i].data;
        size_t n = segs[i].size;
        for (size_t o = 0; o + sizeof(kName) <= n && r.strings < kMaxStrings; o++) {
            if (d[o] != 'c' || memcmp(d + o, kName, sizeof(kName)) != 0) continue;
            if (o > 0 && d[o - 1] != 0) continue;
            str[r.strings++] = segs[i].vaddr + o;
        }
    }
    if (r.strings == 0) return r;

    uint64_t found = 0;
    uint64_t seen[16];
    int nseen = 0;

    auto consider = [&](uint64_t ref) {
        r.refs++;
        // 3. nearest preceding prologue
        uint64_t step = arch == Arch::Thumb ? 2 : 4;
        uint64_t lo = ref > kMaxBack ? ref - kMaxBack : 0;
        for (uint64_t s = ref - step; s >= lo && s < ref; s -= step) {
            const uint8_t* p = at(segs, ns, s, 8);
            if (!p) break;
            bool pro = arch == Arch::Thumb ? thumb_prologue(p) : a64_prologue(p);
            if (!pro) continue;
            for (int k = 0; k < nseen; k++) if (seen[k] == s) return;  // same function, second load
            if (nseen < 16) seen[nseen++] = s;
            // 4. shape between the prologue and the load
            const uint8_t* fn = at(segs, ns, s, (size_t)(ref - s));
            if (!fn) return;
            bool ok = arch == Arch::Thumb ? thumb_shape(fn, (size_t)(ref - s)) : a64_shape(fn, (size_t)(ref - s));
            if (ok) { r.candidates++; found = s; }
            return;
        }
    };

    // 2. PC-relative loads of a string address.
    for (size_t i = 0; i < ns; i++) {
        if (!segs[i].exec) continue;
        const uint8_t* d = segs[i].data;
        const uint64_t base = segs[i].vaddr;
        const size_t n = segs[i].size;
        if (arch == Arch::Thumb) {
            for (size_t o = 2; o + 2 <= n; o += 2) {
                uint16_t h = h16(d + o);
                if ((h & 0xfff8) != 0x4478) continue;            // add rd, pc (rd 0-7)
                unsigned rd = h & 7;
                uint64_t addv = base + o;
                for (int k = 1; k <= 24 && (size_t)(2 * k) <= o; k++) {
                    uint16_t l = h16(d + o - 2 * k);
                    if ((l >> 11) != 0x09 || ((l >> 8) & 7) != rd) continue;   // ldr rd, [pc, #imm8*4]
                    uint64_t pv = addv - 2 * k;
                    uint64_t lit = ((pv + 4) & ~(uint64_t)3) + (uint64_t)(l & 0xff) * 4;
                    const uint8_t* lp = at(segs, ns, lit, 4);
                    if (lp) {
                        uint64_t t = (uint32_t)(w32(lp) + (uint32_t)(addv + 4));
                        if (is_target(str, r.strings, t)) consider(addv);
                    }
                    break;
                }
            }
        } else {
            for (size_t o = 0; o + 16 <= n; o += 4) {
                uint32_t w = w32(d + o);
                if ((w & 0x9f000000u) != 0x90000000u) continue;  // adrp xd, page
                unsigned rd = w & 31;
                int64_t imm = (int64_t)((((w >> 5) & 0x7ffff) << 2) | ((w >> 29) & 3));
                if (imm & (1 << 20)) imm -= (int64_t)1 << 21;
                uint64_t pc = base + o;
                uint64_t page = (pc & ~(uint64_t)0xfff) + (uint64_t)(imm << 12);
                for (int k = 1; k <= 3; k++) {
                    uint32_t a = w32(d + o + 4 * k);
                    if ((a & 0xffc00000u) == 0x91000000u && ((a >> 5) & 31) == rd) {   // add xd, xd, #imm12
                        if (is_target(str, r.strings, page + ((a >> 10) & 0xfff))) consider(pc);
                        break;
                    }
                }
            }
        }
    }

    if (r.candidates == 1) r.parser = found;
    return r;
}

}  // namespace pvlocate
