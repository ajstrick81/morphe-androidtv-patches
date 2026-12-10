// ignite_inline_patch.cpp — see ignite_inline_patch.h.
//
// Finds libignite's chapteringAdBreak parser (adbreak_locator.h) and overwrites
// its entry with a stub that forces the parsed flag to false:
//
//   armeabi-v7a (Thumb)                    arm64-v8a
//     movs r1, #0     ; 2100                 strb wzr, [x0]   ; 3900001f
//     strb r1, [r0]   ; 7001                 ret              ; d65f03c0
//     bx   lr         ; 4770
//
// Parser ABI: (out* /*r0,x0*/, opts* /*r1,x1*/). On v7a the single caller uses
// the returned r0 as the flag address, so r0 must survive (it does). On arm64
// the single caller re-derives the address from its own stack and ignores x0.
// The original's parse object is stack-local, so skipping it has no side effect.
// False is what a normal (non-ad) play-from-utc already carries, so forcing it
// strips only the mid-roll insertion and leaves playback/seek untouched.

#include "ignite_inline_patch.h"
#include "adbreak_locator.h"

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

#if defined(__aarch64__)
constexpr pvlocate::Isa kIsa = pvlocate::Isa::Arm64;
constexpr uint8_t kStub[] = {0x1f, 0x00, 0x00, 0x39, 0xc0, 0x03, 0x5f, 0xd6};
#elif defined(__arm__)
constexpr pvlocate::Isa kIsa = pvlocate::Isa::Thumb;
constexpr uint8_t kStub[] = {0x00, 0x21, 0x01, 0x70, 0x70, 0x47};
#else
#error "ignite_inline_patch: unsupported ABI"
#endif

struct Ctx {
    pvlocate::Image image;
    bool found;
};

int iter_cb(struct dl_phdr_info* info, size_t /*size*/, void* data) {
    auto* ctx = static_cast<Ctx*>(data);
    if (info->dlpi_name == nullptr) return 0;
    if (strstr(info->dlpi_name, kIgnite) == nullptr) return 0;
    for (int i = 0; i < info->dlpi_phnum; i++) {
        const auto& ph = info->dlpi_phdr[i];
        // Both .rodata (the flag name) and .text live in this one R+X segment.
        if (ph.p_type != PT_LOAD || (ph.p_flags & (PF_R | PF_X)) != (PF_R | PF_X)) continue;
        ctx->image = {reinterpret_cast<const uint8_t*>(info->dlpi_addr),
                      static_cast<uintptr_t>(ph.p_vaddr),
                      static_cast<uintptr_t>(ph.p_vaddr + ph.p_filesz)};
        ctx->found = true;
        break;
    }
    return 1;  // stop
}

// Make [addr, addr+len) writable+executable, run fn, restore RX, flush icache.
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
    // Restore R+X (best effort; the write is already complete either way).
    mprotect((void*)first, span, PROT_READ | PROT_EXEC);
    return true;
}

}  // namespace

PatchResult apply_adbreak_patch() {
    Ctx ctx{};
    dl_iterate_phdr(iter_cb, &ctx);
    if (!ctx.found) return PatchResult::NotMapped;

    const pvlocate::Result r = pvlocate::find_parser(ctx.image, kIsa);
    if (r.vaddr == 0) {
        LOGE("inline: chapteringAdBreak parser not found (scan matches=%d) — "
             "unsupported engine build, mid-roll patch skipped", r.matches);
        return PatchResult::Unsupported;
    }

    const uintptr_t target = reinterpret_cast<uintptr_t>(ctx.image.base) + r.vaddr;
    if (!patch_bytes(target, kStub, sizeof(kStub))) return PatchResult::Unsupported;

    LOGI("inline: chapteringAdBreak parser neutralized @%p (+0x%zx, %s) — mid-roll flag forced false",
         (void*)target, (size_t)r.vaddr, r.pinned ? "known offset" : "found by scan");
    return PatchResult::Applied;
}

}  // namespace pvinline
