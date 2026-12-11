// ignite_inline_patch.cpp — see ignite_inline_patch.h.
//
// Finds libignite's load bias via dl_iterate_phdr, locates the chapteringAdBreak
// parser (adbreak_locate.h: by its shape, on armeabi-v7a and arm64-v8a), then
// overwrites the parser's entry with a stub that forces the parsed flag false:
//
//   Thumb (6 bytes)              AArch64 (8 bytes)
//     movs r1, #0   ; 2100         strb wzr, [x0]   ; 3900001f  *out = 0
//     strb r1, [r0] ; 7001         ret              ; d65f03c0  return, x0 = out
//     bx   lr       ; 4770
//
// The parser's ABI is parse(out_ptr /*r0|x0*/, opts /*r1|x1*/) -> out_ptr. Its one
// caller passes &flag and then hands &flag to the PlayFromUtcTimeWithOptions
// handler; on v7a it also reuses the returned pointer, so r0/x0 is left equal to
// out. The original's parse object is stack-local, so skipping it has no other
// effect. False is the value a play-from-utc without the option already carries,
// so forcing it strips only the mid-roll break and leaves ordinary playback and
// seeking alone.
//
// Locating by shape replaced a single pinned address (6.24.7 armeabi-v7a, ELF
// vaddr 0xdc00c0) in 2026-12: every later build skipped with a prologue
// mismatch and kept its mid-rolls, and arm64 was refused outright. On v7a the
// pinned address stays as a fallback when the scan finds nothing, so 6.24.7
// cannot regress. The scan runs once per process; its outcome is cached so the
// worker's retry loop does not rescan a 16-23 MB library every 500 ms (v15.5,
// which has no such parser, would otherwise rescan for the whole retry window).

#include "ignite_inline_patch.h"

#include "adbreak_locate.h"

#include <android/log.h>
#include <cstdint>
#include <cstring>
#include <link.h>
#include <sys/mman.h>
#include <unistd.h>

#define TAG "PVNativeHook"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace pvinline {
namespace {

constexpr const char* kIgnite = "libignite.so";

#if defined(__arm__)
constexpr pvlocate::Arch kArch = pvlocate::Arch::Thumb;
// Fallback: FUN_00dd00c0 on 6.24.7 v7a (v16.0.0.332); Ghidra IMAGE_BASE 0x10000,
// so its 0x00dd00c0 == ELF vaddr 0xdc00c0. Used only if the scan finds nothing.
constexpr uintptr_t kLegacyParserVaddr = 0x00dc00c0;
// push {r4-r7,lr}; add r7,sp,#12; str r11,[sp,#-4]! — the parser's first 6 bytes.
constexpr uint8_t kExpectPrologue[6] = {0xf0, 0xb5, 0x03, 0xaf, 0x4d, 0xf8};
constexpr uint8_t kStub[6] = {0x00, 0x21, 0x01, 0x70, 0x70, 0x47};
#elif defined(__aarch64__)
constexpr pvlocate::Arch kArch = pvlocate::Arch::A64;
constexpr uint8_t kStub[8] = {0x1f, 0x00, 0x00, 0x39, 0xc0, 0x03, 0x5f, 0xd6};
#endif

constexpr size_t kMaxSegs = 8;

struct Ctx {
    uintptr_t bias;
    bool found;
    pvlocate::Seg segs[kMaxSegs];
    size_t nsegs;
};

int iter_cb(struct dl_phdr_info* info, size_t /*size*/, void* data) {
    auto* ctx = static_cast<Ctx*>(data);
    if (info->dlpi_name == nullptr) return 0;
    if (strstr(info->dlpi_name, kIgnite) == nullptr) return 0;
    ctx->bias = static_cast<uintptr_t>(info->dlpi_addr);
    ctx->found = true;
    for (int i = 0; i < info->dlpi_phnum && ctx->nsegs < kMaxSegs; i++) {
        const auto& ph = info->dlpi_phdr[i];
        if (ph.p_type != PT_LOAD || !(ph.p_flags & PF_R) || ph.p_filesz == 0) continue;
        // p_filesz, not p_memsz: only file-backed bytes, never the .bss tail.
        ctx->segs[ctx->nsegs++] = {static_cast<uint64_t>(ph.p_vaddr),
                                   reinterpret_cast<const uint8_t*>(ctx->bias + ph.p_vaddr),
                                   static_cast<size_t>(ph.p_filesz), (ph.p_flags & PF_X) != 0};
    }
    return 1;  // stop
}

// Make [addr, addr+len) writable+executable, write, restore R+X, flush icache.
bool patch_bytes(uintptr_t addr, const uint8_t* bytes, size_t len) {
    const uintptr_t pagesize = (uintptr_t)sysconf(_SC_PAGESIZE);
    const uintptr_t first = addr & ~(pagesize - 1);
    const uintptr_t last = (addr + len - 1) & ~(pagesize - 1);
    const size_t span = (last - first) + pagesize;  // 1 or 2 pages
    if (mprotect((void*)first, span, PROT_READ | PROT_WRITE | PROT_EXEC) != 0) {
        LOGE("inline: mprotect RWX failed @%p", (void*)addr);
        return false;
    }
    memcpy((void*)addr, bytes, len);
    __builtin___clear_cache((char*)addr, (char*)(addr + len));
    mprotect((void*)first, span, PROT_READ | PROT_EXEC);  // best effort
    return true;
}

// 0 = libignite not mapped yet (retry), 1 = patched, -1 = gave up (cached).
int g_state = 0;

}  // namespace

