'use strict';
// Runs the ad edits of killads.js through REAL V8 (#376). The script edits sample Netflix code in fake memory; the
// result then replaces the source of a function that V8 has already compiled and run, V8 drops the bytecode, and the
// function is called again. An edit that lets V8 remove an inner function aborts here with the error forumaster caught:
//   Check failed: closure_feedback_cell_array()->length() == feedback_metadata()->create_closure_slot_count()
// Needs gcc and Node 22+ (no Netflix code, device or Frida): node testing/test_killads_v8_recompile.js [killads.js]
const fs = require('fs');
const vm = require('vm');
const path = require('path');
const os = require('os');
const cp = require('child_process');

// ---- child: [original, edited] in, results of three rounds out ----
if (process.argv[2] === '--child') {
  const [addon, file, when] = process.argv.slice(3), [orig, edited] = JSON.parse(fs.readFileSync(file, 'utf8'));
  require('v8').setFlagsFromString('--stress-flush-code'); require('v8').setFlagsFromString('--flush-bytecode');
  const x = require(addon), src = x.make(Buffer.from(orig, 'latin1'));
  if (typeof src !== 'string') { console.log('NOEXT'); process.exit(3); }
  const o = vm.runInThisContext(src); let events = null;
  o.mediaEventsManager = { getAds() { return events; } }; o.adBreakHydrator = { enrichAds(l) { return l.map(y => y); } };
  const man = { adverts: { adBreaks: [{ locationMs: 0 }] } }, T = { manifest: man };
  const n = r => r === undefined ? 'undefined' : r.length;
  const run = () => { events = [1, 2]; const a = n(o.getAdMetadata(man)); events = null; const b = n(o.getAdMetadata(man));
    const e = n(o.getAdMetadata({})); return [a, b, e, o.norm(T, man.adverts.adBreaks).adBreaks.length].join(); };
  const out = []; if (when === 'ran') out.push(run());
  x.edit(Buffer.from(edited, 'latin1'));
  for (let i = 0; i < 8; i++) global.gc();
  out.push(run()); for (let i = 0; i < 8; i++) global.gc(); out.push(run());
  console.log('OUT ' + out.join(' | ')); process.exit(0);
}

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

// ---- sample code: today's shape (V3), with the variable list written in several ways, and the older shape ----
const PAD = '/*' + ' '.repeat(700) + '*/';
const norm = m => 'norm:function(T,p){var o;return Object.assign({},T.manifest.adverts,{adBreaks:null===(o=T.manifest.adverts.adBreaks)?void 0:'
  + m + '.map(function(e,t){var n=u.normalize(e.locationMs);return n})})}';
// branch/other: what follows `if(t){` and `else`. The live 13.0.1-25028 code declares only t before the condition (#212)
// and the rest inside the first branch; the exact names there are not on record, so several spellings are covered.
const v3 = (head, branch) => `(function(){var u={normalize:function(x){return x}};${PAD}return {${norm('p')},getAdMetadata:function(e){${head}`
  + `t=this.mediaEventsManager.getAds(e);if(t){${branch || 'var a=1;i=t.map(function(x){return {id:x,n:a}})'}}`
  + 'else{if(!e.adverts||!e.adverts.adBreaks.length)return;i=e.adverts.adBreaks.map(function(b){return {id:b}})}'
  + `return i=this.adBreakHydrator.enrichAds(i)}}${PAD}})()`;
const old = `(function(){var ea={normalize:function(x){return x}};${PAD}return {norm:function(T,ba){return {adBreaks:null==T?void 0:ba.map(function(a,b){var c=ea.normalize(a.locationMs);return c})}},`
  + 'getAdMetadata:function(a){var b,c,d=this.mediaEventsManager.getAds(a);if(d){var e=1;b=d.map(function(x){return {id:x,n:e}})} else return;b=this.adBreakHydrator.enrichAds(b);return b}}'
  + `${PAD}})()`;
