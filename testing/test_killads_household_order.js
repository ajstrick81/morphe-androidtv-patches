'use strict';
// Household builds: the ad kill must land right after the gate dispatcher, even if the other household edits
// never do (13.2.3-27285, 2026-12-25). No device needed: node testing/test_killads_household_order.js [killads.js]
const fs = require('fs'), vm = require('vm'), path = require('path');
const SRC = process.argv[2] || path.join(__dirname, '../patches/src/main/resources/netflix/native/killads.js');
const AD = 'T.adverts={adBreaks:null===(o=T.manifest.adverts.adBreaks)?void 0:p.map(function(a,b){var c=e.normalize(a.locationMs);return c})};'
  + 'a.getAdMetadata=function(a){var b,c,d=this.m.getAds(a);if(d){var e=1;b=d.map(f)}'
  + 'else{if(!a.adverts||!a.adverts.adBreaks.length)return;b=a.adverts.adBreaks.map(g)}return b};';
const DISPLAY = 'c=yield g(a),f=null==(e=h(c))?void 0:e.displayAd;if(f){return k(f)}';
const PAGE = 'return o.abrupt("return",{page:r.pinotPlaymodePausePageV2,requestTs:i,responseTs:l});';
const PAUSE = DISPLAY + PAGE;
const GATE = 'switch(t){case"clcsInterstitialGate":case"clcsInterstitialPreProfileGate":return 1}';
let fail = 0;
const ok = (c, m) => { console.log((c ? 'PASS ' : 'FAIL ') + m); if (!c) fail++; };