bool apply_adbreak_patch() {
#if !defined(__arm__) && !defined(__aarch64__)
    return false;
#else
    if (g_state != 0) return g_state > 0;

    Ctx ctx{};
    dl_iterate_phdr(iter_cb, &ctx);
    if (!ctx.found) {
        LOGW("inline: libignite not mapped yet — adbreak patch deferred");
        return false;
    }

    const pvlocate::Result r = pvlocate::find_adbreak_parser(ctx.segs, ctx.nsegs, kArch);
    uintptr_t vaddr = static_cast<uintptr_t>(r.parser);
    const char* how = "located by scan";
    if (vaddr == 0) {
        LOGW("inline: chapteringAdBreak parser not located (strings=%d refs=%d candidates=%d)",
             r.strings, r.refs, r.candidates);
#if defined(__arm__)
        vaddr = kLegacyParserVaddr;
        how = "6.24.7 fixed offset";
#else
        g_state = -1;
        return false;
#endif
    } else {
        LOGI("inline: chapteringAdBreak parser located at +0x%llx (strings=%d refs=%d)",
             (unsigned long long)vaddr, r.strings, r.refs);
    }

    const uintptr_t target = ctx.bias + vaddr;

    if (memcmp((const void*)target, kStub, sizeof(kStub)) == 0) {
        LOGI("inline: adbreak patch already applied @%p", (void*)target);
        g_state = 1;
        return true;
    }

#if defined(__arm__)
    // Version guard: the scan already checked the shape, but the fallback only
    // has this, so check it for both before writing.
    if (memcmp((const void*)target, kExpectPrologue, sizeof(kExpectPrologue)) != 0) {
        const uint8_t* g = (const uint8_t*)target;
        LOGE("inline: prologue mismatch @%p (got %02x %02x %02x %02x %02x %02x) — "
             "version drift, skipping adbreak patch", (void*)target,
             g[0], g[1], g[2], g[3], g[4], g[5]);
        g_state = -1;
        return false;
    }
#endif

    if (!patch_bytes(target, kStub, sizeof(kStub))) {
        g_state = -1;
        return false;
    }
    g_state = 1;
    LOGI("inline: chapteringAdBreak parser neutralized @%p (bias=%p +0x%x, %s) — mid-roll flag forced false",
         (void*)target, (void*)ctx.bias, (unsigned)vaddr, how);
    return true;
#endif
}

}  // namespace pvinline
