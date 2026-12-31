'use strict';
// Host test for killads.js REARM (#370): re-applying the ad kill when Netflix rebuilds its ad code inside
// a long-lived process. Runs the real script in a vm sandbox with fake memory, a fake clock and manual timers.
// No device, APK or Frida needed: node testing/test_killads_rearm.js
const fs = require('fs');
const vm = require('vm');
const path = require('path');

const SRC = process.argv[2] || path.join(__dirname, '../patches/src/main/resources/netflix/native/killads.js');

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
    if (patStr.includes('??')) {   // Frida wildcard byte
      const want = patStr.split(' ').map(h => (h === '??' ? -1 : parseInt(h, 16)));
      const out = [], end = base.o + size;
      for (let i = base.o; i + want.length <= end; i++) {
        let k = 0;
        while (k < want.length && (want[k] < 0 || MEM[i + k] === want[k])) k++;
        if (k === want.length) out.push({ address: new P(i), size: want.length });
      }
      return out;
    }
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
  return t.includes(')?[]:[]   .map(') && t.includes('getAds(a);if(e){') && t.includes('else{if(a)b=[];else ')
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

const BASE = new Set(Object.keys(sandbox));   // what a fresh process starts from
const PAGE_HEX = [...Buffer.from('{page:')].map(b => b.toString(16)).join(' ');
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(SRC, 'latin1')
  + '\n;this.__t={wakeWatch,patchV3,patchB,jsRanges,rwRanges,apply,noteSentinels,readSite,sentinelSummary};', sandbox);
