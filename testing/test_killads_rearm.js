'use strict';
// Host test for killads.js REARM (#370): re-applying the ad kill when Netflix rebuilds its ad code inside
// a long-lived process. Runs the real script in a vm sandbox with fake memory, a fake clock and manual timers.
// No device, APK or Frida needed: node testing/test_killads_rearm.js
const fs = require('fs');
const vm = require('vm');
const path = require('path');

const SRC = path.join(__dirname, '../patches/src/main/resources/netflix/native/killads.js');

const MEM = Buffer.alloc(8 * 1024 * 1024);
let brk = 0x1000;
function alloc(n) { const a = brk; brk += (n + 15) & ~15; return a; }

class P {
  constructor(o) { this.o = Number(o) >>> 0; }
  add(n) { return new P(this.o + Number(n instanceof P ? n.o : n)); }
  sub(n) { return new P((this.o - Number(n instanceof P ? n.o : n)) >>> 0); }
  compare(p) { return Math.sign(this.o - p.o); }
  chk(n) { if (this.o < 0x1000 || this.o + n > MEM.length) throw new Error('access violation @' + this.o.toString(16)); }
  readU8() { this.chk(1); return MEM[this.o]; }
  readCString(n) {
    this.chk(1);
    let e = this.o;
    const lim = n == null ? MEM.length : Math.min(MEM.length, this.o + n);
    while (e < lim && MEM[e]) e++;
    return MEM.toString('latin1', this.o, e);
  }
  readByteArray(n) { this.chk(n); return MEM.buffer.slice(MEM.byteOffset + this.o, MEM.byteOffset + this.o + n); }
  writeU8(b) { this.chk(1); MEM[this.o] = b; }
  writeByteArray(a) { this.chk(a.length); for (let i = 0; i < a.length; i++) MEM[this.o + i] = a[i]; }
  toString() { return '0x' + this.o.toString(16); }
}

let clock = 1764927000000;
const logs = [];
let timers = [];
let ranges = [];

const Memory = {
  protect() { return true; },
  alloc(n) { return new P(alloc(n)); },
  allocUtf8String(s) { const a = alloc(s.length + 1); MEM.write(s, a, 'latin1'); return new P(a); },
  scanSync(base, size, patStr) {
    base.chk(size);
    const needle = Buffer.from(patStr.split(' ').map(h => parseInt(h, 16)));
    const out = [], end = base.o + size;
    for (let i = base.o; (i = MEM.indexOf(needle, i)) >= 0 && i + needle.length <= end; i++) out.push({ address: new P(i), size: needle.length });
    return out;
  }
};

const sandbox = {
  console, Memory, ptr: x => new P(typeof x === 'string' ? parseInt(x) : x), NativePointer: P,
  Date: { now: () => clock }, JSON, Math, Object, String, Number, Uint8Array, parseInt, isNaN,
  NativeFunction: class { constructor() { return (lvl, tag, msg) => { logs.push(msg.readCString()); return 0; }; } },
  Module: { findGlobalExportByName() { return new P(0x10); } },
  Process: {
    enumerateRanges() { return ranges; },
    findRangeByAddress(a) { return ranges.find(r => a.o >= r.base.o && a.o < r.base.o + r.size) || null; },
    findModuleByName() { return null; }
  },
  setTimeout(fn, ms) { timers.push({ fn, ms }); return 0; }
};

let fail = 0;
function ok(c, m) { console.log((c ? 'PASS ' : 'FAIL ') + m); if (!c) fail++; }

// One copy of the ad code, shaped like the live 13.0.1-25028 source the V3 anchors were taken from.
const AD_CODE =
  'T.adverts=__assign(__assign({},T.manifest.adverts),{adBreaks:null===(o=T.manifest.adverts.adBreaks)?void 0:'
  + 'p.map(function(a,b){var c=e.normalize(a.locationMs);return c})});'
  + ' a.prototype.getAdMetadata=function(a){var b,c,d=this.mediaEventsManager.getAds(a);if(d){var e=1;b=d.map(f)}'
  + 'else{if(!a.adverts||!a.adverts.adBreaks.length)return;b=a.adverts.adBreaks.map(g)}'
  + 'b=this.adBreakHydrator.enrichAds(b);return b};'
  + ' z=function(e){var f=null==e?void 0:e.displayAd;return f};';
