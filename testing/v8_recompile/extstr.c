// Node addon for test_killads_v8_recompile.js: a V8 string whose bytes live in a buffer we own, so the test can edit
// a script's source after V8 has compiled it, the way killads.js does inside Netflix. No headers needed.
#include <stddef.h>
#include <stdlib.h>
#include <string.h>
typedef void *env_t, *val_t, *info_t; typedef val_t (*cb_t)(env_t, info_t);
extern int napi_get_cb_info(env_t, info_t, size_t *, val_t *, val_t *, void **);
extern int napi_get_buffer_info(env_t, val_t, void **, size_t *);
extern int napi_create_function(env_t, const char *, size_t, cb_t, void *, val_t *);
extern int napi_set_named_property(env_t, val_t, const char *, val_t);
extern int node_api_create_external_string_latin1(env_t, char *, size_t, void *, void *, val_t *, _Bool *);
static char *g; static size_t gn;
static void arg(env_t e, info_t i, void **d, size_t *n) { size_t c = 1; val_t a[1]; napi_get_cb_info(e, i, &c, a, 0, 0); napi_get_buffer_info(e, a[0], d, n); }
static val_t make(env_t e, info_t i) { void *d; size_t n; val_t r = 0; _Bool copied = 1; arg(e, i, &d, &n); g = malloc(n); gn = n; memcpy(g, d, n);
  node_api_create_external_string_latin1(e, g, n, 0, 0, &r, &copied); return copied ? 0 : r; }
static val_t edit(env_t e, info_t i) { void *d; size_t n; arg(e, i, &d, &n); if (n == gn) memcpy(g, d, n); return 0; }
__attribute__((visibility("default"))) val_t napi_register_module_v1(env_t e, val_t x) { val_t f;
  napi_create_function(e, "make", 4, make, 0, &f); napi_set_named_property(e, x, "make", f);
  napi_create_function(e, "edit", 4, edit, 0, &f); napi_set_named_property(e, x, "edit", f); return x; }