const T = sandbox.__t;
timers = [];
sandbox._gbDone = true;   // the script-cache edit's timer was just dropped; the launch scans wait for it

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
ok(!loggedSince(mark, /^REARM #/), 'intact sentinels and a regular tick do not re-arm');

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
ok(sandbox.v3Copies.length === 3 && sandbox.v3Copies.every(c => c.a.o > c3.base.o && c.a.o < c3.base.o + REGION),
  'two fresh copies: the first one stays under watch');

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
const extra = sandbox.v3Copies.length;   // earlier patched copies (case 6) are watched too
ok(extra === 3 && sandbox.sentinels.length === 4 + extra && kcalls.length === 5 + extra, 'Amazon: sentinels recorded through the kernel reader (every patched copy)');
sandbox.scanMode = saved.mode; sandbox.kernelRead = saved.kr; T.noteSentinels();

// 9. A tick that is late but under the gap threshold is not a wake.
clock += 5000; T.wakeWatch(); clock += 59000; mark = since(); T.wakeWatch();
ok(!loggedSince(mark, /^REARM #/), 'a 59 s late tick is not treated as a wake');

// 10. Periodic check (from #369): a rebuild while awake that leaves the patched copy in memory.
// tick(ms): advance the clock with the 5 s watchdog running all along (no wake gap), then run one tick.
function tick(ms) { clock += ms; sandbox._wdLast = clock - 5000; T.wakeWatch(); }
// The follow-up sweep (case 12) would catch these fresh copies first; this case is about the periodic check.
const followMs = sandbox.FOLLOW_MS; sandbox.FOLLOW_MS = 0; sandbox._followOn = false;
const every = sandbox.SCAN_EVERY_MS;
const copies = () => ranges.map(r => MEM.toString('latin1', r.base.o, r.base.o + REGION)).join('');
// 10a. Only patched copies in memory: the check logs its heartbeat, writes nothing and opens no window.
tick(every); sandbox._scanLogT = 0; let snap = copies(); mark = since(); tick(every);
ok(loggedSince(mark, /^REARM check ok: no unpatched ad code \(check \d+, \d+ ms, every 300\.0 s, periodic re-arms=0\)/),
  'periodic check: heartbeat logged when only patched copies are in memory');
ok(copies() === snap && !sandbox.rearmBusy && sandbox.masterDone && sandbox.bDone, 'periodic check: writes nothing, state untouched');
// 10b. Netflix rebuilds its ad code while awake; the patched copy stays (sentinels intact, no wake gap).
const c6 = newCopy();
tick(5000); mark = since(); tick(every);
ok(loggedSince(mark, /^REARM #5: periodic check: unpatched V3-ADV@0x[0-9a-f]+ \(1\/12\); patched copy intact 7\/7; re-checking V3-ADV\+V3-MASTER\+B/),
  'periodic check: a fresh copy with the patched copy intact opens REARM #5');
drain();
ok(patched(c6) && loggedSince(mark, /^REARM #5: ad kill re-applied/), 'periodic check: the fresh copy is patched');
// 10c. The interval restarts when a window ends.
const c7 = newCopy();
mark = since(); tick(5000); tick(every - 10000);
ok(!loggedSince(mark, /^REARM/) && untouched(c7), 'periodic check: waits a full interval after a window');
// 10d. Periodic re-arms are spaced at least 10 min apart.
mark = since(); tick(10000);
ok(loggedSince(mark, /^REARM check: unpatched V3-ADV@0x[0-9a-f]+; re-arm deferred \(last periodic one/) && untouched(c7) && !sandbox.rearmBusy,
  'periodic check: a second re-arm within 10 min is deferred');
mark = since(); tick(every); drain();
ok(patched(c7) && loggedSince(mark, /^REARM #6: periodic check: unpatched V3-ADV@0x[0-9a-f]+ \(2\/12\)/), 'periodic check: re-armed at the next check');
// 10e. At the cap only the periodic check stops; a wake still re-arms.
sandbox._scanRearms = sandbox.SCAN_REARM_MAX; sandbox._scanRearmT = 0;
const c8 = newCopy();
tick(5000); mark = since(); tick(every);
ok(loggedSince(mark, /^REARM check: unpatched V3-ADV@0x[0-9a-f]+, but the periodic re-arm cap \(12\) is reached; periodic check stopped/)
  && untouched(c8) && sandbox._scanOff, 'periodic check: stops at the re-arm cap');
mark = since(); tick(every);
ok(!loggedSince(mark, /^REARM/), 'periodic check: stays off after the cap');
clock += 3600e3; mark = since(); T.wakeWatch(); drain();
ok(patched(c8) && loggedSince(mark, /^REARM #7: wake: /), 'periodic cap: the wake trigger still re-arms');
// 10f. Amazon ARM32: every 15 min, and every read goes through the kernel reader.
sandbox._scanOff = false; sandbox._scanRearms = 0; sandbox._scanRearmT = 0;
const kc = [];
sandbox.scanMode = 'snapshot';
sandbox.kernelRead = (dst, src, n) => { kc.push(n); if (src.o < 0x1000 || src.o + n > MEM.length) return -1; MEM.copy(MEM, dst.o, src.o, src.o + n); return n; };
const c9 = newCopy();
tick(5000); T.noteSentinels(); mark = since(); tick(every);
ok(!loggedSince(mark, /^REARM/) && untouched(c9), 'Amazon: no periodic check after 5 min');
const directReads = [];
const realRBA = P.prototype.readByteArray;
P.prototype.readByteArray = function (n) { if (this.o !== sandbox._sentBuf.o) directReads.push(this.o); return realRBA.call(this, n); };
const kBefore = kc.length; tick(2 * every); P.prototype.readByteArray = realRBA;
ok(loggedSince(mark, /^REARM #8: periodic check: unpatched V3-ADV@0x[0-9a-f]+ \(1\/12\)/), 'Amazon: the check runs after 15 min and finds the fresh copy');
ok(kc.length > kBefore && kc.slice(kBefore).some(n => n === 90) && directReads.length === 0, 'Amazon: the check reads only through the kernel reader');
drain();
ok(patched(c9), 'Amazon: the fresh copy is patched');
sandbox.kernelRead = null; T.noteSentinels(); sandbox._scanLast = 0; mark = since(); tick(every);
ok(loggedSince(mark, /^REARM check off: no fault-free reader on this device/) && sandbox._scanOff, 'Amazon without a kernel reader: periodic check off');
sandbox.scanMode = saved.mode; sandbox.kernelRead = saved.kr; sandbox._scanOff = false; T.noteSentinels();
// 10g. A slow scan is not mistaken for a wake.
const realScan = sandbox.Memory.scanSync;
sandbox.Memory.scanSync = function (b, n, p) { clock += 30000; return realScan(b, n, p); };
sandbox._scanLast = 0; const slow0 = clock; tick(every);
sandbox.Memory.scanSync = realScan;
const slowMs = clock - slow0 - every;
mark = since(); clock += 5000; T.wakeWatch();
ok(slowMs > 60000 && !loggedSince(mark, /^REARM #\d+: wake/), 'a slow periodic scan (' + slowMs / 1000 + ' s) does not count as a wake gap');
sandbox.FOLLOW_MS = followMs;

// 11. #370 (Dec 10 logs): two copies of the ad code at launch. The launch pass must patch both, watch both, and
// cope with a copy that is incomplete when first seen. Fresh script instance, fresh memory.
{
  MEM.fill(0); brk = 0x1000; ranges = []; timers = []; logs.length = 0; clock = 1765400000000;
  const sb2 = {};
  for (const k of ['console', 'Memory', 'ptr', 'NativePointer', 'Date', 'JSON', 'Math', 'Object', 'String', 'Number',
    'Uint8Array', 'parseInt', 'isNaN', 'NativeFunction', 'Module', 'Process', 'setTimeout']) sb2[k] = sandbox[k];
  vm.createContext(sb2);
  vm.runInContext(fs.readFileSync(SRC, 'latin1') + '\n;this.__t={wakeWatch,apply,noteSentinels};', sb2); sb2._gbDone = true;
  const U = sb2.__t;
  const gb = alloc(4096); MEM.write('nrdp.gibbon', gb + 64, 'latin1');
  ranges.push({ base: new P(gb), size: 4096, file: null });
  const a1 = newCopy(), a2 = newCopy();
  // A third, incomplete copy: the ad-break code is there, getAdMetadata is not (yet).
  const AD_ONLY = AD_CODE.slice(0, AD_CODE.indexOf(' a.prototype.getAdMetadata'));
  const pb = alloc(REGION); MEM.write(AD_ONLY, pb + AT, 'latin1');
  const pr = { base: new P(pb), size: REGION, file: null }; ranges.push(pr);
  const partText = () => MEM.toString('latin1', pb + AT, pb + AT + AD_ONLY.length);
  let m = logs.length; U.apply();
  const lg = re => logs.slice(m).some(x => re.test(x));
  ok(patched(a1) && patched(a2), 'launch: both copies of the ad code patched in the first pass');
  ok(lg(/^V3: another unpatched copy of the ad code @0x[0-9a-f]+, patching it as well/) && lg(/^V3: copy 2 patched @0x[0-9a-f]+ \(2 copies/),
    'launch: the second copy is logged');
  ok(partText() === AD_ONLY && lg(/^V3: another copy of the ad code @0x[0-9a-f]+ is incomplete \(ad-break code without getAdMetadata\); left untouched/),
    'launch: an incomplete copy is left untouched and logged');
  ok(sb2.masterDone && sb2.v3AdvDone && sb2.v3MasterDone, 'launch: ad-kill state stays landed');
  // 15 s check watches both copies.
  clock += 5000; U.wakeWatch(); clock += 5000; U.wakeWatch();
  ok(sb2.sentinels.length === 7, 'sentinels on both copies (3 + 3 V3 sites + B): ' + sb2.sentinels.length);
  // The incomplete copy finishes loading: the next launch sweep patches it.
  const pDone = pb + AT + AD_ONLY.length; MEM.write(AD_CODE.slice(AD_ONLY.length), pDone, 'latin1');
  clock += 20000; m = logs.length; sb2._v3SweepT = 0; U.apply();
  const v3patched = r => { const t = text(r); return t.includes(')?[]:[]   .map(') && t.includes('getAds(a);if(e){') && t.includes('else{if(a)b=[];else '); };
  ok(v3patched(pr) && lg(/^V3: copy 3 patched/), 'launch: the copy is patched once it is complete');
  // Netflix drops copy 1 (the race in the Dec 10 logs): its earlier sentinels change, a REARM window opens,
  // finds nothing unpatched (both other copies are patched) and copy 1 is no longer watched.
  const firstAdv = sb2.v3Copies.find(c => /^V3-ADV/.test(c.lbl) && c.a.o > a1.base.o && c.a.o < a1.base.o + REGION);
  ok(!!firstAdv, 'copy 1 is under watch before it is dropped');
  clock += 5000; U.wakeWatch();   // the watch list is rebuilt for copy 3
  ok(sb2.sentinels.length === 10, 'sentinels on all three copies: ' + sb2.sentinels.length);
  MEM.fill(0x55, a1.base.o + AT, a1.base.o + AT + AD_CODE.length);
  clock += 15000; m = logs.length; U.wakeWatch();
  ok(lg(/^REARM #1: patched V3-ADV#1\+V3-M2#1\+V3-M1#1 no longer in memory/), 'dropping copy 1 is noticed by the 15 s check');
  for (let n = 0; n < 1000 && sb2.rearmBusy; n++) { const i = timers.findIndex(t => t.fn.name === 'rearmPass'); if (i < 0) break;
    const t = timers.splice(i, 1)[0]; clock += t.ms; sb2._wdLast = clock; t.fn(); }
  // Copy 3 completed after B had landed, so its pause-ad code is the one unpatched thing the window finds.
  ok(lg(/^REARM #1: unpatched ad code found and patched after .* \(B\)/), 'the window patches copy 3\'s pause-ad code');
  ok(lg(/^REARM #1: kept the earlier patch for V3 \(no unpatched copy of it found\)/) && sb2.masterDone && sb2.v3AdvDone && sb2.v3MasterDone,
    'no unpatched V3 code anywhere: the earlier V3 state is kept when the window closes');
  ok(lg(/stopped watching V3-ADV#1\+V3-M2#1\+V3-M1#1/), 'copy 1 dropped from the watch list');
  clock += 5000; U.wakeWatch();
  ok(sb2.sentinels.length === 7 && sb2.sentinels.some(x => x.lbl === 'V3-ADV'), 'the main copy is still watched after the window: ' + sb2.sentinels.length);
  ok(patched(a2) && v3patched(pr) && sb2.masterDone, 'the remaining copies stay patched');
}

// 12. #370 Dec 10 initial log: copy 1 patched, dropped and its replacement re-patched by REARM, launch passes
// stop at `apply DONE`, then a further copy appears before the first title (~90 s later). The follow-up sweep
// must patch it well before the 5 min periodic check.
{
  MEM.fill(0); brk = 0x1000; ranges = []; timers = []; logs.length = 0; clock = 1765410000000;
  const sb3 = {};
  for (const k of ['console', 'Memory', 'ptr', 'NativePointer', 'Date', 'JSON', 'Math', 'Object', 'String', 'Number',
    'Uint8Array', 'parseInt', 'isNaN', 'NativeFunction', 'Module', 'Process', 'setTimeout']) sb3[k] = sandbox[k];
  vm.createContext(sb3);
  vm.runInContext(fs.readFileSync(SRC, 'latin1') + '\n;this.__t={wakeWatch,apply};', sb3); sb3._gbDone = true;
  const W = sb3.__t;
  const gb = alloc(4096); MEM.write('nrdp.gibbon', gb + 64, 'latin1'); ranges.push({ base: new P(gb), size: 4096, file: null });
  const d1 = newCopy();
  let m = 0; const lg = re => logs.slice(m).some(x => re.test(x));
  const t0 = clock;
  clock += 32000; W.apply();
  ok(patched(d1) && sb3.v3MasterDone, 'Dec 10 replay: copy 1 patched at launch');
  // Copy 1 is dropped and a replacement built; the 15 s check notices, REARM patches the replacement.
  const wd = ms => { clock += ms; sb3._wdLast = clock - 5000; W.wakeWatch(); };
  wd(5000);
  ok(lg(/^V3 follow-up: checking for a further copy of the ad code every 15\.0 s for 600\.0 s \(ad kill landed\)/), 'follow-up starts when the kill lands');
  MEM.fill(0x55, d1.base.o + AT, d1.base.o + AT + AD_CODE.length);
  const d2 = newCopy();
  m = logs.length; wd(15000);
  ok(lg(/^REARM #1: patched V3-ADV\+V3-M2\+V3-M1\+B no longer in memory/), 'Dec 10 replay: dropped copy 1 opens REARM #1');
  for (let n = 0; n < 1000 && sb3.rearmBusy; n++) { const i = timers.findIndex(t => t.fn.name === 'rearmPass'); if (i < 0) break;
    const t = timers.splice(i, 1)[0]; clock += t.ms; sb3._wdLast = clock; t.fn(); }
  ok(patched(d2) && lg(/^REARM #1: ad kill re-applied/), 'Dec 10 replay: REARM patches the replacement');
  // Launch passes stop. ~90 s later, before the first title, Netflix builds copy 3; copy 2 stays intact.
  sb3.tries = 0; timers = []; W.apply();
  wd(30000);
  const d3 = newCopy(); const born = clock;
  m = logs.length;
  const v3ok = r => { const t = text(r); return t.includes(')?[]:[]   .map(') && t.includes('getAds(a);if(e){') && t.includes('else{if(a)b=[];else '); };
  for (let i = 0; i < 4 && !v3ok(d3); i++) wd(5000);
  ok(v3ok(d3) && clock - born <= 20000, 'Dec 10 replay: the further copy is patched within ' + (clock - born) / 1000 + ' s, not at the 5 min check');
  ok(lg(/^V3 follow-up: another unpatched copy of the ad code @0x[0-9a-f]+, patching it as well/) && !lg(/^REARM #2/), 'patched in place: logged, no REARM window');
  ok(patched(d2) && sb3.masterDone && sb3.v3MasterDone, 'copy 2 untouched and the kill state kept');
  wd(5000); wd(5000);
  ok(sb3.sentinels.some(x => x.lbl === 'V3-ADV') && sb3.sentinels.some(x => /^V3-ADV#/.test(x.lbl)), 'both live copies are watched');
  // With nothing new, follow-up checks write nothing; they stop FOLLOW_MS after the last start.
  const snap = MEM.toString('latin1'); m = logs.length;
  for (let i = 0; i < 6; i++) wd(15000);
  ok(MEM.toString('latin1') === snap, 'follow-up checks with nothing new write nothing');
  m = logs.length; wd(sb3._followUntil - clock + 1);
  ok(lg(/^V3 follow-up: done \(\d+ checks, 1 further copy patched\)/) && !sb3._followOn, 'follow-up stops after its window and logs a summary');
  ok(clock - t0 < 15 * 60e3, 'replay stayed inside the first 15 min');
}

// #376: on Amazon ARM32 the V3 follow-up stays off; it logs once and never scans.
{
  const mode = sandbox.scanMode;
  sandbox.scanMode = 'snapshot'; sandbox._followOn = false; sandbox._followUntil = 0; sandbox._followSkipLogged = false;
  let m = since();
  sandbox.followStart('ad kill landed'); sandbox.followStart('after REARM #9');
  ok(logs.slice(m).filter(x => /^V3 follow-up: off on Amazon ARM32 \(#376/.test(x)).length === 1 && !sandbox._followOn && sandbox._followUntil > 0,
    'Amazon: follow-up off, logged once, watchdog will not ask again');
  ok(sandbox.followCheck(clock + 60000) === false, 'Amazon: no follow-up check runs');
  sandbox.scanMode = mode;
}

// #414: a device that never suspends (Fire TV Cube in standby) shows no wake gap. Netflix leaving and
// re-taking the top for 10+ min runs one read-only check instead; only unpatched code opens a window.
{
  let top = '/top-app';
  sandbox.readProc = p => (p === '/proc/self/cpuset' ? top : null);
  sandbox._fg = null; sandbox._fgOff = false;
  const scanOff = sandbox._scanOff; sandbox._scanOff = true;   // keep the periodic check out of this case
  const tick = ms => { clock += ms; sandbox._wdLast = clock - 5000; T.wakeWatch(); };   // the timer kept running
  for (let n = 0; n < 50 && sandbox.rearmBusy; n++) { clock += 200000; sandbox._wdLast = clock; sandbox.rearmPass(); }   // close any open window
  let m = since(); tick(5000);
  ok(loggedSince(m, /^FG trigger armed \(cpuset\): Netflix is the top app/), 'FG: armed from /proc/self/cpuset');
  top = '/background'; tick(5000);
  top = '/top-app'; m = since(); tick(60000);
  ok(loggedSince(m, /^FG: Netflix back on top after 60\.0 s/) && !loggedSince(m, /^REARM #\d+: foreground/), 'FG: back after 60 s only logs');
  top = '/background'; tick(5000);
  for (let n = 0; n < 50 && sandbox.rearmBusy; n++) { clock += 200000; sandbox._wdLast = clock; sandbox.rearmPass(); }
  top = '/top-app'; m = since(); tick(3 * 3600e3);
  ok(loggedSince(m, /^FG check ok: no unpatched ad code after \d+\.0 s away/) && !sandbox.rearmBusy && !loggedSince(m, /^REARM #/),
    'FG: back after 3 h, nothing rebuilt: one read-only check, no REARM window');
  const cf = newCopy();
  top = '/background'; tick(5000);
  top = '/top-app'; m = since(); tick(3 * 3600e3);
  ok(loggedSince(m, /^REARM #\d+: foreground: unpatched V3-ADV@0x[0-9a-f]+ after 10800\.0 s away \(#414\)/) && sandbox.rearmBusy,
    'FG: back after 3 h with a rebuilt copy and no wake gap: the check opens a REARM window');
  drain();
  ok(patched(cf), 'FG: the window patches the copy built while away');
  sandbox.readProc = () => null; sandbox._scanOff = scanOff;
}

// #414: Netflix's second pause-ad route (the fetched pause page) can load after PATCH B landed. The two routes have a
// flag each; the missing one is looked for at a few fixed times and patched in place, without a REARM window.
{
  const PAGE = 'return o.abrupt("return",{page:r.pinotPlaymodePausePageV2,requestTs:i});';
  const PAGE_OK = 'return o.abrupt("return",{page:null                      ,requestTs:i});';
  // A fresh process on the same script. Every scan is counted by what it searches for.
  const start = amazon => {
    const mem = ranges; ranges = []; timers = [];
    const scans = { page: 0 };
    const sb = Object.assign({}, sandbox, { Memory: Object.assign({}, Memory, { scanSync(b, n, p) { if (b.o === ranges[0].base.o && p.startsWith(PAGE_HEX)) scans.page++; return Memory.scanSync(b, n, p); } }) });
    for (const k of Object.keys(sb)) if (!BASE.has(k)) delete sb[k];
    vm.createContext(sb);
    vm.runInContext(fs.readFileSync(SRC, 'latin1') + '\n;this.__t={wakeWatch,patchV3,patchB,jsRanges,rwRanges};', sb);
    timers = [];
    const c = newCopy();
    sb.__t.patchV3(sb.__t.jsRanges()); sb.__t.patchB(sb.__t.rwRanges());
    // The log-once line and the scanner choice come from the first scan; set Amazon mode after it.
    if (amazon) { sb.scanMode = 'snapshot'; sb.kernelRead = (d, a, n) => { MEM.copy(MEM, d.o, a.o, a.o + n); return n; }; sb.safeScanSync = (b, n, p) => sb.Memory.scanSync(b, n, p); }
    sb.readProc = () => sb.top || '/top-app';
    scans.page = 0;
    const page = { load() { const a = alloc(REGION); MEM.write(PAGE, a + AT, 'latin1'); ranges.push({ base: new P(a), size: REGION, file: null });
      this.text = () => MEM.toString('latin1', a + AT, a + AT + PAGE.length); this.addr = a; } };
    const run = s => { for (let i = 0; i < s; i += 5) { clock += 5000; sb.__t.wakeWatch(); while (sb.rearmBusy) { const t = take('rearmPass'); if (!t) break; clock += t.ms; sb._wdLast = clock; t.fn(); } } };
    return { sb, c, page, scans, run, done() { ranges = mem; } };
  };
  // a. Loads 25 s after the kill: the 40 s look patches it, in place.
  let m = since(), x = start(false);
  ok(x.sb.bDone && !x.sb.bpDone, 'late pause page: only the displayAd route lands at launch');
  x.run(25); x.page.load(); x.run(25);
  ok(x.page.text() === PAGE_OK && x.sb.bpDone, 'late pause page: patched within 25 s of loading');
  ok(!loggedSince(m, /^REARM #/) && x.sb.masterDone && x.sb.bDone && patched(x.c), 'late pause page: no REARM window, the other edits untouched');
  ok(x.sb.sentinels.some(y => y.lbl === 'B-PAGE') && x.sb.sentinels.some(y => y.lbl === 'B'), 'late pause page: both routes are watched');
  const after = x.scans.page; x.run(200);
  ok(x.scans.page === after, 'late pause page: the retry stops once both routes are in');
  // b. The patched page copy is dropped and rebuilt with everything else: the window covers both routes.
  m = since(); const c2b = newCopy(); x.page.load(); new P(x.sb.bpSite.o).writeByteArray([...Buffer.from('X'.repeat(26))]);
  x.run(20);
  ok(loggedSince(m, /^REARM #1: patched B-PAGE no longer in memory.*re-checking V3-ADV\+V3-MASTER\+B\+B-PAGE/) && x.page.text() === PAGE_OK && patched(c2b), 'a dropped page copy opens a window that patches both routes again');
  x.done();
  // c. Never loads: a fixed number of looks, then one line saying so.
  m = since(); x = start(false); x.run(290);
  ok(x.scans.page === 8 && loggedSince(m, /^pause retry: no B-PAGE code found/), 'no page code: 8 looks in 4 min, then it stops (' + x.scans.page + ')');
  x.done();
  // d. Amazon ARM32 (#376): two looks before the first periodic check.
  m = since(); x = start(true); x.run(290);
  ok(x.scans.page === 2 && loggedSince(m, /^pause retry: B-PAGE not found yet, looking again 30, 90 s from now/), 'Amazon: only 2 looks in the first 5 min (' + x.scans.page + ')');
  // e. ...and code that loads after those is patched by the periodic check, still without a window.
  x.page.load(); x.run(900);
  ok(x.page.text() === PAGE_OK && loggedSince(m, /^REARM check: B-PAGE code showed up/) && !loggedSince(m, /^REARM #/), 'Amazon: later page code is patched by the periodic check, no REARM window');
  x.done();
  // f. First seen when Netflix returns to the top after a standby.
  m = since(); x = start(true); x.run(300); x.sb.top = '/background'; x.run(700); x.page.load(); x.sb.top = '/top-app'; x.run(5);
  ok(x.page.text() === PAGE_OK && loggedSince(m, /^FG check: B-PAGE code showed up/) && !loggedSince(m, /^REARM #/), 'page code first seen on return to the top is patched there');
  x.done();
  // g. A window for the other edits leaves a never-seen route to one look when it ends, and remembers the result.
  m = since(); x = start(true); x.run(100); x.page.load(); clock += 3600e3; x.run(5);
  ok(loggedSince(m, /^REARM #1: wake:.*re-checking V3-ADV\+V3-MASTER\+B for/) && loggedSince(m, /^after REARM #1: B-PAGE code showed up/)
    && x.page.text() === PAGE_OK && x.sb.bpDone && x.sb.bDone && x.sb.masterDone, 'page code first seen during a window is patched when it closes, and the state is kept');
  x.done();
  // h. willster78's 2026-12-27 launch on 1.73.1 (Fire TV Cube, 13.0.1): only B-PAGE lands at launch, then Netflix drops
  // that script and builds one that holds both routes. V3 is never found again, so the window stays open 30 min. Both
  // routes must be patched in the pass that finds the new copy; 1.73.1 left B until the window closed.
  const DISP = 'z=function(e){var f=null==e?void 0:e.displayAd;return f};', DISP_OK = 'z=function(e){var f=null==e?void 0:void 0     ;return f};';
  const V3_ONLY = AD_CODE.slice(0, AD_CODE.indexOf(' z=function'));
  // step(s): 1 s ticks with the watchdog every 5 s and the window's passes on their own timers, so both really overlap.
  const step = (y, s) => { for (let i = 0; i < s; i++) { clock += 1000; y.n = (y.n || 0) + 1; if (y.n % 5 === 0) y.sb.__t.wakeWatch();
    for (const t of timers.filter(t => t.fn.name === 'rearmPass')) { if (t.due === undefined) t.due = clock + t.ms; if (clock >= t.due) { timers.splice(timers.indexOf(t), 1); t.fn(); } } } };
  const pageFirst = amazon => {   // a process where B-PAGE has landed and B has not been seen
    const y = start(amazon), at = y.c.base.o + AT;
    MEM.fill(0, at, at + REGION - AT); MEM.write(V3_ONLY, at, 'latin1'); MEM.write(PAGE, at + 20000, 'latin1');
    y.sb.setAdState(y.sb.AD_CLEAR); y.sb.__t.patchV3(y.sb.__t.jsRanges()); y.sb.__t.patchB(y.sb.__t.rwRanges());
    y.drop = () => MEM.fill(0x55, at + 20000, at + 20000 + PAGE.length);
    y.build = parts => { const a = alloc(REGION); for (const [o, t] of parts) MEM.write(t, a + o, 'latin1'); ranges.push({ base: new P(a), size: REGION, file: null });
      return { has: t => MEM.toString('latin1', a, a + REGION).includes(t) }; };
    return y; };
  for (const amazon of [true, false]) {
    const w = amazon ? 'Amazon: ' : '';
    x = pageFirst(amazon);
    ok(x.sb.masterDone && x.sb.bpDone && !x.sb.bDone, w + 'page-first launch: only B-PAGE lands');
    m = since(); step(x, 10); x.drop(); const both = x.build([[8192, DISP], [8192 + 0x3e25, PAGE]]); step(x, 20);
    ok(loggedSince(m, /^REARM #1: patched B-PAGE no longer in memory/) && both.has(PAGE_OK) && both.has(DISP_OK) && x.sb.rearmBusy,
      w + 'a rebuilt copy with both routes: both are patched while the window is still open');
    ok(loggedSince(m, /^REARM #1: B code showed up/) && x.sb.bDone && x.sb.bpDone, w + 'the window logs the route it had not seen before');
    step(x, 1900);
    ok(!x.sb.rearmBusy && x.sb.bDone && x.sb.bpDone && x.sb.masterDone && x.sb.sentinels.some(y => y.lbl === 'B') && x.sb.sentinels.some(y => y.lbl === 'B-PAGE'),
      w + 'after the window both routes are still marked patched and watched');
    x.done();
  }
  // i. The other route loads only after the window has patched the rebuilt copy: the fixed looks go on during the window.
  m = since(); x = pageFirst(true); step(x, 10); x.drop(); x.build([[8192, PAGE]]); step(x, 40);
  ok(x.sb.rearmBusy && !x.sb.bDone && loggedSince(m, /^pause retry: B not found yet/), 'late B during a window: not there yet at the first look');
  { const late = x.build([[8192, DISP]]); step(x, 60);
    ok(late.has(DISP_OK) && x.sb.bDone && x.sb.rearmBusy && loggedSince(m, /^pause retry: B code showed up/), 'late B during a window: the 90 s look patches it, window still open'); }
  x.done();
  // j. A route found during a window that finds nothing else must not stretch it from 3 to 30 min, nor be forgotten when
  // the window puts the old state back.
  m = since(); x = pageFirst(true); step(x, 10); x.sb.rearm('test'); step(x, 5);
  { const late = x.build([[8192, DISP]]); step(x, 90);
    ok(late.has(DISP_OK) && x.sb.rearmBusy && !x.sb.rearmFound, 'a never-seen route found mid-window does not count as a find of the window'); step(x, 120); }
  ok(!x.sb.rearmBusy && loggedSince(m, /^REARM #1: no unpatched ad code in 180\.0 s/) && x.sb.bDone && x.sb.bpDone && x.sb.masterDone && x.sb.sentinels.some(y => y.lbl === 'B'),
    'the window closes after 3 min and the new route is remembered');
  x.done();
  // k. The other route never loads: the cost stays at one look when the window patches, the two fixed ones, and one at its end.
  { const lookB = [...Buffer.from('.displayAd')].map(b => b.toString(16)).join(' '); let n = 0;
    x = pageFirst(true); const ss = x.sb.Memory.scanSync; x.sb.Memory.scanSync = (b, l, q) => { if (b.o === ranges[0].base.o && q.includes(lookB)) n++; return ss(b, l, q); };
    step(x, 10); x.drop(); x.build([[8192, PAGE]]); step(x, 2000);
    ok(!x.sb.rearmBusy && n === 4, 'Amazon, B never loads: 4 looks in 33 min (window, 30 s, 90 s, window end): ' + n); x.done(); }
}

console.log(fail ? ('\n' + fail + ' FAILED') : '\nALL PASS');
process.exit(fail ? 1 : 0);
