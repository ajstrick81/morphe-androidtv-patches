'use strict';
// Saved compiled copies of Netflix's scripts (#317, #414): the first launch of an install drops them, later launches
// keep a start-up copy, and code that has already run is never saved. No device needed:
//   node testing/test_killads_script_cache.js [killads.js]
const fs = require('fs'), vm = require('vm'), path = require('path');
const SRC = process.argv[2] || path.join(__dirname, '../patches/src/main/resources/netflix/native/killads.js');
const text = fs.readFileSync(SRC, 'latin1');
const LISTENER = 'nrdp$1.script.addEventListener("script",(e=>{0!==e.version&&e.usedCache||e.cache(1)}))';
// Stand-in for the bootstrap JS: the listener killads.js looks for, then a uiLoaded handler that saves again.
const BOOT = 'init(),' + LISTENER + ',nrdp$1.gibbon.addEventListener("uiLoaded",(()=>{for(const e of nrdp$1.script.scripts())e&&(e.version<100||!e.usedCache)&&e.cache(100)}));';
const BOOT_1301 = BOOT.replace(/nrdp\$1/g, 'nr'), LISTENER_1301 = LISTENER.replace('nrdp$1', 'nr');   // same code, other name
let fail = 0;
const ok = (c, m) => { console.log((c ? 'PASS ' : 'FAIL ') + m); if (!c) fail++; };

// One launch. `at`: where the listener sits. `gibbonAt`: when libgibbon.so appears (ms). `disk`: files that survive.
function launch({ at = 0x3c70f31, household = false, disk, lib = '/data/app/~~AAAA==/com.netflix.ninja.clone-BBBB==/lib/arm/', cmdline = 'com.netflix.ninja.clone', noPath = false, gibbonAt = 300, boot = BOOT, readOnly = false, scanMs = 0, engine = 'libgibbon.so', seconds = 20 }) {
  const BASE = 0x1000000, LISTEN_AT = BASE + at, bootStart = LISTEN_AT - Math.max(0, boot.indexOf(LISTENER), boot.indexOf(LISTENER_1301));
  const mem = Buffer.from(boot + '\0', 'latin1'), heap = Buffer.alloc(1 << 16), logs = []; let brk = 0x1000, clock = 1e12, q = [], seq = 0, scans = 0;
  const region = (o, n) => { if (o >= bootStart && o + n <= bootStart + mem.length) return [mem, o - bootStart]; if (o >= 0x1000 && o + n <= heap.length) return [heap, o]; throw Error('av'); };
  class P {
    constructor(o) { this.o = Number(o); } add(n) { return new P(this.o + Number(n)); } sub(n) { return new P(this.o - Number(n)); } toString() { return '0x' + this.o.toString(16); }
    readU8() { const [m, i] = region(this.o, 1); return m[i]; }
    readCString(n) { const [m, i] = region(this.o, 1); let e = i; while (e < m.length && m[e] && (n == null || e - i < n)) e++; return m.toString('latin1', i, e); }
    writeByteArray(a) { const [m, i] = region(this.o, a.length); a.forEach((b, k) => { m[i + k] = b; }); }
  }
  const gibbon = { name: engine, path: noPath ? engine : lib && lib + engine, base: new P(BASE), size: 0x4000000, enumerateRanges: () => [{ base: new P(bootStart), size: mem.length }] };
  const fds = {}; let nfd = 3;
  const fn = { open: (p, fl) => { const k = p.readCString(); if (fl & 0x40) { if (readOnly) return -1; disk[k] = ''; } else if (!(k in disk)) return -1; fds[nfd] = k; return nfd++; }, write: (fd, b, n) => { disk[fds[fd]] += b.readCString(n); return n; }, read: (fd, b, n) => { const s = disk[fds[fd]].slice(0, n); b.writeByteArray([...Buffer.from(s + '\0', 'latin1')]); return s.length; }, close: () => 0 };
  const later = (f, ms) => { q.push({ f, at: clock + (ms || 0), n: seq++ }); return 0; };
  const sb = {
    console, JSON, Math, Object, String, Number, Uint8Array, parseInt, isNaN, isFinite, Date: { now: () => clock }, NativePointer: P, ptr: x => new P(x), setTimeout: later,
    NativeFunction: class { constructor(p) { return p.name ? fn[p.name] : (l, t, m) => { logs.push({ t: clock - 1e12, m: m.readCString() }); return 0; }; } },
    Module: { findGlobalExportByName: n => (n in fn ? { name: n } : /^(process_vm|__system)/.test(n) ? null : {}) },
    Process: { pageSize: 4096, pointerSize: 4, arch: 'arm', enumerateRanges: () => { scans++; clock += scanMs; return []; }, findRangeByAddress: a => (noPath && lib && a.o === BASE ? { base: a, size: 4096, file: { path: lib + engine } } : null),
      findModuleByName: n => (n === engine ? (clock - 1e12 >= gibbonAt ? gibbon : null) : n === 'libnetflix.so' ? { name: n, base: new P(0x1000), size: 0x1d6000 } : null) },
    Memory: { protect: () => true, alloc: n => { const a = brk; brk += n + 16; return new P(a); }, allocUtf8String: s => { const b = Buffer.from(s + '\0', 'utf8'), a = brk % 0xf000 + b.length > 0xf000 ? 0x4000 : brk; brk = a + b.length; b.copy(heap, a); return new P(a); },
      scan() {}, scanSync: (b, n, p) => { const i = mem.indexOf(Buffer.from(p.split(' ').map(h => parseInt(h, 16)))); return b.o === bootStart && i >= 0 ? [{ address: new P(bootStart + i), size: 36 }] : []; } }
  };
  disk['/proc/self/cmdline'] = cmdline + '\0\0';
  vm.createContext(sb); vm.runInContext(text.replace('var HH_ENABLED=false;', `var HH_ENABLED=${household};`), sb);
  for (const end = clock + seconds * 1000; ;) {
    let k = -1; for (let i = 0; i < q.length; i++) if (k < 0 || q[i].at < q[k].at || (q[i].at === q[k].at && q[i].n < q[k].n)) k = i;
    if (k < 0 || q[k].at > end) break; const [t] = q.splice(k, 1); clock = Math.max(clock, t.at); t.f();
  }
  // Now run the bootstrap JS that's left in memory: one script loads, then the UI comes up.
  const js = mem.toString('latin1', 0, mem.length - 1), did = [], on = {};
  const script = v => ({ version: v, usedCache: v > 0, cache: n => did.push(n) });
  const add = (n, f) => { on[n] = f; };
  new Function(boot === BOOT_1301 ? 'nr' : 'nrdp$1', 'init', js)({ script: { addEventListener: add, clearScriptCache: () => did.push('clear'), scripts: () => [script(1)] }, gibbon: { addEventListener: add } }, () => {});
  if (on.script) on.script(script(0)); on.uiLoaded();
  const l = logs.find(x => /^PATCH GIBBON/.test(x.m) && !/not loaded yet/.test(x.m));
  return { did: did.join(), log: l ? l.m : '', t: l ? l.t : null, sameLength: js.length === boot.length };
}

