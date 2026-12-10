// Host test for adbreak_locator.h.
//   g++ -std=c++17 -Wall -Wextra test_adbreak_locator.cpp -o t && ./t
// Optionally also check real engine binaries (not committed; see v16-recon):
//   ./t thumb path/to/armeabi-v7a/libignite.so  arm64 path/to/arm64-v8a/libignite.so

#include "adbreak_locator.h"

#include <cstdio>
#include <cstdlib>
#include <fstream>
#include <iterator>
#include <vector>

using namespace pvlocate;

static int g_fail = 0;
#define CHECK(c) do { if (!(c)) { printf("FAIL %s:%d %s\n", __FILE__, __LINE__, #c); g_fail++; } } while (0)

static void put32(std::vector<uint8_t>& b, size_t at, uint32_t v) { memcpy(&b[at], &v, 4); }
static void put16(std::vector<uint8_t>& b, size_t at, uint16_t v) { memcpy(&b[at], &v, 2); }
static Image image(const std::vector<uint8_t>& b) { return {b.data(), 0, b.size()}; }

static void thumb_fn(std::vector<uint8_t>& b, size_t fn, size_t str) {
    memcpy(&b[fn], kThumbPrologue, sizeof(kThumbPrologue));
    put16(b, fn + 0x34, 0x4914);                         // ldr r1,[pc,#0x50]
    put16(b, fn + 0x38, 0x4479);                         // add r1,pc
    put32(b, ((fn + 0x38) & ~size_t{3}) + 0x50, uint32_t(str - (fn + 0x38 + 4)));
}
static void arm64_fn(std::vector<uint8_t>& b, size_t fn, size_t str) {
    memcpy(&b[fn], kArm64Prologue, sizeof(kArm64Prologue));
    const int64_t pg = int64_t(str >> 12) - int64_t((fn + 0x58) >> 12);
    const uint32_t im = uint32_t(pg) & 0x1fffff;
    put32(b, fn + 0x58, 0x90000001u | (im & 3) << 29 | (im >> 2) << 5);   // adrp x1
    put32(b, fn + 0x5c, 0x91000021u | uint32_t(str & 0xfff) << 10);       // add x1,x1
}

static void synthetic(Isa isa, void (*emit)(std::vector<uint8_t>&, size_t, size_t)) {
    const size_t str = 0x1235, fn = 0x8004;
    std::vector<uint8_t> b(0x10000, 0);
    memcpy(&b[str], kFlagName, sizeof(kFlagName));
    CHECK(find_parser(image(b), isa).vaddr == 0);                 // nothing there
    emit(b, fn, str);
    Result r = find_parser(image(b), isa);
    CHECK(r.vaddr == fn && !r.pinned && r.matches == 1);

    auto wrong = b; wrong[str + 3] ^= 1;                          // other string
    CHECK(find_parser(image(wrong), isa).vaddr == 0);
    auto longer = b; longer[str + sizeof(kFlagName) - 1] = 'X';   // prefix only
    CHECK(find_parser(image(longer), isa).vaddr == 0);
    auto twice = b; emit(twice, 0xa000, str);                     // ambiguous
    r = find_parser(image(twice), isa);
    CHECK(r.vaddr == 0 && r.matches == 2);
    auto cut = b; cut.resize(fn + 0x20);                          // runs off the end
    CHECK(find_parser(image(cut), isa).vaddr == 0);
    CHECK(find_parser({b.data(), 0, 0}, isa).vaddr == 0);
}

static void real(Isa isa, const char* path) {
    std::ifstream f(path, std::ios::binary);
    std::vector<uint8_t> b((std::istreambuf_iterator<char>(f)), {});
    CHECK(!b.empty());
    if (b.empty()) return;
    // First PT_LOAD has offset == vaddr == 0, so the file doubles as the image.
    const Image im{b.data(), 0, b.size()};
    const Result pin = find_parser(im, isa);
    printf("%s: vaddr=0x%zx pinned=%d matches=%d\n", path, size_t(pin.vaddr), pin.pinned, pin.matches);
    CHECK(pin.vaddr != 0);
    if (pin.vaddr == 0) return;
    // Shift the image by one page so no pinned offset lines up: this forces the
    // scan path, which must land on the same function and find it only once.
    std::vector<uint8_t> s(b.size() + 0x1000, 0);
    memcpy(&s[0x1000], b.data(), b.size());
    const Result scan = find_parser(image(s), isa);
    printf("  scan: vaddr=0x%zx pinned=%d matches=%d\n", size_t(scan.vaddr - 0x1000), scan.pinned, scan.matches);
    CHECK(!scan.pinned && scan.matches == 1 && scan.vaddr == pin.vaddr + 0x1000);
}

int main(int argc, char** argv) {
    synthetic(Isa::Thumb, thumb_fn);
    synthetic(Isa::Arm64, arm64_fn);
    for (int i = 1; i + 1 < argc; i += 2)
        real(strcmp(argv[i], "arm64") == 0 ? Isa::Arm64 : Isa::Thumb, argv[i + 1]);
    printf(g_fail ? "%d FAILED\n" : "all passed\n", g_fail);
    return g_fail != 0;
}