const LIVE = v3('var ', 'var r=1,i=t.map(function(x){return {id:x,n:r}})');
const CASES = [
  ['live shape: only t before the condition', LIVE, 'r'],
  ['live shape, accumulator declared first', v3('var ', 'var i,r=1;i=t.map(function(x){return {id:x,n:r}})'), 'i'],
  ['accumulator declared before the condition', v3('var i,r=this,'), 'a'],
  ['inner name is taken, use the empty i', v3('var i,a=this,'), 'i'],
  ['inner name is a parameter', v3('var i,s=1,', 'var e=e,b=1;i=t.map(function(x){return {id:x,n:b}})'), 'i'],
  ['separate var statements', v3('var i,a=[1,2];a.pop();var r=this,'), 'i'],
  ['line breaks in the list', v3('var a=this,\n  i;\nvar '), 'i'],
  ['i already assigned, s is empty', v3('var i=null,a=2,s,'), 's'],
  ['name only looks empty in a call', v3('var i=[].concat(1,i,2),a=2,s,'), 's'],
  ['older code (exact anchors)', old, 'e'],
];

const REGION = 65536, AT = 4096;
function edit(code) {   // what the real script turns this code into
  MEM.fill(0); brk = 0x1000; ranges = []; logs.length = 0;
  const sb = Object.assign({}, sandbox); vm.createContext(sb);
  vm.runInContext(fs.readFileSync(SRC, 'latin1') + '\n;this.__t={patchV3,patchADV,patchADVw,patchMASTER,patchMASTERw,jsRanges,rwRanges,ok:()=>masterDone};', sb);
  const base = alloc(REGION); MEM.write(code, base + AT, 'latin1'); ranges.push({ base: new P(base), size: REGION, file: null });
  sb.__t.patchV3(sb.__t.jsRanges());
  const rs = sb.__t.rwRanges(); if (!sb.__t.ok()) { sb.__t.patchADV(rs); sb.__t.patchADVw(rs); sb.__t.patchMASTER(rs); sb.__t.patchMASTERw(rs); }
  const again = MEM.toString('latin1', base + AT, base + AT + code.length);
  return { text: again, done: sb.__t.ok(), logs: logs.slice() };
}

const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'v8re-')), addon = path.join(tmp, 'extstr.node');
cp.execFileSync('gcc', ['-shared', '-fPIC', '-O1', '-o', addon, path.join(__dirname, 'v8_recompile/extstr.c')]);
function v8(orig, edited, when) {
  const f = path.join(tmp, 'case.json'); fs.writeFileSync(f, JSON.stringify([orig, edited]));
  const r = cp.spawnSync(process.execPath, ['--expose-gc', __filename, '--child', addon, f, when], { encoding: 'utf8' });
  const c = /Check failed: ([^\n]*)/.exec(r.stdout + r.stderr), o = /OUT (.*)/.exec(r.stdout);
  return c ? 'ABORT ' + c[1].slice(0, 60) : o ? o[1] : 'ERR ' + (r.stdout + r.stderr).slice(0, 200); }

console.log('V8 ' + process.versions.v8);
for (const [name, code, want] of CASES) {
  const e = edit(code), last = r => r.split(' | ').pop();
  const cond = (/getAds\([ae]\);if\((.)\)/.exec(e.text) || [])[1];
  ok(e.done && e.text.length === code.length && cond === want, name + ': edited, if(' + cond + ')');
  const plain = v8(code, code, 'ran'); ok(/^2,1,/.test(last(plain)) || /^2,undefined,/.test(last(plain)), name + ': unedited code still has its ads (' + last(plain) + ')');
  for (const when of ['ran', 'fresh']) { const r = v8(code, e.text, when);
    ok(/^0,0,0,0$/.test(last(r)), name + (when === 'ran' ? ': had run before the edit' : ': first run after the edit') + ', recompiled: ' + r); }
}
// No empty local to be found: keep removing the ads, and say so.
const none = edit(v3('var i=null,a=this,')); ok(none.done && /if\(0\)\{var a/.test(none.text) && none.logs.some(l => /no empty local/.test(l)) && none.logs.some(l => /^M1 shape: .*getAds\(e\);if\( >>> t\)\{var a/.test(l)), 'nothing provable: falls back to if(0) and logs the code it saw');
// The rig can fail: the constant conditions of v1.73.2 and older abort.
const bad = edit(CASES[0][1]).text.replace('if(r){var r', 'if(0){var r').replace('{if(e)i=[]', '{if(1)i=[]');
ok(/^ABORT function->closure_feedback_cell_array/.test(v8(CASES[0][1], bad, 'ran')), 'control: constant conditions abort in V8');
fs.rmSync(tmp, { recursive: true });
console.log(fail ? fail + ' FAILED' : 'ALL PASS'); process.exit(fail ? 1 : 0);