// Every async scan takes 400 ms, so with the household loops running a scan is pending almost all the time.
function run({ household, gate, seconds, pauseAt, pageAt }) {
  const M = Buffer.alloc(16 << 20), logs = [], ranges = []; let brk = 0x1000, clock = 1e12, q = [], seq = 0;
  const alloc = n => { const a = brk; brk += (n + 15) & ~15; if (brk > M.length) throw Error('sandbox memory full'); return a; };
  class P {
    constructor(o) { this.o = Number(o) >>> 0; }
    add(n) { return new P(this.o + Number(n instanceof P ? n.o : n)); } sub(n) { return new P(this.o - Number(n instanceof P ? n.o : n)); }
    compare(p) { return Math.sign(this.o - p.o); } chk(n) { if (this.o < 0x1000 || this.o + n > M.length) throw Error('av'); }
    readU8() { this.chk(1); return M[this.o]; }
    readCString(n) { this.chk(1); const l = n == null ? M.length : Math.min(M.length, this.o + n); let e = this.o; while (e < l && M[e]) e++; return M.toString('latin1', this.o, e); }
    readByteArray(n) { this.chk(n); return M.buffer.slice(M.byteOffset + this.o, M.byteOffset + this.o + n); }
    writeU8(b) { this.chk(1); M[this.o] = b; } writeByteArray(a) { this.chk(a.length); a.forEach((b, i) => { M[this.o + i] = b; }); }
    toString() { return '0x' + this.o.toString(16); }
  }
  const scanSync = (b, size, p) => {
    const w = p.split(' ').map(h => (h === '??' ? -1 : parseInt(h, 16))), first = Buffer.from([w[0]]), out = [];
    for (let i = b.o; (i = M.indexOf(first, i)) >= 0 && i + w.length <= b.o + size; i++) if (w.every((c, k) => c < 0 || M[i + k] === c)) out.push({ address: new P(i), size: w.length });
    return out;
  };
  const later = (f, ms) => { q.push({ f, at: clock + (ms || 0), n: seq++ }); return 0; };
  const put = s => { const a = alloc(65536); M.write(s, a + 4096, 'latin1'); ranges.push({ base: new P(a), size: 65536, file: null }); return () => M.toString('latin1', a + 4096, a + 4096 + s.length); };
  const ad = put(AD); if (gate) put(GATE);
  let pause = null; const loadPause = () => { pause = put(pageAt ? DISPLAY : PAUSE); }; if (pauseAt) later(loadPause, pauseAt * 1000); else loadPause();
  if (pageAt) put('nrdp.gibbon');   // apply() waits for the runtime to show up
  let page = null; if (pageAt) later(() => { page = put(PAGE); }, pageAt * 1000);
  const strings = new Map(), sb = {
    console, JSON, Math, Object, String, Number, Uint8Array, parseInt, isNaN, isFinite, Date: { now: () => clock }, NativePointer: P, ptr: x => new P(x),
    NativeFunction: class { constructor() { return (l, t, m) => { logs.push({ t: (clock - 1e12) / 1000, m: m.text }); return 0; }; } },
    Module: { findGlobalExportByName: () => new P(16), findExportByName: () => new P(16) },
    Process: { pageSize: 4096, pointerSize: 4, arch: 'arm64', enumerateRanges: () => ranges, findModuleByName: n => (n === 'libgibbon.so' ? { base: new P(0x1000), size: 0 } : null),
      findRangeByAddress: a => ranges.find(r => a.o >= r.base.o && a.o < r.base.o + r.size) || null },
    setTimeout: later,
    Memory: { protect() { return true; }, alloc: n => new P(alloc(n)), scanSync, allocUtf8String: s => ({ text: s }),
      scan(b, s, p, cb) { later(() => { scanSync(b, s, p).forEach(h => cb.onMatch(h.address, h.size)); cb.onComplete(); }, 400); } }
  };
  vm.createContext(sb);
  vm.runInContext(fs.readFileSync(SRC, 'latin1').replace('var HH_ENABLED=false;', `var HH_ENABLED=${household};`), sb);
  for (const end = clock + seconds * 1000; ;) {
    let k = -1; for (let i = 0; i < q.length; i++) if (k < 0 || q[i].at < q[k].at || (q[i].at === q[k].at && q[i].n < q[k].n)) k = i;
    if (k < 0 || q[k].at > end) break;
    const [t] = q.splice(k, 1); clock = Math.max(clock, t.at); t.f();
  }
  const at = re => { const l = logs.find(x => re.test(x.m)); return l ? l.t : null; };
  return { pause: at(/^PATCH B: pause/), page: at(/^PATCH B-PAGE/), pagePatched: !!page && page().includes('{page:null                      ,requestTs:'), pausePatched: pause().includes('void 0:void 0     ;') && pause().includes('{page:null                      ,requestTs:'),
    landed: at(/^PATCH V3-MASTER/), gate: at(/^PATCH CLCS\(fast\)/), first: at(/^adkFirst: ad kill landed/), armed: at(/^adkFirst armed/),
    patched: ad().includes(')?[]:[]   .map(') && ad().includes('if(e){') && ad().includes('{if(a)b=[];else'), hhLanded: vm.runInContext('hhLanded()', sb) };
}

const a = run({ household: true, gate: true, seconds: 90 });
ok(a.gate !== null && !a.hhLanded, `the gate lands (${a.gate} s) and the other household edits never do`);
ok(a.patched && a.landed !== null && a.landed >= a.gate && a.landed - a.gate <= 5, `ad kill lands within 5 s of the gate (${a.landed} s)`);
ok(a.pausePatched && a.pause - a.landed <= 3, `pause patch follows within 3 s (${a.pause} s)`);
const d = run({ household: true, gate: true, seconds: 90, pauseAt: 25 });
ok(d.pausePatched && d.pause >= 25 && d.pause <= 33, `pause code loading at 25 s is patched within 8 s (${d.pause} s)`);
const b = run({ household: true, gate: false, seconds: 90 });
ok(b.patched && b.landed !== null && b.landed >= 30 && b.landed <= 35, `no gate found: ad kill waits 30 s, not longer (${b.landed} s)`);
const c = run({ household: false, gate: true, seconds: 30 });
ok(c.patched && c.landed !== null && c.landed < 2 && c.armed === null, `household off: unchanged, adkFirst never arms (${c.landed} s)`);
for (const household of [true, false]) {
  const e = run({ household, gate: true, seconds: 90, pageAt: 25 });
  ok(e.pause !== null && e.pause < 25 && e.pagePatched && e.page <= 65, `household ${household ? 'on' : 'off'}: a pause page loading at 25 s is patched too (${e.pause} s, ${e.page} s)`);
}
if (fail) process.exit(1);