const REGION = 65536, AT = 4096;
function newCopy() {
  const base = alloc(REGION);
  MEM.write(AD_CODE, base + AT, 'latin1');
  const r = { base: new P(base), size: REGION, file: null };
  ranges.push(r);
  return r;
}
const text = r => MEM.toString('latin1', r.base.o + AT, r.base.o + AT + AD_CODE.length);
function patched(r) {
  const t = text(r);
  return t.includes(')?[]:[]   .map(') && t.includes('getAds(a);if(0){') && t.includes('else{if(1)b=[];else ')
    && t.includes('void 0:void 0     ;');
}
const untouched = r => text(r) === AD_CODE;
function take(name) { const i = timers.findIndex(t => t.fn.name === name); return i < 0 ? null : timers.splice(i, 1)[0]; }
// Run REARM passes until the window closes, as the timers would; the 5 s wake tick keeps running meanwhile.
function drain() {
  for (let n = 0; n < 1000 && sandbox.rearmBusy; n++) {
    const t = take('rearmPass'); if (!t) break;
    clock += t.ms; sandbox._wdLast = clock; t.fn();
  }
}
const logged = re => logs.some(m => re.test(m));
const since = () => logs.length;
const loggedSince = (i, re) => logs.slice(i).some(m => re.test(m));

vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(SRC, 'latin1')
  + '\n;this.__t={wakeWatch,patchV3,patchB,jsRanges,rwRanges,apply,noteSentinels,readSite,sentinelSummary};', sandbox);
const T = sandbox.__t;
timers = [];

ok(logged(/REARM ON/) && logged(/^wakeWatch armed/), 'REARM is on by default and its watchdog is armed');

// 1. A wake before anything landed does nothing.
const c1 = newCopy();
T.wakeWatch(); clock += 3600e3; let mark = since(); T.wakeWatch();
ok(!loggedSince(mark, /^REARM/) && !sandbox.rearmBusy, 'no re-arm before the first ad kill landed');

// 2. Launch: V3 + B land on the only copy.
T.patchV3(T.jsRanges()); T.patchB(T.rwRanges());
ok(sandbox.masterDone && sandbox.v3AdvDone && sandbox.v3MasterDone && sandbox.bDone && patched(c1), 'launch: V3 and B land on copy 1');

// 3. Sentinels are recorded after the landing and stay quiet while the copy is intact.
clock += 5000; T.wakeWatch();
ok(sandbox.sentinels.length === 4, 'four sentinels recorded (V3-ADV, V3-M2, V3-M1, B): ' + sandbox.sentinels.length);
clock += 15000; mark = since(); T.wakeWatch(); clock += 15000; T.wakeWatch();
ok(!loggedSince(mark, /^REARM/), 'intact sentinels and a regular tick do not re-arm');

