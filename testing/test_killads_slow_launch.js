'use strict';
// Host test for killads.js on a slow TV (#414, Philips/TPV): how soon the pre-roll edit lands after Netflix's ad
// code appears, when one scan of memory takes seconds. Runs the real script in a vm sandbox with fake memory; every scan moves the fake clock forward.
// No device, APK or Frida needed: node testing/test_killads_slow_launch.js
// CI also runs SCAN=3500 WILD=4591 LOAD=94957: the ad code loads during the wildcard search, just after V3's own look.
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
let timers = [], seq = 0;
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
    findModuleByName(n) { return n === 'libgibbon.so' ? { name: n, path: '', base: new P(0x1000), size: 0 } : null; }
  },
  setTimeout(fn, ms) { timers.push({ fn, at: clock + (ms || 0), n: seq++ }); return 0; }
};



// Local names as in 13.0.1-25028 (`if(t)`, `p.map`): the legacy exact anchors must not match this code.
const V3 = 'T.adverts=__assign(__assign({},T.manifest.adverts),{adBreaks:null===(o=T.manifest.adverts.adBreaks)?void 0:'
  + 'p.map(function(e,t){var n=u.normalize(e.locationMs);return n})});'
  + ' e.prototype.getAdMetadata=function(e){var i,r,t=this.mediaEventsManager.getAds(e);if(t){var o=1;i=t.map(f)}'
  + 'else{if(!e.adverts||!e.adverts.adBreaks.length)return;i=e.adverts.adBreaks.map(g)}i=this.adBreakHydrator.enrichAds(i);return i};';
const PAUSE = ' z=function(e){var f=null==e?void 0:e.displayAd;return f};return o.abrupt("return",{page:r.pinotPlaymodePausePageV2,requestTs:i});';
const REG = 65536, area = alloc(REG);
MEM.write('nrdp.gibbon', area + 100, 'latin1');
ranges = [{ base: new P(area), size: REG, file: null }];
const load = (off, text) => MEM.write(text, area + off, 'latin1');

// One full scan costs SCAN ms, a wildcard scan WILD ms. Code that appears during a scan is seen by the next one.
const SCAN = Number(process.env.SCAN || 9000), WILD = Number(process.env.WILD || 11000), LOAD = Number(process.env.LOAD || 40000);
const EARLY = Math.min(SCAN, 4500), T0 = clock, real = Memory.scanSync;
let loaded = false, scans = 0;
const sec = () => (clock - T0) / 1000;
function arrive() { if (!loaded && clock - T0 >= LOAD) { loaded = true; load(4096, V3); load(30000, PAUSE); } }
Memory.scanSync = (b, n, p) => {
  arrive();
  if (n < REG) return real(b, n, p);          // a small local look, not a memory scan
  scans++; const out = real(b, n, p);
  clock += p.includes('??') ? WILD : (clock - T0 < 18000 ? EARLY : SCAN);   // little is mapped at first
  return out;
};
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(SRC, 'latin1') + '\n;this.__t=()=>({masterDone,bDone,bpDone});', sandbox);
let kill = null, pause = null;
while (sec() < 400 && (kill === null || pause === null)) {
  timers.sort((a, b) => a.at - b.at || a.n - b.n);
  const t = timers.shift(); if (!t) break;
  clock = Math.max(clock, t.at); arrive(); t.fn();
  const s = sandbox.__t(), when = re => { const l = logs.find(x => re.test(x)); return l ? Number(/t\+([0-9.]+)s/.exec(l)[1]) : sec(); };
  if (kill === null && s.masterDone) kill = when(/^PATCH V3-MASTER/);
  // Either pause route can land first. Report when both were ready.
  if (pause === null && s.bDone && s.bpDone) {
    pause = Math.max(when(/^PATCH B:/), when(/^PATCH B-PAGE:/));
  }
}
const lag = kill === null ? Infinity : kill - LOAD / 1000;
console.log(`scan ${SCAN / 1000} s, ad code loaded t+${LOAD / 1000} s: pre-roll edit t+${kill} s (${lag.toFixed(1)} s later), pause edits t+${pause} s, ${scans} scans`);
// Worst case: the code appears just after a look, one legacy step (two or three scans) runs, then V3's own scan.
const limit = Number(process.env.LIMIT || (4 * Math.max(SCAN, WILD) / 1000 + 3));
// Subtraction in seconds can put a result exactly on the limit just over it.
// Compare integer milliseconds at the precision available from the clock.
const withinLimit = kill !== null && Math.round(kill * 1000) - LOAD <= Math.round(limit * 1000);
if (!withinLimit || pause === null) { console.log(`FAIL: limit ${limit} s after load`); process.exit(1); }
console.log('OK');
