// pause_ads.h — hide Prime Video's pause-screen ad link from the player.
//
// WHY: GetVodPlaybackResources (PRS) hands the client a "pauseAdsResolutionUrl"
// (/getAds?version=v1&format=PAUSE_ADS_STATIC on the regolith host). The app
// fetches it when the viewer pauses. v15.5 had a Java request hook that could
// refuse that host; v16 has no such Java surface, so pause ads still show there
// (#352). The PRS body does pass the memcpy seam this hook already watches.
//
// HOW: change the first letter of the KEY, so the player sees a reply without a
// pause-ad link. One byte, same length, and the JSON stays valid whatever the
// value holds. Blanking the VALUE instead would leave an empty URL for the
// player to request, which is a case Amazon's own replies may never produce.
//
// Only a key whose value is a string starting with "http" or "/" is changed. The
// same seam also carries the player's JavaScript, where the name can appear as a
// property or in a schema; those are left alone.
//
// EVIDENCE: the field was seen in a PC capture on 2026-06-26. It has not been
// seen on a TV yet, so names_in_buffer() reports which related field NAMES a
// reply carries. It never copies a value: those hold session tokens.
// That scan is for the test build; drop it once a device log has settled this.

#pragma once
#include <cstddef>
#include <cstring>
#include <string.h>        // memmem (bionic)
#include "rego_filter.h"   // pvfilter::json_match_bracket

namespace pvfilter {

namespace pausedetail {
inline bool name_char(char c) {
    return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
}
inline size_t skip_ws(const char* b, size_t n, size_t i) {
    while (i < n && (b[i] == ' ' || b[i] == '\t' || b[i] == '\n' || b[i] == '\r')) ++i;
    return i;
}
// `q` is the index of the quote that opens a name. If a JSON key starts there,
// sets [name, name_end) and returns the index of the first byte of its value.
// Accepts \" too, for JSON carried inside a JSON string. Returns 0 otherwise,
// including when the buffer ends before the value starts.
inline size_t key_value_at(const char* b, size_t n, size_t q, size_t* name, size_t* name_end) {
    size_t i = q + 1;
    *name = i;
    while (i < n && name_char(b[i])) ++i;
    *name_end = i;
    if (i == *name) return 0;
    if (i < n && b[i] == '\\') ++i;
    if (i >= n || b[i] != '"') return 0;
    i = skip_ws(b, n, i + 1);
    if (i >= n || b[i] != ':') return 0;
    i = skip_ws(b, n, i + 1);
    return i < n ? i : 0;
}
}  // namespace pausedetail

// Hides every pause-ad link in the buffer. Returns how many it found.
// apply=false counts without writing.
inline int hide_pause_ads_link(char* buf, size_t n, bool apply = true) {
    static constexpr char kOpen[] = "\"pauseAdsResolutionUrl";
    static constexpr size_t kOpenLen = sizeof(kOpen) - 1;
    int hidden = 0;
    for (size_t from = 0; from < n;) {
        const void* hit = ::memmem(buf + from, n - from, kOpen, kOpenLen);
        if (hit == nullptr) break;
        size_t q = static_cast<size_t>(static_cast<const char*>(hit) - buf);
        from = q + kOpenLen;
        size_t name = 0, name_end = 0;
        size_t v = pausedetail::key_value_at(buf, n, q, &name, &name_end);
        if (v == 0 || name_end - name != kOpenLen - 1) continue;   // not a key, or a longer name
        if (buf[v] == '\\') ++v;                                   // \" opens a nested string
        if (v + 1 >= n || buf[v] != '"') continue;
        const char* s = buf + v + 1; size_t left = n - v - 1;
        if (s[0] != '/' && s[0] != '\\' && !(left >= 4 && std::memcmp(s, "http", 4) == 0)) continue;
        if (apply) buf[name] = 'x';
        ++hidden;
    }
    return hidden;
}

// Writes the names (never the values) of pause/overlay ad fields in the buffer to
// `out`, comma-separated: every key starting with "pauseAd", and "nonLinearAds"
// with the names of the fields inside it. Returns the number of names written.
inline int pause_field_names(const char* buf, size_t n, char* out, size_t cap) {
    int count = 0; size_t used = 0;
    if (cap == 0) return 0;
    out[0] = '\0';
    auto add = [&](const char* s, size_t len) {
        if (len == 0 || len > 40 || used + len + 2 > cap) return;
        if (used) out[used++] = ',';
        std::memcpy(out + used, s, len); used += len; out[used] = '\0'; ++count;
    };
    static constexpr const char* kStarts[] = { "\"pauseAd", "\"nonLinearAds" };
    for (const char* start : kStarts) {
        size_t len = std::strlen(start);
        for (size_t from = 0; from < n;) {
            const void* hit = ::memmem(buf + from, n - from, start, len);
            if (hit == nullptr) break;
            size_t q = static_cast<size_t>(static_cast<const char*>(hit) - buf);
            from = q + len;
            size_t name = 0, name_end = 0;
            size_t v = pausedetail::key_value_at(buf, n, q, &name, &name_end);
            if (v == 0) continue;
            add(buf + name, name_end - name);
            if (start != kStarts[1] || (buf[v] != '{' && buf[v] != '[')) continue;
            size_t close = json_match_bracket(buf, n, v);
            if (close == static_cast<size_t>(-1)) { add("(cut)", 5); continue; }
            if (close == v + 1) { add("(empty)", 7); continue; }
            for (size_t i = v + 1; i < close; ++i) {
                if (buf[i] != '"') continue;
                size_t a = 0, b = 0;
                if (pausedetail::key_value_at(buf, n, i, &a, &b) != 0) { add(buf + a, b - a); i = b; continue; }
                for (++i; i < close && buf[i] != '"'; ++i) if (buf[i] == '\\') ++i;   // skip a string value
            }
            from = close;
        }
    }
    return count;
}

}  // namespace pvfilter