const disk = {};
const one = launch({ disk }), two = launch({ disk }), three = launch({ disk });
ok(one.did === 'clear' && one.sameLength && /first launch of this install\]/.test(one.log), `first launch: old copies dropped, nothing saved (${one.did})`);
ok(two.did === '1' && /saved scripts kept \+ e\.cache\(100\) neutered/.test(two.log), `second launch: only the start-up copy is saved (${two.did})`);
ok(three.did === '1', 'third launch: same');
const upd = launch({ disk, lib: '/data/app/~~CCCC==/com.netflix.ninja.clone-DDDD==/lib/arm/' });
ok(upd.did === 'clear', 'installing another build over it: dropped again');
ok(launch({ disk, lib: '/data/app/~~CCCC==/com.netflix.ninja.clone-DDDD==/lib/arm/' }).did === '1', '...once');
const h = {}; launch({ disk: h, household: true });
ok(launch({ disk: h, household: true }).did === 'clear', 'household builds: cleared on every launch, as before');
for (const [n, at] of [['13.2.1', 0x3c6af99], ['an unlisted address', 0x3c00123]]) ok(launch({ disk: {}, at }).did === 'clear', `found on ${n}`);
for (const at of [0x542c77a, 0x4c00123]) {
  const old = {}, o = { disk: old, engine: 'libnetflix.so', boot: BOOT_1301, at }, o1 = launch(o), o2 = launch(o);
  ok(o1.did === 'clear' && o1.sameLength && o2.did === '1' && o1.t < 400, `13.0.1, engine inside libnetflix.so, ${at === 0x542c77a ? 'known' : 'other'} address: works the same`);
}
const ro = {}; launch({ disk: ro, readOnly: true }); const ro2 = launch({ disk: ro, readOnly: true });
ok(ro2.did === 'clear' && /clearing again next launch: cannot create the marker/.test(ro2.log), 'marker not writable: cleared every launch, and the log says so');
for (const [n, o] of [['module path not absolute', { noPath: true }], ['process name unreadable', { cmdline: '' }]]) {
  const k = {}, x = launch({ disk: k, ...o }), y = launch({ disk: k, ...o }); ok(x.did === 'clear' && y.did === '1', `${n}: still remembered`);
}
ok(launch({ disk: {}, lib: null }).did === 'clear', 'install not recognisable: cleared');
const slow = launch({ disk: {}, gibbonAt: 4000, scanMs: 10000 });
ok(slow.t !== null && slow.t <= 4040, `slow TV (10 s per memory scan, libgibbon.so at 4 s): not held up by the launch scans (${slow.t} ms)`);
// edilson's first launch on 15afc82: Netflix was still loading in the background when the 8 s wait ran out.
const bg = {}, b1 = launch({ disk: bg, gibbonAt: 25000, scanMs: 10000, seconds: 60 }), b2 = launch({ disk: bg });
ok(b1.t <= 25040 && b2.did === '1', `engine loads at 25 s, 10 s per scan: still on time (${b1.t} ms), remembered`);
const lt = {}, l1 = launch({ disk: lt, gibbonAt: 63000, scanMs: 10000, seconds: 200 }), l2 = launch({ disk: lt });
ok(/maybe too late, not checked for \d+ ms/.test(l1.log) && l2.did === 'clear', 'engine loads after a minute, during a scan: cleared again next launch');
const none = launch({ disk: {}, gibbonAt: 1e9 });
ok(none.did === '1,100' && none.t === null, 'no engine library: nothing changed');
const odd = launch({ disk: {}, boot: BOOT.replace(LISTENER, 'other()'.padEnd(LISTENER.length)).replace('other()', 'init() ') });
ok(odd.did === '100' && /not recognised/.test(odd.log), 'unknown bootstrap code: left alone, and the log says so');
console.log(fail ? `\n${fail} FAILED` : '\nALL PASS'); process.exit(fail ? 1 : 0);