// 4. Wake with no fresh copy: the window searches, finds nothing and restores the old state.
const before = { adv: String(sandbox.v3AdvSite), m1: String(sandbox.v3M1Site), b: String(sandbox.bSite) };
clock += 9 * 3600e3; mark = since(); T.wakeWatch();
ok(loggedSince(mark, /^REARM #1: wake: .*patched copy intact 4\/4; re-checking V3-ADV\+V3-MASTER\+B/) && sandbox.rearmBusy,
  'a 9 h wake gap opens REARM #1 and logs the plan and sentinel state');
ok(!sandbox.masterDone && !sandbox.bDone, 'the window clears the ad flags');
sandbox.tries = 0; timers = []; T.apply();
const deferred = take('apply');
ok(deferred && deferred.ms === 5000 && sandbox.tries === 0, 'apply() steps aside while a REARM window is open');
sandbox.setTimeout(sandbox.rearmPass, 0);
drain();
ok(loggedSince(mark, /^REARM #1: no unpatched ad code in 180\.0 s; the patched copy is still the live one/), 'no fresh copy: logged as such');
ok(sandbox.masterDone && sandbox.v3MasterDone && sandbox.bDone && String(sandbox.v3AdvSite) === before.adv
  && String(sandbox.v3M1Site) === before.m1 && String(sandbox.bSite) === before.b, 'no fresh copy: previous state restored');

// 5. Wake after Netflix rebuilt its ad code: the fresh copy is found and patched.
const c2 = newCopy();
ok(untouched(c2), 'copy 2 starts unpatched');
clock += 3 * 3600e3; mark = since(); T.wakeWatch(); drain();
ok(patched(c2) && patched(c1), 'wake + fresh copy: copy 2 patched, copy 1 left as it was');
ok(loggedSince(mark, /^REARM #2: unpatched ad code found and patched after .* \(V3-ADV\+V3-MASTER\+B\)/)
  && loggedSince(mark, /^REARM #2: ad kill re-applied/), 'wake + fresh copy: found and re-applied lines logged');
ok(sandbox.masterDone && sandbox.bDone && !sandbox.rearmBusy, 'flags set again and the window closed');
ok(sandbox.v3AdvSite.o > c2.base.o && sandbox.v3AdvSite.o < c2.base.o + REGION, 'sentinels follow the newest copy');

// 6. Two fresh copies in one window: V3 edits the first hit, the follow-up sweep catches the second.
const c3 = newCopy(), c4 = newCopy();
clock += 3600e3; mark = since(); T.wakeWatch(); drain();
ok(patched(c3) && patched(c4), 'two fresh copies: both patched');
ok(loggedSince(mark, /^REARM #3: another unpatched copy of the ad code/), 'second copy logged');

// 7. Sentinel trigger without a wake gap: the last patched copy is released and a new one appears.
const c5 = newCopy();
clock += 5000; T.wakeWatch();                     // record sentinels for the current copy
new P(sandbox.v3AdvSite.o + 19).writeByteArray([...Buffer.from('XXXXXXXX')]);   // its memory was reused
clock += 15000; mark = since(); T.wakeWatch();
ok(loggedSince(mark, /^REARM #4: patched V3-ADV no longer in memory/), 'changed sentinel bytes open a window without a wake gap');
drain();
ok(patched(c5) && loggedSince(mark, /^REARM #4: ad kill re-applied/), 'sentinel trigger: copy 5 patched');

// 8. Amazon ARM32: sentinel reads go only through the kernel reader.
const saved = { mode: sandbox.scanMode, kr: sandbox.kernelRead };
sandbox.scanMode = 'snapshot'; sandbox.kernelRead = null;
T.noteSentinels();
ok(sandbox.sentinels.length === 0 && T.sentinelSummary() === 'patched-copy check off', 'Amazon without a kernel reader: no sentinels');
const kcalls = [];
sandbox.kernelRead = (dst, src, n) => {
  kcalls.push(src.o);
  if (src.o < 0x1000 || src.o + n > MEM.length) return -1;   // unmapped: an error value, not a fault
  MEM.copy(MEM, dst.o, src.o, src.o + n); return n;
};
ok(T.readSite(new P(0x10), 8) === null && kcalls.length === 1, 'Amazon: an unmapped site reads as null via the kernel reader');
T.noteSentinels();
ok(sandbox.sentinels.length === 4 && kcalls.length === 5, 'Amazon: sentinels recorded through the kernel reader');
sandbox.scanMode = saved.mode; sandbox.kernelRead = saved.kr; T.noteSentinels();

// 9. A tick that is late but under the gap threshold is not a wake.
clock += 5000; T.wakeWatch(); clock += 59000; mark = since(); T.wakeWatch();
ok(!loggedSince(mark, /^REARM/), 'a 59 s late tick is not treated as a wake');

console.log(fail ? ('\n' + fail + ' FAILED') : '\nALL PASS');
process.exit(fail ? 1 : 0);
