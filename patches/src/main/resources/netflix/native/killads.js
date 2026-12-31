'use strict';
// Netflix ad-kill (self-contained, single-shot per copy of the ad code) + read-only monitor.
//  (REARM) #370/#369: the same edits are re-applied when Netflix rebuilds its ad code inside a
//          long-lived process (resume after the TV slept, or a periodic check finds a fresh copy);
//          see the REARM section. Every copy of the ad code found is patched, not just the first, and
//          every patched copy is watched (#370, Dec 10 logs); see the (V3 copies) section. For 10 min after
//          the kill lands, and after each REARM window, a follow-up sweep catches copies built later.
//  (A)   manifest pre/mid-roll (legacy model): AdsState hydration -> empty metadata.ads=[]
//  (ADV) dynamic ad-insertion master kill: empty adverts.adBreaks at its single manifest source
//  (DAI) dynamic ad-insertion belt: applyDaiPrefetch returns content unchanged when ads present
//  (MASTER) 13.0.1+ re-anchor: getAdMetadata -> empty ad-break list (if(0)+else b=[]); crash-free
//  (B)   pause overlay: z() saga -> force f=e.displayAd to void 0 -> no ad opportunity; and the newer DEPP
//        saga -> the pause page it fetched reads as null -> Netflix's own no-page exit
//  (FP/GAID) privacy opt-ins (default OFF); (HH/MHU) household-prompt opt-in (default OFF)
//  MONITOR (read-only): KILLMARK(__adkill)/rawRealPods = legacy manifest ad kills; rawDisplayAd =
//  server pause ad delivered; BOOKMARK = distinct resume positions seen (resume/bookmark intact).
// Engine compat (#317): Module.findGlobalExportByName only exists on frida 17+. The opt-in
// "legacy engine" patch swaps in gadget 16.2.1 (for TVs whose 32-bit linker crashes under
// 17.x), where the same lookup is Module.findExportByName(null, name). No-op on the default engine.
if (typeof Module.findGlobalExportByName !== 'function') {
  Module.findGlobalExportByName = function(n){ return Module.findExportByName(null, n); };
}
var logw = new NativeFunction(Module.findGlobalExportByName('__android_log_write'),
  'int', ['int', 'pointer', 'pointer']);
var TAG = Memory.allocUtf8String('KILL');
function L(m){ logw(6, TAG, Memory.allocUtf8String(m)); }
function pat(s){ return s.split('').map(function(c){return ('0'+c.charCodeAt(0).toString(16)).slice(-2);}).join(' '); }
var KT0=Date.now();
function since(){ return ' t+'+((Date.now()-KT0)/1000).toFixed(1)+'s'; }   // time since killads.js started (~"killads ready")
function bytesOf(s){ var b=[]; for (var i=0;i<s.length;i++) b.push(s.charCodeAt(i)); return b; }

// SNAPSHOT CORE BEGIN
// Search only an owned copy. Kernel read failures are ordinary return values,
// never native faults inside Frida's signal-based exception recovery (#317).
function createSnapshotScanner(io){
  var block=io.blockSize, maxPattern=io.maxPattern;
  var scratchSize=block+maxPattern-1, scratch=io.allocate(scratchSize);
  var scratchEnd=scratch.add(scratchSize);
  function searchPart(base,size,pattern,patternSize,hits){
    var offset=0;
    while(offset<size){
      var current=base.add(offset), step=Math.min(block,size-offset);
      var wanted=Math.min(step+patternSize-1,size-offset), copied=0;
      while(copied<wanted){
        var n=io.read(scratch.add(copied),current.add(copied),wanted-copied);
        if(n<=0){
          var pageLeft=io.pageSize-(current.add(copied).toInt32()&(io.pageSize-1));
          if(wanted-copied>pageLeft)n=io.read(scratch.add(copied),current.add(copied),pageLeft);
          if(n<=0)break;
        }
        if(n%1!==0 || n>wanted-copied) throw new Error('invalid kernel read count');
        copied+=n;
      }
      if(copied>=patternSize){
        var found=io.scan(scratch,copied,pattern);
        for(var i=0;i<found.length;i++){
          var relative=found[i].address.sub(scratch).toInt32();
          if(relative>=0 && relative<step && relative+found[i].size<=copied)
            hits.push({address:current.add(relative),size:found[i].size});
        }
      }
      if(copied>=step) offset+=step;
      else if(copied>0) offset+=copied;
      else offset+=io.pageSize-(current.toInt32()&(io.pageSize-1));
    }
  }
  return function(base,size,pattern){
    if(typeof pattern!=='string' || !pattern.trim()) throw new Error('empty scan pattern');
    var patternSize=pattern.split(':')[0].trim().split(/\s+/).length;
    if(patternSize>maxPattern) throw new Error('scan pattern exceeds scratch capacity');
    if(size<=0) return [];
    if(size%1!==0 || !isFinite(size)) throw new Error('invalid scan size');
    var end=base.add(size), hits=[];
    if(end.compare(base)<0)throw new Error('scan range wraps the address space');
    // A region reported by Frida can contain our own buffer: exclude it rather
    // than discovering patterns left in it by an earlier search.
    if(base.compare(scratchEnd)<0 && end.compare(scratch)>0){
      if(base.compare(scratch)<0) searchPart(base,parseInt(scratch.sub(base).toString()),pattern,patternSize,hits);
      if(end.compare(scratchEnd)>0) searchPart(scratchEnd,parseInt(end.sub(scratchEnd).toString()),pattern,patternSize,hits);
    } else searchPart(base,size,pattern,patternSize,hits);
    return hits;
  };
}
// Initialize once, on first use. If the kernel reader can't be set up on this device,
// report it once and use the fallback (the direct scanner) from then on: a probe failure
// must not switch ad removal off on a device where direct scanning works.
function createLazySnapshotScanner(initialize,report,fallback){
  var scanner=null;
  return function(base,size,pattern){
    if(scanner===null){
      try{scanner=initialize();}
      catch(e){report('snapshot-scan: unavailable ('+e+'); falling back to direct scan');scanner=fallback;}
    }
    return scanner(base,size,pattern);
  };
}
// Only Amazon Fire OS on 32-bit ARM gets the kernel-copy scanner (#317, #340). It copies every
// scanned byte (~3.5-4.4 GB per launch on the Sticks), and on devices that don't crash, scan speed
// decides whether the ad kill lands before Netflix fetches its ad list. Everything else keeps the
// direct scanner exactly as before. (The onn 4K Plus is also ARM32, hence the manufacturer check.)
function wantSnapshotScan(arch,manufacturer){
  return arch==='arm' && typeof manufacturer==='string' && manufacturer.trim().toLowerCase()==='amazon';
}
// SNAPSHOT CORE END

// Kernel-mediated reads work on the legacy 16.2.1 engine, which has no
// NativePointer.readVolatile(). An invalid source returns -1, not SIGSEGV.
function createKernelReader(){
  var ps=Process.pointerSize, local=Memory.alloc(ps*2), remote=Memory.alloc(ps*2);
  function lengthAt(p,n){ if(ps===8)p.writeU64(n); else p.writeU32(n); }
  function number(n){ return typeof n==='number'?n:n.toNumber(); }
  var vmAddress=Module.findGlobalExportByName('process_vm_readv');
  var probe=Memory.alloc(16), copy=Memory.alloc(16);
  probe.writeByteArray([17,34,51,68,85,102,119,136,17,34,51,68,85,102,119,136]);
  if(vmAddress){
    var readVm=new NativeFunction(vmAddress,'long',['int','pointer','ulong','pointer','ulong','ulong']);
    var vmRead=function(dst,src,size){
      local.writePointer(dst); lengthAt(local.add(ps),size);
      remote.writePointer(src); lengthAt(remote.add(ps),size);
      return number(readVm(Process.id,local,1,remote,1,0));
    };
    if(vmRead(copy,probe,16)===16 && vmRead(copy,ptr(1),16)<0){
      L('snapshot-scan: backend=process_vm_readv; valid and invalid reads checked');
      return vmRead;
    }
  }
  // Do not fall back to /proc/self/mem: it can bypass page protection and
  // expose inaccessible memory to the existing live patch consumers.
  throw new Error('process_vm_readv unavailable or failed its checks');
}
var snapshotScratch=null;
// The kernel reader behind the snapshot scanner, kept for REARM's small fault-free reads of patched sites.
// scanMode: 'direct' or 'snapshot' once the scanner has been chosen ('' until the first scan).
var kernelRead=null, scanMode='';
function isSnapshotScratch(address,size){
  return snapshotScratch!==null && address.compare(snapshotScratch.base.add(snapshotScratch.size))<0 && address.add(size).compare(snapshotScratch.base)>0;
}
function createFridaSnapshotScanner(){
  var read=createKernelReader(), calls=0, bytes=0, started=Date.now();
  kernelRead=read;
  var scan=createSnapshotScanner({
    blockSize:256*1024,maxPattern:4096,pageSize:Process.pageSize,
    pageMask:ptr(Process.pageSize-1).not(),allocate:function(n){var buffer=Memory.alloc(n);snapshotScratch={base:buffer,size:n};return buffer;},
    read:function(dst,src,size){var n=read(dst,src,size); if(n>0)bytes+=n; return n;},
    scan:function(base,size,pattern){return Memory.scanSync(base,size,pattern);}
  });
  return function(base,size,pattern){
    var hits=scan(base,size,pattern); calls++;
    if(calls===1 || calls%1000===0)L('snapshot-scan: calls='+calls+' copied='+Math.round(bytes/1048576)+' MiB elapsed='+(Date.now()-started)+' ms');
    return hits;
  };
}

function sysprop(name){
  try{
    var f=Module.findGlobalExportByName('__system_property_get'); if(!f) return '';
    var get=new NativeFunction(f,'int',['pointer','pointer']), buf=Memory.alloc(92); // PROP_VALUE_MAX
    get(Memory.allocUtf8String(name),buf); return buf.readUtf8String()||'';
  }catch(e){ return ''; }
}
function directScan(base,size,patStr){ return Memory.scanSync(base,size,patStr); }
function pickScanner(){
  var arch=Process.arch, maker=(arch==='arm')?sysprop('ro.product.manufacturer'):'';
  if(!wantSnapshotScan(arch,maker)){
    scanMode='direct';
    L('snapshot-scan: off (arch='+arch+(maker?' manufacturer='+maker:'')+'); direct scan');
    return directScan;
  }
  scanMode='snapshot';
  L('snapshot-scan: on (Amazon '+arch+')');
  return createFridaSnapshotScanner();
}
var snapshotSearch=createLazySnapshotScanner(pickScanner,L,directScan);
function safeScanSync(base,size,patStr){
  return snapshotSearch(base,size,patStr);
}

// ---------- async scan scheduler (2026-10, household path only) ----------
// CREDIT: async-scan scheduling engine contributed by phly95 (github.com/phly95/netflix_test_space),
// a fork of this repo — see issue #237. WHY: Memory.scanSync holds Frida's single JS lock for the whole
// scan (~2.4s per full-heap pattern on the TV). The household sweep is 20+ anchors of back-to-back
// scanSync, so one pass froze the JS thread ~39s on-device (phly95 killlog3) — which is exactly why the
// household flip lands late and loses its race (the "wait 60s / force-stop" workaround, issue #237).
// Memory.scan (async) runs on a worker thread and only calls back per match: phly95's host test (frida 17)
// measured JS-thread worst gap 21ms vs 672ms for scanSync, same pass time.
// SCOPE: this engine drives ONLY the household scanners (fastHH / fastCLCS / MHU), which run only when
// HH_ENABLED. The ad-kill stays on its verified sync anchors (apply/fastMASTER) and is merely *deferred*
// (adkDefer) while a household scan is pending, so default ad-only builds are behaviour-identical.
//  - aScanAll(): async scan of every (big enough) range, at most AS_MAX scans in flight.
//  - adkDefer(): the full ad-kill passes step aside until the household edits land, for at most 60 s, so the
//    household flip is not starved by their multi-second scans. adkFirst() lands the ad kill itself meanwhile.
var _fcT0 = Date.now();
var AS_MAX=2, AS_MIN_RANGE=32768, _asRun=0, _asRunP=[0,0,0,0], _asQ=[[],[],[],[]];
function hhBusy(){ return _asRun+_asQ[0].length+_asQ[1].length+_asQ[2].length+_asQ[3].length>0; }
// Household has LANDED once the operative gates are flipped (dispatcher + route-2 + the render 'w' gate).
// After that the household loop only keeps a light async watch for fresh (re-evaluated) module copies, so
// the ad-kill no longer needs to defer — otherwise the persistent re-sweep would starve it for the whole
// session (phly95's "ad-kill barely ran" in household builds).
// The 60 s limit is absolute (2026-12-25, 13.2.3-27285, onn 4K Plus). It used to continue while hhBusy(), but
// route 2 and the 'w' gate only load at playback and the household loops scan all the time, so it never ended:
// the ad kill landed 359 s after launch, 6 s after the first ad had started.
function hhLanded(){ return clcsDone && frDone && hhDone; }
function adkDefer(){ return HH_ENABLED && !hhLanded() && (Date.now()-_fcT0)<60000; }
function aScanPick(){
  if(_asQ[1].length) return 1;
  if(_asQ[3].length) return 3;
  if(_asQ[0].length) return 0;
  if(_asQ[2].length) return 2;
  return -1;
}
function aScanPump(){ while(_asRun<AS_MAX){ var p=aScanPick(); if(p<0) return; var job=_asQ[p].shift(); _asRun++; _asRunP[p]++; job(p); } }
function aScanRange(r,patStr,onMatch,done,prio){
  var pq=(prio===true?3:(prio==null||prio===false?1:prio));
  _asQ[pq].push(function(p){ var fin=false;
    function end(){ if(fin) return; fin=true; _asRun--; _asRunP[p]--; try{ done(); }catch(e){ L('aScan done ERR '+e); } aScanPump(); }
    try{ Memory.scan(r.base,r.size,patStr,{ onMatch:function(a,sz){ if(isSnapshotScratch(a,sz))return; try{ onMatch(a,sz); }catch(e){ L('aScan match ERR '+e); } }, onError:function(){ end(); }, onComplete:end }); }
    catch(e){ end(); } });
  aScanPump(); }
// Biggest ranges first: JS source strings are multi-MB allocations, so a first hit comes earlier.
function aScanAll(rs,patStr,onMatch,done,prio){ var list=[];
  for(var i=0;i<rs.length;i++) if(rs[i].size>=AS_MIN_RANGE&&rs[i].size<=128*1024*1024) list.push(rs[i]);
  list.sort(function(x,y){ return y.size-x.size; });
  var left=list.length; if(!left){ done(); return; }
  for(var k=0;k<list.length;k++) aScanRange(list[k],patStr,onMatch,function(){ if(--left===0) done(); },prio); }

// ---------- STABILITY / SCAN BUDGET (stability build) ----------
// Why: every patch below finds its anchor by scanning ALL writable memory (Memory.scanSync). The
// original loops never stopped when an optional anchor (pause-ad B, drifted legacy A/A2/ADV/DAI) was
// absent, and the read-only monitor re-scanned the whole heap 4x every 3 s for ~28+ min. On a
// 32-bit armeabi-v7a TV process that keeps the JS thread at ~100% and touches every mapped page for
// the whole viewing session (memory pressure / races with buffers being unmapped -> sudden kill).
// This build keeps the SAME anchors and the SAME one-shot byte edits, but:
//   1. never scans device-backed mappings (/dev/ion, /dev/mali*, dma-buf ...) — rwRanges();
//   2. runs the diagnostic monitor only if OBSERVE_ENABLED (default OFF);
//   3. backs off adaptively after the ad-kill lands (duty cycle <= ~25%) and stops after a bounded time;
//   4. bounds fastMASTER by wall-clock (~60 s) instead of a pass count that could last hours.
var OBSERVE_ENABLED=false;               // true only to debug with adb logcat -s KILL
var T0=Date.now();
var FAST_POLL_MS=2000, FAST_WINDOW_MS=180000;   // race-win cadence, first 3 min only
var SLOW_POLL_MS=10000;                  // base cadence afterwards
var POST_KILL_MAX_MS=30*60*1000;         // keep hunting optional leftovers (B/FP/GAID/HH) 30 min after the kill
var NEVER_KILLED_MAX_MS=2*60*60*1000;    // original ~2 h ceiling when no ad-kill anchor ever matched
function scannable(r){
  var f=r.file; if(!f||!f.path) return true;          // anonymous memory (malloc/mmap) = where the JS source lives
  var p=f.path;
  // ART's Java-heap reservations (#376). On Android 9 (Fire OS 7) ART maps its spaces from ashmem
  // ("/dev/ashmem/dalvik-main space", "...large object space", ...): hundreds of MB reserved, mostly
  // never touched. Reading an untouched ashmem page allocates a real page (shmem fault), unlike
  // untouched anonymous memory, which reads as the shared zero page. So every scan pass committed
  // the whole Java heap reservation: on an AFTKA the clone went 168 -> 688 MB during one 87 s scan,
  // free memory went negative and the process aborted. Netflix's JS (the only thing patched) lives
  // in V8's anonymous heap, never in ART's Java heap, so skipping these loses no anchor.
  if(p.indexOf('/dev/ashmem/dalvik-')===0) return false;
  if(p.indexOf('/dev/zero')===0||p.indexOf('/dev/ashmem')===0||p.indexOf('/memfd:')===0) return true;
  if(p.indexOf('/dev/')===0||p.indexOf('/sys/')===0||p.indexOf('/proc/')===0||p.indexOf('anon_inode:')===0) return false;
  return true;                                        // private file-backed data stays scannable
}
function rwRanges(){ var all=Process.enumerateRanges('rw-'),out=[]; for(var i=0;i<all.length;i++){ if(scannable(all[i])) out.push(all[i]); } return out; }

// ---------- (A) manifest patch — legacy metadata.ads[] pod model ----------
// Kept for anyone still served the old model. Newer appboots deliver dynamic ads (see ADV/DAI);
// on those this anchor simply isn't present and patchA no-ops harmlessly.
var A_OLD='var f=e.value;f.syncAdStates();f.state.isHydrated&&"viewable"!==f.metadata.source&&f.applyHydration(f.state.hydrationSequenceId)';
var A_NEW='var f=e.value;f.metadata&&(f.metadata.ads.length&&(f.__adkill=f.metadata.ads.length),f.metadata.ads=[]);f.syncAdStates();/*...*/';
var aDone=false;
function patchA(rs){ if(aDone)return; if(A_NEW.length!==A_OLD.length){L('A length mismatch — ABORT');aDone=true;return;}
  var p=pat(A_OLD);
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{var h=safeScanSync(r.base,r.size,p);for(var j=0;j<h.length;j++){Memory.protect(h[j].address,A_NEW.length,'rw-');h[j].address.writeByteArray(bytesOf(A_NEW));aDone=true;L('PATCH A: prepareAdBreakStates @'+h[j].address);}}catch(e){}}
}
// ---------- (ADV) empty adverts.adBreaks at its single source — the master ad kill ----------
// Netflix migrated clone ads to DYNAMIC server-side insertion — ad videos stitched as separate
// "playgraph" viewables (type:"ad", s0:ad-0-x -> padend -> content). ALL ad-break stitchers
// (applyDaiPrefetch, mergeReplacedAds, enrichAds, the VOD StatefulAdBreak map) read ONE upstream
// source: the manifest->adverts normaliser builds
//   T.adverts=__assign(__assign({},T.manifest.adverts),{adBreaks:(null===(ba=T.manifest.adverts.
//     adBreaks)||void 0===ba ? void 0 : ba.map(function(a,b){var c=ea.normalize(a.location...)})) })
// Change `ba.map` -> `[].map` (2 bytes, length-preserving): when ads ARE present this yields an
// EMPTY array, so every downstream `.adverts.adBreaks.length` is 0 and the ad-break orchestrator
// hits its `else return` (no StatefulAdBreaks built, enrichers get nothing) — one edit closes all
// ad paths at the source. The no-ads branch (ternary `void 0`) is untouched -> no crash on ad-free
// content. On-device verified (v13.0.1): pre-roll + mid-roll gone across movies, no crash.
var ADV_ANCHOR=':ba.map(function(a,b){var c=ea.normalize';  // unique source site
var ADV_OFF=1, ADV_EXP='ba';
var advDone=false;
function patchADV(rs){ if(advDone)return; var p=pat(ADV_ANCHOR);
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{var h=safeScanSync(r.base,r.size,p);for(var j=0;j<h.length;j++){var t=h[j].address.add(ADV_OFF);var cur=null;try{cur=t.readCString(2);}catch(e){}if(cur!==ADV_EXP)continue;Memory.protect(t,2,'rw-');t.writeByteArray([0x5b,0x5d]);advDone=true;L('PATCH ADV: adverts.adBreaks source ba.map->[].map (empty all ad breaks) @'+t);}}catch(e){}}
}
// ---------- (ADVw) wildcard-tolerant ADV fallback (2026-09-13, experimental — #166) ----------
// The adverts.adBreaks normaliser re-minified alongside getAdMetadata, so the exact ADV anchor
// (:ba.map(...ea.normalize) scan-misses. Closing this matters: getAdMetadata's NEW middle branch
// `else if(a.adverts&&a.adverts.adBreaks.length)b=a.adverts.adBreaks.map(...)` rebuilds ad breaks
// from adverts.adBreaks when M1 forces if(0) — emptying adverts.adBreaks at the normaliser makes
// that guard false so the branch is skipped (-> else b=[]). Re-anchor by the STABLE tokens
// (.map(function( ... .normalize) and wildcard the churny map-source var. Only the ORIGINAL
// `<2char>.map->[].map` shape is safe to write length-preservingly; any other layout -> dump, no write.
var advwDone=false, advDumped=false;
function patchADVw(rs){ if(advDone||advwDone)return;
  // Anchor on the ad-normaliser's DISTINCTIVE callback shape: <var>.map(function(a,b){var
  // The adverts.adBreaks normaliser is `la.map(function(a,b){var c=ma.normalize(a.locationMs),
  // e=(0,v.getAdBreakDuration)(a.ads)...` — arity (a,b). The earlier false positive was the
  // normalizedPrograms getter `.map(function(c){return a.toNormalizedProgram(c)` — arity (c), and it
  // only matched because the old disambiguator keyed on ".normalize" (also in toNormalizedProgram).
  // Fix (2026-09-14, from adam8833's #166 dumps): anchor on `.map(function(a,b){var ` (excludes the
  // (c) getter) AND require a `locationMs`/`getAdBreakDuration` token in the window (ad-break-only).
  // <var> = the 2 bytes immediately before `.map`.
  var mp=pat('.map(function(a,b){var ');
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{var h=safeScanSync(r.base,r.size,mp);
      for(var j=0;j<h.length;j++){ var mAddr=h[j].address, vAddr=mAddr.sub(2); // 2-char var before .map
        var v0=-1,v1=-1;try{v0=vAddr.readU8();v1=vAddr.add(1).readU8();}catch(e){continue;}
        if(!isAlpha(v0)||!isAlpha(v1))continue;
        // stability: the 2 bytes must be a WHOLE identifier starting a fresh expression (':' '(' ',' '=' ...).
        // Preceded by a letter/'.'/']' (e.g. `adverts.adBreaks.map`) overwriting them yields `x[].map` /
        // `x.[].map` = SyntaxError the next time V8 (re)compiles that function (bytecode flush) -> late crash.
        var pb=-1;try{pb=vAddr.sub(1).readU8();}catch(e){continue;}
        if(':(,=?;{&|![+ \n'.indexOf(String.fromCharCode(pb))<0)continue;
        var fwd=null;try{fwd=mAddr.readCString(180);}catch(e){}
        if(fwd==null||(fwd.indexOf('locationMs')<0&&fwd.indexOf('getAdBreakDuration')<0))continue;
        Memory.protect(vAddr,2,'rw-');vAddr.writeByteArray([0x5b,0x5d]);advwDone=true;
        L('PATCH ADVw: adverts.adBreaks source "'+String.fromCharCode(v0)+String.fromCharCode(v1)+'".map->[].map (empty all ad breaks, rename-tolerant) @'+vAddr);
        return;
      }
    }catch(e){}}
  // not found -> dump the normaliser region once (anchored on the ad-only locationMs) for re-anchor.
  if(!advDumped){ var mk='locationMs',mkp=pat(mk),hit=0;
    for(var i2=0;i2<rs.length&&hit<2;i2++){var r2=rs[i2];if(r2.size>128*1024*1024)continue;
      try{var h2=safeScanSync(r2.base,r2.size,mkp);for(var j2=0;j2<h2.length&&hit<2;j2++){var a2=h2[j2].address,ctx=null;try{ctx=a2.sub(180).readCString(260);}catch(e){}if(ctx==null||ctx.indexOf('.map(function')<0)continue;hit++;advDumped=true;L('ADVw DUMP@'+a2+' ctx='+JSON.stringify(ctx));}}catch(e){}}
  }
}
// ---------- (DAI) dynamic ad-insertion bypass — belt-and-suspenders alongside ADV ----------
//   a.prototype.applyDaiPrefetch=function(a,b){ b=this.getDaiPrefetcher(b);
//     var e=(b==null)?void 0:b.getAds();
//     return e&&0!==e.size ? a.map(function(a){...map break->ad if adBreakTriggerId in e...}) : a }
// `a` = the content breaks; the map INSERTS the prefetched DAI ads. Flipping the guard
// `0!==e.size` -> `0===e.size` (one byte, `!`->`=`) makes it return `a` UNCHANGED whenever ads
// ARE present -> no DAI ads stitched. Length-preserving, verify-before-write.
var DAI_ANCHOR='return e&&0!==e.size?a.map';   // '!' at index 11 (return e&&0[!]==e.size...)
var DAI_OFF=11, DAI_EXP='!';
var daiDone=false;
function patchDAI(rs){ if(daiDone)return; var p=pat(DAI_ANCHOR);
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{var h=safeScanSync(r.base,r.size,p);for(var j=0;j<h.length;j++){var t=h[j].address.add(DAI_OFF);var cur=null;try{cur=t.readCString(1);}catch(e){}if(cur!==DAI_EXP)continue;Memory.protect(t,1,'rw-');t.writeByteArray([0x3d]);daiDone=true;L('PATCH DAI: applyDaiPrefetch 0!==->0=== (bypass DAI ad stitch) @'+t);}}catch(e){}}
}
// ---------- (A2) legacy metadata.ads presentation gate (2026-08-14 re-anchor) ----------
// Netflix moved the legacy pre/mid-roll off the compiled-away prepareAdBreakStates hydration
// reducer (which killed patch-A's source anchor -> A=false) but the ad DATA still lands in each
// StatefulAdBreak's `metadata.ads`. The single source-resident gate that turns that data into
// PRESENTABLE ad objects is `_syncAdsLength` (the `ads` getter delegates to it):
//   {..e=this._statefulAdBreak;e.syncAdStates();
//    var f=null!==(b=null===(a=e.metadata.ads)||void 0===a?void 0:a.length)&&void 0!==b?b:0;
//    this._ads.length=f;for(a=0;a<f;a++)(c=this._ads)[a]||(c[a]=new n.AseAd(e,a,this.config));..}
// Flipping the read `e.metadata.ads` -> `e.metadata.axs` (nonexistent prop) makes a=undefined ->
// f=0 -> _ads emptied -> zero AseAd objects instantiated for EVERY break, whatever manifest path
// populated metadata.ads. Length-preserving (3 bytes), verify-before-write. Covers the leaky
// legacy titles that bypass adverts.adBreaks (ADV) entirely.
var A2_ANCHOR='e.metadata.ads)||void 0===a?void 0:a.length)&&void 0!==b?b:0;this._ads.length';
var A2_OFF=11, A2_EXP='ads';   // 'ads' at index 11 of the anchor (e.metadata.[ads])
var a2Done=false;
function patchA2(rs){ if(a2Done)return; var p=pat(A2_ANCHOR);
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{var h=safeScanSync(r.base,r.size,p);for(var j=0;j<h.length;j++){var t=h[j].address.add(A2_OFF);var cur=null;try{cur=t.readCString(3);}catch(e){}if(cur!==A2_EXP)continue;Memory.protect(t,3,'rw-');t.writeByteArray([0x61,0x78,0x73]);a2Done=true;L('PATCH A2: _syncAdsLength metadata.ads->axs (empty legacy ad pods) @'+t);}}catch(e){}}
}
// ---------- (MASTER) getAdMetadata source kill — 13.0.1+ re-anchor (2026-08-24, STABLE v2) ----------
// On 13.0.1 build 25028 the ad path was REFACTORED: A2/ADV/DAI source strings drifted (their
// patchers scan-miss and no-op). ALL ad breaks now flow through ONE builder:
//   a.prototype.getAdMetadata=function(a){ var b,c,d=this.mediaEventsManager.getAds(a);
//     if(d){ var e=...; b=d.map(function(a){return new r.StatefulAdBreak(a,...)}) } else return;
//     b=this.adBreakHydrator.enrichAds(b); b=this.adErrorHandler.enrichAds(a,b);
//     b=this.enrichAdsWithEmbeddedExtension(a,...); return ...b... }
// v1 (SHIPPED-CRASH, reverted): flipped only if(d)->if(0), which hits `else return;` -> returns
// UNDEFINED even for ad-titles while getAds() still returned real ads -> app-state inconsistency
// -> CRASH on Back/teardown. Fix: return a VALID EMPTY ARRAY, never undefined. TWO length-preserving
// edits, both verify-before-write:
//   M1: if(d) -> if(0)         (skip building real StatefulAdBreaks)
//   M2: else return; -> else b=[]  ;   (b becomes []; every enrichAds() is array.map over [] -> [];
//       enrichAdsWithEmbeddedExtension iterates [] -> attaches nothing -> function returns valid [])
// Source-dumped + both bodies confirmed 2026-08-24 (experimental/netflix-native-adstrip/REANCHOR_13.0.1.md).
// Supersedes drifted A2/ADV/DAI on 13.0.1+; older anchors kept (scan-miss here, cover pre-refactor).
// NEVER write a constant condition (2026-12-29, #376). if(0){..} and if(1)x=[];else .. let V8 drop the dead code AND the
// inner functions in it. V8 throws away the bytecode of functions it hasn't run for a while and recompiles them from
// source. If getAdMetadata first ran BEFORE our edit (a home-screen preview is enough), the recompiled one has fewer
// inner functions than the function object remembers, and V8 aborts the process on purpose:
//   Check failed: closure_feedback_cell_array()->length() == feedback_metadata()->create_closure_slot_count()
// Caught by forumaster on AFTKA; reproduced in V8 12.4, 12.9 and 13.6 (testing/v8_recompile/). So the edits test a
// variable instead: M2 tests the function's own argument (always an object there, .adverts is read from it) and M1 a
// local that is declared but still empty at that point. V8 can't fold either, so no inner function disappears.
// emptyLocal() finds the second one. First choice: the variable declared right after the condition, `if(t){var r=...`.
// `var` belongs to the whole function, so r exists at the condition and is still undefined, as long as nothing before
// the condition mentions r. That is the shape of the live 13.0.1-25028 code, which declares nothing else up front
// (`var t=...getAds(e);if(t){var ...`): looking only there made the first version fall back (edilsoncharneski-prog,
// #414, 2026-12-30). Second choice: a bare, unassigned `var x` before getAds(. null = nothing proven.
function hoistedLocal(m1addr){
  var a=rd(m1addr,12), m=a&&/^[A-Za-z_$]\)\{var ([A-Za-z_$])[=,;]/.exec(a); if(!m) return null;
  var h=null; for(var back=600;back>=60&&!h;back-=60) h=rd(m1addr.sub(back),back);
  if(!h) return null;
  var g=h.lastIndexOf('getAds('), f=h.lastIndexOf('function',g); if(g<0||f<0) return null;
  var v=m[1]==='$'?'\\$':m[1];                       // from the parameter list to the condition: v must not occur
  return new RegExp('(^|[^.A-Za-z0-9_$])'+v+'(?![A-Za-z0-9_$])').test(h.slice(f+8))?null:m[1]; }
function emptyLocal(m1addr,prefer){
  var u=hoistedLocal(m1addr); if(u) return u;
  var h=null; for(var back=600;back>=60&&!h;back-=60) h=rd(m1addr.sub(back),back);
  if(!h) return null;
  var g=h.lastIndexOf('getAds('), f=h.lastIndexOf('function(',g); if(g<0||f<0) return null;
  h=h.slice(h.indexOf('{',f)+1,g);
  if(h.indexOf('function')>=0) return null;
  var bare=[], re=/(?:^|[;{}\s])var\s+/g, m;
  while((m=re.exec(h))){ var depth=0, item='', i=m.index+m[0].length;
    for(;i<=h.length;i++){ var c=h.charAt(i);
      if(!depth&&(c===','||c===';'||c==='')){ item=item.trim(); if(c!==''&&/^[A-Za-z_$]$/.test(item)) bare.push(item); item=''; if(c!==',') break; continue; }
      if('([{'.indexOf(c)>=0) depth++; else if(')]}'.indexOf(c)>=0) depth--;
      item+=c; } }
  bare=bare.filter(function(v){ var q=v==='$'?'\\$':v; return !new RegExp('(^|[^.A-Za-z0-9_$])'+q+'\\s*(=(?!=)|\\+\\+|--|[-+*/|&^]=)').test(h); });
  return bare.indexOf(prefer)>=0?prefer:(bare[0]||null); }
// The byte for M1. Falls back to the old constant when nothing could be proven: the ads still go, the abort risk stays.
var _deadLogged=false;
function deadCond(m1addr,prefer){ var v=emptyLocal(m1addr,prefer); if(v) return v;
  if(!_deadLogged){ _deadLogged=true; L('M1: no empty local found, using if(0); Netflix may close later if this function already ran (#376)');
    var b=null; for(var k=200;k>=40&&!b;k-=40) b=rd(m1addr.sub(k),k); var t=rd(m1addr,320); L('M1 shape: '+JSON.stringify((b||'?')+' >>> '+(t||'?'))); }
  return '0'; }
// Our own finished edit also looks like getAds(x);if(y){var: MASTERw must not take it for an unpatched one.
function m1Shape(m1addr){ var c=null; for(var n=2000;n>=250&&!c;n-=250) c=rd(m1addr,n);
  if(!c) return 'unknown';
  if(/^[^]{0,1900}?\{if\([A-Za-z_$]\)[A-Za-z_$]=\[\];else {8}/.test(c)) return 'edited';
  // Reuse the same local text. A nearby V3 shape only affects scheduling.
  var at=c.indexOf('.adverts.adBreaks.length)return;'), old=c.indexOf('else return;');
  if(at<14 || (old>=0 && old<at)) return 'other';
  return V3_M2_RE.test(c.slice(at-14)) ? 'v3' : 'other';
}
var M1_ANCHOR='getAds(a);if(d){var e=', M1_OFF=13, M1_EXP='d';         // the 'd' inside if(d)
var M2_ANCHOR='else return;b=this.adBreakHydrator', M2_OLD='else return;', M2_NEW='else b=[]  ;'; // 12->12
var m1Done=false, m2Done=false, masterDone=false;
function patchMASTER(rs){ if(masterDone)return;
  if(!m1Done){ var p1=pat(M1_ANCHOR);
    for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
      try{var h=safeScanSync(r.base,r.size,p1);for(var j=0;j<h.length;j++){var t=h[j].address.add(M1_OFF);var cur=null;try{cur=t.readCString(1);}catch(e){}if(cur!==M1_EXP)continue;var dc=deadCond(t,'b');Memory.protect(t,1,'rw-');t.writeU8(dc.charCodeAt(0));m1Done=true;L('PATCH M1: getAdMetadata if(d)->if('+dc+') @'+t);}}catch(e){}}
  }
  if(!m2Done){ var p2=pat(M2_ANCHOR);
    for(var i2=0;i2<rs.length;i2++){var r2=rs[i2];if(r2.size>128*1024*1024)continue;
      try{var h2=safeScanSync(r2.base,r2.size,p2);for(var j2=0;j2<h2.length;j2++){var t2=h2[j2].address;var cur2=null;try{cur2=t2.readCString(M2_OLD.length);}catch(e){}if(cur2!==M2_OLD)continue;Memory.protect(t2,M2_NEW.length,'rw-');t2.writeByteArray(bytesOf(M2_NEW));m2Done=true;L('PATCH M2: getAdMetadata else return;->else b=[] (valid empty, no crash) @'+t2);}}catch(e){}}
  }
  if(m1Done&&m2Done){ masterDone=true; L('PATCH MASTER: getAdMetadata neutralised (empty ad-break list) — stable v2'+since()); }
}
// Tight early MASTER scanner — win the FIRST-TITLE race. getAdMetadata builds ALL breaks (pre+mid)
// for a title in ONE call at playback start; the 2s apply() poll can land AFTER that call on a fast
// start, so the first title keeps its ads. This 120ms loop lands MASTER within ~120ms of the source
// materialising (~+25s), before the first getAdMetadata runs. Write-once (masterDone guard) — stops
// as soon as both edits land. Mirrors fastHH.
var _fastMn=0;
function fastMASTER(){ if(masterDone)return; if(gbWait()){ setTimeout(fastMASTER,50); return; } if(hhYield()||adkDefer()){ setTimeout(fastMASTER,HH_ENABLED?1000:250); return; } _fastMn++;
  try{ if(!(v3AdvDone&&v3MasterDone)) patchV3(jsRanges()); }catch(e){}   // #212 re-minify re-anchor (big-region aware), runs first
  try{ if(!masterDone){ var _rm=rwRanges(); patchMASTER(_rm); if(!masterDone) patchMASTERw(_rm); } }catch(e){}
  if(masterDone){ L('fastMASTER: applied by pass '+_fastMn+(v3MasterDone?' (V3)':(mwDone?' (wildcard fallback)':''))); return; }
  if(_fastMn<500&&(Date.now()-T0)<60000) setTimeout(fastMASTER, HH_ENABLED?2000:120);   // ~60s of tight scanning (wall-clock bound: a pass takes seconds on a TV)
}
// adkFirst (household builds only): land the V3 ad kill as soon as the gate dispatcher is patched (hhYield, max
// 30 s) instead of after the whole household sweep. V3 is one or two selective scans (~2 s), not the ~20 of a
// full pass, so the household loops keep running. The pause patch (B, one scan) follows in its own turn: it has to
// be in place before the first pause, and its code may only load with playback, so it is retried every 5 s.
// After 60 s fastMASTER/apply take over whatever is left.
var _afB=0;
function adkFirst(){ if(!HH_ENABLED||(masterDone&&pauseLanded())||!adkDefer()) return;
  if(!hhYield()){
    if(!masterDone){ try{ patchV3(jsRanges()); }catch(e){}
      if(masterDone) L('adkFirst: ad kill landed ahead of the household sweep'+since()); }
    else { _afB++; try{ patchB(rwRanges()); }catch(e){}
      if(pauseLanded()){ L('adkFirst: pause patch landed on try '+_afB+since()); return; } } }
  setTimeout(adkFirst, !masterDone?1500:(_afB?5000:300)); }
// ---------- (MASTERw) wildcard-tolerant MASTER fallback (2026-09-13, experimental — issue #166) --
// Most Netflix "server-side" ad drift is just a re-minify that RENAMES single-char locals, which
// makes the exact-string MASTER anchors scan-miss and the kill silently no-op (#166: KILLMARK=0
// while rawRealPods>0). This fallback re-matches getAdMetadata by its STABLE API tokens (getAds /
// adBreakHydrator) and WILDCARDS the churny locals, so a pure rename no longer breaks us. Additive:
// only runs when the exact patchMASTER missed (masterDone=false), so builds where the exact anchors
// still hit are unchanged. Reads the REAL accumulator var before writing (never hardcodes 'b') to
// avoid the v1 wrong-var crash. Length-preserving, verify-before-write.
function isAlpha(cc){ return (cc>=97&&cc<=122)||(cc>=65&&cc<=90); }   // a-z A-Z (minified local)
var mwDone=false, mwDumped=false;
// ATOMIC: locate BOTH the M1 (if-guard) and M2 (else-return) edit sites BEFORE writing EITHER, so we
// can never leave M1 flipped without M2 (that is the v1 `if(0)...else return;`->undefined crash).
// If M1 is found but M2 is not, we write NOTHING (getAdMetadata stays intact = crash-safe; A2/DAI
// still provide ad coverage) and dump the region after M1 ONCE so M2 can be re-anchored precisely.
function patchMASTERw(rs){ if(masterDone||mwDone)return;
  // --- locate M1: getAds( <arg> );if( <cond> ){var  -> the <cond> byte (offset 13) ---
  var p1=pat('getAds(')+' ?? '+pat(');if(')+' ?? '+pat('){var '), m1off=13;
  var m1addr=null,m1cc=-1,shape='unknown';
  for(var i=0;i<rs.length&&!m1addr;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{
      var h=safeScanSync(r.base,r.size,p1);
      for(var j=0;j<h.length;j++){
        var t=h[j].address.add(m1off), cc=-1;
        try{ cc=t.readU8(); }catch(e){}
        if(!isAlpha(cc)) continue;
        shape=m1Shape(t);
        if(shape==='edited') continue;
        m1addr=t; m1cc=cc; break;
      }
    }catch(e){}
  }
  if(!m1addr)return;   // getAdMetadata body not resident yet — try again next pass
  // M1-ONLY recovery (2026-09-27, #212 build 25028): if the EXACT patchMASTER already landed M2
  // (else return;->else b=[]) but its M1 missed because this build renamed the getAds local
  // (if(d)->if(c) etc.), the else already yields a VALID [] — so flipping M1 alone is crash-safe
  // (no v1 undefined). The atomic M2 search below would MISS here anyway (exact M2 consumed the
  // 'else return;' string -> the 25028 'MASTERw M2-MISS' with rawRealPods leaking from the still-live
  // if(<cond>) first branch). Flip M1 and finish.
  if(m2Done){
    var dc=deadCond(m1addr,'b'), db=dc.charCodeAt(0);
    Memory.protect(m1addr,1,'rw-'); m1addr.writeU8(db);
    var vb=-1; try{vb=m1addr.readU8();}catch(e){}   // read-back: confirm the flip actually took
    mwDone=true; masterDone=true;
    L('PATCH MASTERw: getAdMetadata if('+String.fromCharCode(m1cc)+')->if('+dc+') @'+m1addr+' (M1-only; exact M2 already landed else b=[]) verify='+(vb===db?'OK':'FAIL(byte='+vb+')')+' — rename-drift recovered, v2.1'+since());
    return;
  }
  // A launch wildcard hit with a nearby V3 body can belong to the new player.
  // Before two expensive legacy passes, give V3 one retry per process.
  // Without it those searches took up to 49 s longer than v1.74.1 in simulated slow launches (#414).
  // On a miss, locate the legacy candidate again to avoid a stale match.
  var now=Date.now();
  if(shape==='v3' && !_launchV3Retry && !rearmBusy && !m1Done && !v3AdvDone &&
      now-T0<FAST_WINDOW_MS && now-_v3last>=V3_PEEK_MS){
    _launchV3Retry=true;
    v3Peek();
    if(!masterDone) patchMASTERw(rwRanges());  // guard set above, at most one re-entry
    return;
  }
  // --- locate M2: else return; [gap] <acc> =this.adBreakHydrator ---
  // The accumulator sits just before '=this.adBreakHydrator'. Older builds had NO gap
  // (else return;b=this...); the 2026-09 build inserted a newline (else return;\nb=this...). Try
  // gap sizes 1 and 2 so both layouts match; <acc> is the alpha byte right before '=this.'.
  // Overwrite the 12-byte 'else return;' with 'else <acc>=[]  ;' so the else path yields a VALID
  // empty array (never undefined) that flows through the enrich chain -> returns [] (no v1 crash).
  var m2addr=null,m2vc=-1;
  var gaps=[1,2];
  for(var gi=0;gi<gaps.length&&!m2addr;gi++){ var gap=gaps[gi];
    var p2=pat('else return;'); for(var gg=0;gg<gap;gg++) p2+=' ??'; p2+=' '+pat('=this.adBreakHydrator');
    var accOff=12+gap-1;   // the <acc> byte = last wildcard, immediately before '=this.'
    for(var i2=0;i2<rs.length&&!m2addr;i2++){var r2=rs[i2];if(r2.size>128*1024*1024)continue;
      try{var h2=safeScanSync(r2.base,r2.size,p2);for(var j2=0;j2<h2.length;j2++){var vc=-1;try{vc=h2[j2].address.add(accOff).readU8();}catch(e){}if(!isAlpha(vc))continue;m2addr=h2[j2].address;m2vc=vc;break;}}catch(e){}}
  }
  if(m2addr){
    var vch=String.fromCharCode(m2vc), neu='else '+vch+'=[]  ;';
    if(neu.length===12){
      var dw=deadCond(m1addr,vch);
      Memory.protect(m1addr,1,'rw-');m1addr.writeU8(dw.charCodeAt(0));
      Memory.protect(m2addr,12,'rw-');m2addr.writeByteArray(bytesOf(neu));
      mwDone=true;masterDone=true;
      L('PATCH MASTERw: getAdMetadata if('+String.fromCharCode(m1cc)+')->if('+dw+') @'+m1addr+' + else return;->else '+vch+'=[] @'+m2addr+' (atomic, rename-tolerant) — string-drift recovered'+since());
    }
    return;
  }
  // M1 found, M2 not -> CRASH-SAFE: write nothing; dump the region after M1 once for re-anchor.
  if(!mwDumped){ mwDumped=true; var ctx=null; try{ctx=m1addr.sub(24).readCString(700);}catch(e){}
    L('MASTERw M2-MISS (no write, crash-safe) dump@'+m1addr+' cond="'+String.fromCharCode(m1cc)+'" ctx='+JSON.stringify(ctx)); }
}
// ---------- (V3) #212/#232 re-minify re-anchor: getAdMetadata refactored, big-region aware ----------
// COST + REACH (measured on .210, 2026-10-06 + re-confirmed 2026-10-17): the JS source sits in ONE anon
// rw- region of ~201MB that every `size>128MB continue` scanner skips (=> the kill landing or not
// depended on heap size: the "title-dependent" #212 pattern), and each full-memory pattern scan costs
// ~1.7s. So V3 does ONE fixed-string scan ('.adverts.adBreaks', present at both sites) over anonymous
// memory only (big regions chunked; ART heap, GPU/JIT/file mappings skipped) and classifies each hit by
// direct reads. The bare token '.adverts.adBreaks' is too common (a first pass took ~35s on .210), so ADV
// uses the selective '.adverts.adBreaks)?void 0:' and M2 '.adverts.adBreaks.length)return;' — searched
// FIRST only inside the region holding the ADV site (both live in the same appboot source, ~1.1MB apart),
// whole anon memory as fallback. The M1 flip (if(cond)->if(0)) is GATED on the ADV empty landing first, so
// the else path always yields a valid [] (no under-enriched pod -> no native crash). Body re-anchored from
// an on-device read-only dump of the live 13.0.1-25028 getAdMetadata (docs/issue-232-getadmetadata-body-25028.log).
var v3AdvDone=false, v3MasterDone=false, v3Waited=false, v3M2Done=false, _v3last=0;
var v3M2Site=null, v3M1Site=null, v3M1Cond=null, v3FnArg=null, v3AccVar=null;
var ART_HEAP_BASE='0x12c00000';   // 32-bit ART main space base — Java heap, never holds the JS source
function jsRanges(){ var out=[], CH=64*1024*1024, OV=4096;
  Process.enumerateRanges('rw-').forEach(function(r){
    if(r.file||r.size<4096||r.base.toString()===ART_HEAP_BASE) return;
    if(r.size<=CH+OV){ out.push(r); return; }
    for(var off=0; off<r.size; off+=CH) out.push({base:r.base.add(off), size:Math.min(CH+OV, r.size-off)});
  });
  return out; }
var V3_ADV_TOKEN=pat('.adverts.adBreaks)?void 0:'), V3_M2_TOKEN=pat('.adverts.adBreaks.length)return;'), v3AdvSite=null, _v3n=0;
var V3_ADV_RE=/^\.adverts\.adBreaks\)\?void 0:([A-Za-z_$])\.map\(function\([A-Za-z_$],[A-Za-z_$]\)\{var [A-Za-z_$]=[A-Za-z_$]\.normalize\(/;
var V3_M2_RE=/^!([A-Za-z_$])\.adverts\|\|!\1\.adverts\.adBreaks\.length\)return;([A-Za-z_$])=\1\.adverts\.adBreaks\.map\(/;
var V3_M1_RE=/^getAds\(([A-Za-z_$])\);if\(([A-Za-z_$])\)\{var /;   // [1]=getAds arg, [2]=if cond
function rd(a,n){ try{ return a.readCString(n); }catch(e){ return null; } }
function v3AdvTest(a){ var c=rd(a,90); return (c&&V3_ADV_RE.test(c))?a:null; }   // an UNPATCHED ADV site
function v3Find(rs, tok, test){ for(var i=0;i<rs.length;i++){ var h; try{ h=safeScanSync(rs[i].base, rs[i].size, tok); }catch(e){ continue; }
    for(var j=0;j<h.length;j++){ var a=test(h[j].address); if(a) return a; } } return null; }
function v3FindAll(rs, tok, test){ var out=[], seen={}; for(var i=0;i<rs.length;i++){ var h; try{ h=safeScanSync(rs[i].base, rs[i].size, tok); }catch(e){ continue; }
    for(var j=0;j<h.length;j++){ var a=test(h[j].address); if(a&&!seen[String(a)]){ seen[String(a)]=1; out.push(a); } } } return out; }
// Locate getAdMetadata's M2 site and its M1 guard for the ADV site at adv: the same source region first, all
// of rs when wide. Read-only. Returns null (no M2), {m2,fnArg,acc,m1:null} (no matching guard) or the full set.
function v3LocateMaster(adv, rs, wide){
  var near=null; try{ near=Process.findRangeByAddress(adv); }catch(e){}
  var m2test=function(a){ var b=a.sub(14), c=rd(b,90); return (c&&V3_M2_RE.test(c))?b:null; };
  var cand=null;
  if(near) cand=v3Find(chunked(near), V3_M2_TOKEN, m2test);
  if(!cand&&wide) cand=v3Find(rs, V3_M2_TOKEN, m2test);
  if(!cand) return null;
  var m=V3_M2_RE.exec(rd(cand,90)||''); if(!m) return null;
  var out={m2:cand, fnArg:m[1], acc:m[2], m1:null, cond:null};
  // M1 guard sits just before the else-block, same function (<=2KB back); REQUIRE getAds arg == fn arg
  var win=cand.sub(2048), wh=[]; try{ wh=safeScanSync(win,2048,pat('getAds(')); }catch(e){}
  for(var k=wh.length-1;k>=0&&!out.m1;k--){ var c=rd(wh[k].address,24), mm=c&&V3_M1_RE.exec(c);
    if(mm&&mm[1]===out.fnArg){ out.m1=wh[k].address.add(13); out.cond=mm[2]; } }
  return out; }
function chunked(r){ var out=[], CH=64*1024*1024, OV=4096; if(r.size<=CH+OV) return [r];
  for(var off=0; off<r.size; off+=CH) out.push({base:r.base.add(off), size:Math.min(CH+OV, r.size-off)}); return out; }
// Audit-hardened (Codex 2026-10-17): all sites are located ONCE and CACHED (M2's search token is
// destroyed by its own write, so a retry can't re-find it); writes commit M2 FIRST (syntactically valid,
// does not force the else path) then M1 LAST (the commit byte); every *Done flag is set ONLY after an
// exact read-back; M1 requires its getAds() arg to equal the M2 function arg; scans are throttled ~1/s.
function patchV3(rs){ if(masterDone||(v3AdvDone&&v3MasterDone)) return;
  if(Date.now()-_v3last<900) return; _v3last=Date.now(); _v3n++;
  // --- locate + cache the ADV site ---
  if(!v3AdvSite){ v3AdvSite=v3Find(rs, V3_ADV_TOKEN, v3AdvTest); }
  // --- locate + cache the M2 site, its fn arg / accumulator var, and the M1 guard (before M2 is written) ---
  if(v3AdvSite&&!v3M2Site&&!v3MasterDone){
    var loc=v3LocateMaster(v3AdvSite, rs, _v3n%10===0);
    if(loc){ v3FnArg=loc.fnArg; v3AccVar=loc.acc;
      if(loc.m1){ v3M1Site=loc.m1; v3M1Cond=loc.cond; v3M2Site=loc.m2; }
      else L('V3: M2 found @'+loc.m2+' but no matching getAds('+v3FnArg+') guard near — waiting'); }
  }
  // --- ADV write: empty adverts.adBreaks at source. Mark done ONLY on verified read-back ---
  if(v3AdvSite&&!v3AdvDone&&!advDone&&!advwDone){
    var t=v3AdvSite.add(19), old=rd(t,8);
    if(old==='[]:[]   '){ v3AdvDone=true; advwDone=true; L('PATCH V3-ADV: already emptied @'+t+' — recognized (prior write, flag recovered)'); }
    else if(old&&/^void 0:[A-Za-z_$]$/.test(old)){ Memory.protect(t,8,'rw-'); t.writeByteArray(bytesOf('[]:[]   '));
      var rb=rd(t,8);
      if(rb==='[]:[]   '){ v3AdvDone=true; advwDone=true; L('PATCH V3-ADV: adverts.adBreaks ?'+old+'.map -> ?[]:[]   .map @'+t+' verify=OK'); }
      else { L('PATCH V3-ADV verify=FAIL('+rb+') @'+t+' — not marking done, will retry'); } }
  }
  // --- MASTER write: gated on ADV landed; M2 first (safe), then M1 (commit). Flags only on verified read-back ---
  if(v3M2Site&&v3M1Site&&!v3MasterDone&&!masterDone){
    if(!(advDone||advwDone)){ if(!v3Waited){ v3Waited=true; L('V3: getAdMetadata @'+v3M2Site+' ready, waiting for ADV to land first (gate)'); } return; }
    var old2='!'+v3FnArg+'.adverts||!'+v3FnArg+'.adverts.adBreaks.length)return;', neu2=v3FnArg+')'+v3AccVar+'=[];else';   // if(<arg>), never if(1): see emptyLocal()
    while(neu2.length<old2.length) neu2+=' ';
    if(old2.length!==46){ L('V3: unexpected old2 length '+old2.length+', abort'); return; }
    // M2 FIRST — valid JS (else{if(arg)acc=[];else ...}), does NOT force the else path on its own
    if(!v3M2Done){
      var cur2=rd(v3M2Site,46);
      if(cur2===neu2){ v3M2Done=true; L('PATCH V3-M2: already committed @'+v3M2Site+' — recognized (prior write, flag recovered)'); }
      else if(cur2!==old2){ L('V3: M2 pre-write mismatch @'+v3M2Site+', no write'); return; }
      else { Memory.protect(v3M2Site,46,'rw-'); v3M2Site.writeByteArray(bytesOf(neu2));
        if(rd(v3M2Site,46)!==neu2){ L('V3: M2 write verify=FAIL @'+v3M2Site+' — not committing'); return; }
        v3M2Done=true; L('PATCH V3-M2: else{if('+v3FnArg+')'+v3AccVar+'=[];else ...} committed @'+v3M2Site); }
    }
    // M1 LAST — the commit byte: forces the now-empty else path. Idempotent + self-healing on retry.
    var cc=v3M1Site.readU8(), dead=deadCond(v3M1Site,v3AccVar), deadB=dead.charCodeAt(0);
    if(cc===0x30||(cc===deadB&&dead!==v3M1Cond)){ v3MasterDone=true; mwDone=true; masterDone=true; L('PATCH V3-MASTER: M1 already if('+String.fromCharCode(cc)+') @'+v3M1Site+' — #212 recovered'+since()); return; }
    if(cc!==v3M1Cond.charCodeAt(0)){ L('V3: M1 pre-write mismatch (cc=0x'+cc.toString(16)+' exp "'+v3M1Cond+'") @'+v3M1Site+' — abort, stale pointer'); return; }
    Memory.protect(v3M1Site,1,'rw-'); v3M1Site.writeU8(deadB);
    if(v3M1Site.readU8()===deadB){ v3MasterDone=true; mwDone=true; masterDone=true;
      L('PATCH V3-MASTER: getAdMetadata if('+v3M1Cond+')->if('+dead+') @'+v3M1Site+' + M2 @'+v3M2Site+' verify=OK — #212 re-minify recovered'+since()); }
    else { L('PATCH V3-MASTER: M1 write verify=FAIL @'+v3M1Site+' — not marking done, will retry'); }
  }
}
// ---------- (V3 copies) patch EVERY copy of the ad code, not just the first (#370, Dec 10 logs) ----------
// Netflix can build several copies of its ad code in the first minutes (#370 Dec 10: copy 1 dropped ~20 s after
// it was patched, a replacement re-patched by REARM, and still a pre-roll at the first title). patchV3 edits the
// first hit only. After V3 has landed, this sweep looks for every remaining UNPATCHED copy (the ADV token no
// longer matches an edited one) and patches each: in launch passes, in a REARM window and in the follow-up sweep. A copy only counts
// as complete when its ad-break code AND its getAdMetadata (M2 + M1 guard) are both present; an incomplete one
// (still loading, or a fragment) is left untouched, logged once, and retried on the next sweep. The newest
// patched copy becomes the main one; the earlier ones go to v3Copies so the 15 s sentinel check watches them all.
var V3_MAX_COPIES=8, V3_SWEEP_MS=10000;
var v3Copies=[], _v3SweepT=0, _v3Partial={}, _v3CopyN=1;
function v3SiteSpecs(tagN){ var out=[], sfx=tagN?('#'+tagN):'';
  if(v3AdvDone&&v3AdvSite) out.push({lbl:'V3-ADV'+sfx,a:v3AdvSite.add(19),n:8});
  if(v3M2Done&&v3M2Site) out.push({lbl:'V3-M2'+sfx,a:v3M2Site,n:46});
  if(v3MasterDone&&v3M1Site) out.push({lbl:'V3-M1'+sfx,a:v3M1Site,n:1});
  return out; }
function v3SweepCopies(tag){
  if(!(v3AdvDone&&v3MasterDone)) return 0;
  var rs=jsRanges(), advs=v3FindAll(rs, V3_ADV_TOKEN, v3AdvTest), n=0;
  for(var i=0;i<advs.length&&n<V3_MAX_COPIES;i++){ var adv=advs[i], key=String(adv);
    var loc=v3LocateMaster(adv, rs, true);
    if(!loc||!loc.m1){
      if(!_v3Partial[key]){ _v3Partial[key]=1;
        L(tag+': another copy of the ad code @'+adv+' is incomplete ('+(loc?'getAdMetadata without its getAds guard':'ad-break code without getAdMetadata')+'); left untouched, will look again'); }
      continue; }
    L(tag+': another unpatched copy of the ad code @'+adv+', patching it as well');
    var prev=v3SiteSpecs(_v3CopyN), save=adState();
    v3Clear(); v3AdvSite=adv; v3FnArg=loc.fnArg; v3AccVar=loc.acc; v3M2Site=loc.m2; v3M1Site=loc.m1; v3M1Cond=loc.cond;
    try{ patchV3(rs); }catch(e){ L(tag+': copy @'+adv+' ERR '+e); }
    if(v3AdvDone&&v3MasterDone){ _v3CopyN++; n++; for(var k=0;k<prev.length;k++) v3Copies.push(prev[k]);
      L(tag+': copy '+_v3CopyN+' patched @'+adv+' ('+_v3CopyN+' copies of the ad code patched in this process)'+since()); continue; }
    // Not fully landed: keep what was written in this copy under watch and put the previous main copy back.
    var part=v3SiteSpecs(_v3CopyN+1); for(var q=0;q<part.length;q++) v3Copies.push(part[q]);
    setAdState(save);
    L(tag+': copy @'+adv+' only partly patched ('+(part.map(function(x){ return x.lbl; }).join('+')||'nothing written')+'); previous copy stays the main one');
  }
  return n; }
// ---------- (MASTERdump) read-only recon: dump CURRENT getAdMetadata body on drift ----------
// If BOTH the exact and wildcard MASTER matches miss, the drift is a real REFACTOR, not a rename —
// we need the new source to re-anchor. This dumps ~500 chars from the getAdMetadata token to logcat
// ONCE so the new body can be read off-device. Runs only if masterDone stays false ~34s in (ads
// would already be leaking by then). Read-only; no writes.
var _mdumpN=0, mdumpDone=false;
function dumpMASTER(){ if(masterDone||mdumpDone)return; if(gbWait()){ setTimeout(dumpMASTER,2000); return; } _mdumpN++;
  if(_mdumpN<17){ setTimeout(dumpMASTER,2000); return; }   // wait ~34s for appboot JS to materialise
  var rs=rwRanges(), mk='getAdMetadata', mp=pat(mk), hits=0;
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{var h=safeScanSync(r.base,r.size,mp);for(var j=0;j<h.length&&hits<4;j++){var addr=h[j].address,ctx=null;try{ctx=addr.readCString(520);}catch(e){}if(ctx==null||ctx.indexOf(mk)<0)continue;hits++;L('MASTER-DUMP hit@'+addr+' ctx='+JSON.stringify(ctx));}}catch(e){}}
  mdumpDone=true; L('MASTER-DUMP: '+hits+' getAdMetadata source hit(s) — re-anchor from these bodies (or 0 = token itself renamed)');
}
// ---------- (B) pause patch ----------
// The pause ternary `?void 0:<x>.displayAd`: <x>.displayAd -> void 0 (length-preserving), so the saga sees no ad.
// #414 (Fire TV Cube, 13.0.1-25028): `PATCH B` landed, yet the pause ad still showed and the periodic check
// found no unpatched `void 0:e.displayAd` anywhere. Two gaps: patchB skipped regions over 128 MB, where the
// live JS source sits (the same blind spot V3 fixed for the ad kill, #212), and it matched the local `e` only,
// while a re-minify renames single-char locals (V3 needed its re-minify recovery in that very process). So B
// now scans anonymous memory big-region aware (jsRanges) plus the private file-backed mappings it scanned
// before, wildcards the local, and edits every unpatched copy it finds, not just the first region's.
// Confirmed on the Cube (willster78, 2026-12-20): `PATCH B ... in 2 copies (local m+e)` and no pause ad;
// the live copy used `m`.
// Second route (2026-12-25, 13.2.3-27285, onn 4K Plus): with the edit above in place 19 s after launch, before any
// pause, the ad still showed. The same script holds a newer saga that never reads displayAd. It fetches
// pinotPlaymodePausePageV2 and shows the page when __typename is PinotPlaymodePauseAdPage. Its fetcher returns
// `{page:<x>.pinotPlaymodePausePageV2,requestTs:..}`, and a null page takes Netflix's own exit: cancel, no overlay.
// So <x>.pinotPlaymodePausePageV2 -> null there (length-preserving), in the same pass as the edit above.
// The two routes have a flag each (bDone, bpDone). They used to share one, so whichever landed first ended the
// search for the other: page code that loaded after PATCH B stayed unpatched until the next periodic check, up to
// 15 min on Amazon (#414). A route still missing after the first one lands is looked for by pauseRetry().
var BP_NEW='null'+'                      ';   // replaces '<x>.pinotPlaymodePausePageV2' (26 bytes)
var BP_TOKEN=pat('{page:')+' ?? '+pat('.pinotPlaymodePausePageV2,'), BP_LOCAL=/^\{page:[A-Za-z_$]\.pinotPlaymodePausePageV2,$/;
function bpUnpatched(hit, read){ var c=read(hit,33); return (c&&BP_LOCAL.test(c))?c.charAt(6):null; }
var B_NEW='void 0     ';   // replaces '<x>.displayAd' (11 bytes)
var B_TOKEN=pat('void 0:')+' ?? '+pat('.displayAd'), B_LOCAL=/^void 0:[A-Za-z_$]\.displayAd$/;
var bDone=false, bSite=null, bLocals='';   // displayAd route; bSite: last written site, a REARM sentinel
var bpDone=false, bpSite=null;             // pause-page route, same roles
function pauseLanded(){ return bDone||bpDone; }
function bRanges(rs){ var out=jsRanges(); for(var i=0;i<rs.length;i++) if(rs[i].file) out.push(rs[i]); return out; }
function bUnpatched(hit, read){ var c=read(hit,18); return (c&&B_LOCAL.test(c))?c.charAt(7):null; }
// Edits every unpatched copy of each route that has not landed yet. A REARM window passes its plan as `only`, so its
// passes re-check the routes that had landed before; a route never seen is pauseLate()'s job, during a window too.
function patchB(rs,only){ if(bDone&&bpDone)return; var br=bRanges(rs), i;
  if(!bDone&&(!only||only['B'])){ var found=bFindAll(br,B_TOKEN,bUnpatched), n=0, loc={};
    for(i=0;i<found.length;i++){ var t=found[i].a.add(7);
      try{ Memory.protect(t,B_NEW.length,'rw-'); t.writeByteArray(bytesOf(B_NEW)); n++; loc[found[i].v]=1; bSite=t; }catch(e){} }
    if(n){ bDone=true; bLocals=Object.keys(loc).join('+');
      L('PATCH B: pause displayAd->void0 in '+n+' cop'+(n>1?'ies':'y')+' (local '+bLocals+') last @'+bSite+since()); } }
  if(!only) v3Peek();   // launch passes only: a B scan can take 10-20 s on a slow TV
  if(!bpDone&&(!only||only['B-PAGE'])){ var pages=bFindAll(br,BP_TOKEN,bpUnpatched), np=0;
    for(i=0;i<pages.length;i++){ var q=pages[i].a.add(6);
      try{ Memory.protect(q,BP_NEW.length,'rw-'); q.writeByteArray(bytesOf(BP_NEW)); np++; bpSite=q; }catch(e){} }
    if(np){ bpDone=true; L('PATCH B-PAGE: pause page->null in '+np+' cop'+(np>1?'ies':'y')+' last @'+bpSite+since()); } }
}
function bFindAll(rs,token,test){ var out=[], seen={};
  for(var i=0;i<rs.length;i++){ if(rs[i].file&&rs[i].size>128*1024*1024) continue; var h;
    try{ h=safeScanSync(rs[i].base,rs[i].size,token); }catch(e){ continue; }
    for(var j=0;j<h.length;j++){ var a=h[j].address, v=test(a,rd); if(v&&!seen[String(a)]){ seen[String(a)]=1; out.push({a:a,v:v}); } } }
  return out; }
// ---------- (FP) local network fingerprint minimization (OPT-IN; default OFF) ----------
// Blanks ip/ipv6/mac/ssid in the c() interface map that feeds the nrdp device signal
// (u.ifList). ONLY changes what is REPORTED to Netflix, not the device's actual
// networking (keeps ifname/type). Does NOT stop the server-side "traveling" prompt
// (that's driven by your public IP). The "Minimize Network Fingerprint" opt-in Morphe
// patch flips FP_ENABLED to true in this bundled script.
var FP_ENABLED=false;
var FP_ANCH='ip:e.ipAddress,ipv6:i(e),mac:e.macAddress,name:e.ifname,ssid:e.ssid';
var FP_NEW ='ip:""         ,ipv6:[]  ,mac:""          ,name:e.ifname,ssid:""    ';
var fpDone=false;
function patchFP(rs){ if(fpDone||!FP_ENABLED)return; if(FP_NEW.length!==FP_ANCH.length){L('FP length mismatch — ABORT');fpDone=true;return;}
  var p=pat(FP_ANCH);
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{var h=safeScanSync(r.base,r.size,p);for(var j=0;j<h.length;j++){Memory.protect(h[j].address,FP_NEW.length,'rw-');h[j].address.writeByteArray(bytesOf(FP_NEW));fpDone=true;L('PATCH FP: blank ip/ipv6/mac/ssid @'+h[j].address);}}catch(e){}}
}
// ---------- (GAID) advertising-ID (GAID) minimization (OPT-IN; default OFF) ----------
// nrdp.device.getSystemValue("advertisingIdDetails", function(e){
//   var t=!!e&&"advertisingId"in e, a=(null==e?void 0:e.advertisingId)||"",
//       o="true"===...limitAdTracking, i=o?"":a;
//   logEvent("AdvertisingIdCollectionEvent","netflix",{advertisingId:i,...}) })
// We overwrite the property read `e.advertisingId` (15 bytes) with `void 0` (pad to
// 15) so a="" -> i="" and the actual GAID is never reported in the collection event.
// Length-preserving; keeps advertisingIdSupported/limitAdTracking booleans truthful.
// Folded under the "Minimize Network Fingerprint" opt-in (flips GAID_ENABLED true).
var GAID_ENABLED=false;
var GAID_ANCH='null==e?void 0:e.advertisingId)';
var GAID_OFF=15;                 // offset of 'e.advertisingId' within anchor ("null==e?void 0:")
var GAID_OLD='e.advertisingId';
var GAID_NEW='void 0         ';  // 15 chars: 'void 0' + 9 spaces
var gaidDone=false;
function patchGAID(rs){ if(gaidDone||!GAID_ENABLED)return; if(GAID_NEW.length!==GAID_OLD.length){L('GAID length mismatch — ABORT');gaidDone=true;return;}
  var p=pat(GAID_ANCH);
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
    try{var h=safeScanSync(r.base,r.size,p);for(var j=0;j<h.length;j++){var t=h[j].address.add(GAID_OFF);var cur=null;try{cur=t.readCString(GAID_OLD.length);}catch(e){}if(cur!==GAID_OLD)continue;Memory.protect(t,GAID_NEW.length,'rw-');t.writeByteArray(bytesOf(GAID_NEW));gaidDone=true;L('PATCH GAID: e.advertisingId->void0 @'+t);}}catch(e){}}
}
// ---------- (HH) household / "traveling" misdetection + ownership prompt suppression (OPT-IN) ----------
// Default OFF; the "Suppress Household Prompt" Morphe patch flips HH_ENABLED to true.
// The account-sharing redux-saga stores the server's misdetection challenge, then dispatches
//   put(setAccountSharingFlags({isActiveMisdetectionSession:!0}))  to ACTIVATE the challenge.
// The consumer hook computes  "ready"===status && (y=f, w=h)  ->  {misdetectionAvailable:y,
// netflixHouseholdAvailable:w}, where f=isActiveMisdetectionSession ("you're traveling") and
// h=isNetflixHouseholdAvailable ("This is my account / Create an account" ownership screen — a
// SEPARATE gate). We flip BOTH dispatch flags !0 -> !1 (WRITE side) AND force the render outputs
// f/h -> 0 (READ side); all length-preserving 1-byte edits. On a fresh launch these land (+~11s)
// before the gate materialises (~+30s) so the app proceeds with no prompt.
// HONEST SCOPE: client-side prompt suppression only; household detection is server-side/public-IP.
// CREDIT: CLCS-interstitial enforcement seam identified with reference to Nikflix
// (github.com/YidirK/Nikflix, GPL-3.0) — author YidirK and API-block contributor Buckibarnes17
// (github.com/Buckibarnes17), credited in the Nikflix v2.0.1 release notes. No code shared —
// independent native-app implementation (appboot-heap byte edit, not fetch/XHR override). See NOTICE.
var HH_ENABLED=false;
var HH_ANCHORS=[
  {a:'setAccountSharingFlags)({isActiveMisdetectionSession:!0', chr:'0', to:'1', lbl:'flag:isActiveMisdetectionSession'},
  {a:'setAccountSharingFlags)({isNetflixHouseholdAvailable:!0', chr:'0', to:'1', lbl:'flag:isNetflixHouseholdAvailable'},
  {a:'(y=null!=f&&f,', off:12, chr:'f', to:'0', lbl:'render:misdetectionAvailable(y)'},
  {a:'w=null!=h&&h)',  off:11, chr:'h', to:'0', lbl:'render:netflixHouseholdAvailable(w)'}
];
var hhFlipped={},hhDone=false;
// Async household anchors (2026-10, from phly95 #237 — replaces the sync patchHH/fastHH, which blocked
// the JS thread ~39s per pass). Anchors are the UNPATCHED text, so an already-patched copy never matches
// again: rescanning a flipped anchor only ever finds fresh copies (a re-evaluated module). Cycle plan:
// until hhDone, every unflipped anchor; afterwards the 'w' read gate alone is the cheap detector for a
// fresh copy of the consumer module, and finding one forces a full recheck of all four next cycle; never-
// seen anchors are retried every 5th cycle.
var HH_W_LBL='render:netflixHouseholdAvailable(w)', _hhCyc=0, _hhLogged=false, _hhForceAll=false;
function hhAnchorAt(a,AN){ var off=(AN.off!=null?AN.off:AN.a.length-1), exp=(AN.chr||'0'), nb=(AN.to||'1').charCodeAt(0);
  var t=a.add(off), cur=null; try{ cur=t.readCString(1); }catch(e){}
  if(cur!==exp) return 0; Memory.protect(t,1,'rw-'); t.writeByteArray([nb]);
  if(hhDone&&AN.lbl===HH_W_LBL) _hhForceAll=true;      // a fresh copy of the module appeared
  hhFlipped[AN.lbl]=true;
  L('PATCH HH: '+AN.lbl+' '+exp+'->'+(AN.to||'1')+' @'+t); return 1; }
function patchHHAsync(rs,done){ _hhCyc++;
  var jobs=[], all=_hhForceAll; _hhForceAll=false;
  for(var ai=0;ai<HH_ANCHORS.length;ai++){ var AN=HH_ANCHORS[ai];
    if(all) jobs.push(AN);
    else if(!hhDone){ if(!hhFlipped[AN.lbl]) jobs.push(AN); }
    else if(AN.lbl===HH_W_LBL) jobs.push(AN);
    else if(!hhFlipped[AN.lbl]&&_hhCyc%5===0) jobs.push(AN); }
  if(!jobs.length){ done(); return; }
  var left=jobs.length;
  function one(AN){ aScanAll(rs,pat(AN.a),function(a){ hhAnchorAt(a,AN); },
      function(){ if(--left===0){ if(hhFlipped[HH_W_LBL]) hhDone=true; done(); } }); }
  for(var ji=0;ji<jobs.length;ji++) one(jobs[ji]); }
// fastHH: persistent async household loop. No yielding to the ad-kill any more (async scans do not block
// it); cadence is light for the whole session because the household modules can load (or re-load) at any
// time (a re-evaluated module is a fresh unpatched copy).
var _fastHHn=0;
function fastHH(){ if(!HH_ENABLED)return; _fastHHn++;
  var rs=null; try{ rs=rwRanges(); }catch(e){}
  if(!rs){ setTimeout(fastHH,2000); return; }
  var pend=2;
  function fin(){ if(--pend>0) return;
    if(hhDone&&!_hhLogged){ _hhLogged=true; L('fastHH: all HH anchors flipped by pass '+_fastHHn+' at +'+(Date.now()-_fcT0)+'ms'); }
    setTimeout(fastHH, _hhForceAll?300:((hhDone&&mhuHits>0)?8000:(_fastHHn<60?1000:4000))); }
  patchHHAsync(rs,fin); neuterMhuAsync(rs,fin); }
// ---------- (MHU) household-screen render neuter — belt-and-suspenders (follows HH opt-in) ----------
// LAYER 2 of household suppression. LAYER 1 (HH_ANCHORS/fastHH) neuters the DECISION so the app
// PROCEEDS — the actual fix. This layer is a fallback: if the decision flip loses the ~30s race,
// null the household screens' render() so the prompt shows BLANK instead of the ownership UI.
// Each CLCS screen is registered as <PATTERN>,render:function(e){<DECLS>\nreturn(0,u.j)(...)}; we
// overwrite <DECLS> (just after '{' up to the first newline) with 'return null;' + spaces, leaving
// the original '\nreturn(...)' as valid unreachable code -> render() returns null, module parses.
// Newline located at RUNTIME (resilient across the household screens). Household (Mhu*) patterns
// only — the profile picker ("who's watching") is a different, non-Mhu screen and is never touched.
var MHU_ENABLED=HH_ENABLED;   // ships with the "Suppress Household Prompt" opt-in (flips HH_ENABLED).
var MHU_PATS=[
  'MHU_RESOLUTION_LANDING','MHU_MANAGE_HOUSEHOLD',
  'MHU_SET_PRIMARY_HOUSEHOLD_CONTEXT','MHU_SET_PRIMARY_HOUSEHOLD_EMAIL_CONFIRM',
  'MHU_SET_PRIMARY_HOUSEHOLD_TEXT_CONFIRM','MHU_SET_PRIMARY_HOUSEHOLD_VERIFY',
  'MHU_SET_PRIMARY_HOUSEHOLD_LATER','MHU_SET_PRIMARY_HOUSEHOLD_SUCCESS',
  'MHU_CREATE_ACCOUNT_PARTNER','MHU_CREATE_ACCOUNT_RENDEZVOUS_CONTEXT',
  'MHU_CREATE_ACCOUNT_RENDEZVOUS_EMAIL','MHU_CREATE_ACCOUNT_RENDEZVOUS_EMAIL_CONFIRM',
  'MHU_CREATE_ACCOUNT_RENDEZVOUS_PHONE','MHU_CREATE_ACCOUNT_RENDEZVOUS_PHONE_CONFIRM',
  'MHU_VERIFY_TRAVEL','MHU_CHALLENGE_ERROR'
];
var MHU_PREFIX='return null;';        // 12 bytes; padded with spaces to the decls length
var mhuDoneSet={}, mhuHits=0;
// Neuter ONE MHU render hit (addr = start of '<NAME>,render:function(e){'). Returns 1 if written,
// 0 if already neutered / unexpected layout.
function mhuNeuterAt(addr, anchorLen, nm, how){
  var body=addr.add(anchorLen);                        // first byte after '{'
  var head=null; try{head=body.readCString(4);}catch(e){}
  if(head==='retu') return 0;                          // already neutered
  if(head!=='var ') return 0;                          // unexpected layout — abort this hit
  var bytes=null; try{bytes=body.readByteArray(400);}catch(e){return 0;}
  var u8=new Uint8Array(bytes), nlIdx=-1;
  for(var k=0;k<u8.length;k++){ if(u8[k]===0x0a){ nlIdx=k; break; } }
  if(nlIdx<MHU_PREFIX.length) return 0;                // no newline in range / decls too short
  var repl=MHU_PREFIX; while(repl.length<nlIdx) repl+=' ';
  Memory.protect(body,nlIdx,'rw-'); body.writeByteArray(bytesOf(repl));
  L('PATCH MHU'+(how||'')+': '+nm+' render->null ('+nlIdx+'B decls) @'+body);
  return 1;
}
// ONE async scan for the short seed 'MHU_' finds every screen registration (16 names in one block on the
// device); each hit is matched against the known '<NAME>,render:function(e){' anchors and neutered in
// place. Replaces 16 separate full-heap scanSync passes (~40s). Persistent: a re-evaluated module is
// neutered again (mhuNeuterAt skips already-neutered renders).
function mhuSeedAt(a,how){ var s=null; try{ s=a.readCString(90); }catch(e){ return 0; }
  for(var i=0;i<MHU_PATS.length;i++){ var nm=MHU_PATS[i], anc=nm+',render:function(e){';
    if(s.indexOf(anc)!==0) continue;
    var head=null; try{ head=a.add(anc.length).readCString(4); }catch(e){}
    if(head==='retu'){ mhuDoneSet[nm]=true; return 0; }
    if(mhuNeuterAt(a,anc.length,nm,how)){ mhuDoneSet[nm]=true; mhuHits++; return 1; }
    return 0; }
  return 0; }
function neuterMhuAsync(rs,done){ if(!MHU_ENABLED){ done(); return; }
  var seen=0;
  aScanAll(rs,pat('MHU_'),function(a){ if(++seen>1500) return; mhuSeedAt(a); }, done); }

// ---------- (CLCS) EXPERIMENTAL runtime interstitial-enforcement neuter — Nikflix seam ----------
// Nikflix (web) shows household enforcement is a PER-/watch RUNTIME GraphQL call, not a boot flag:
//   op "CLCSInterstitialPlaybackAndPostPlayback" @ web.prod.cloud.netflix.com/graphql -> they return
//   {"data":{}} and the prompt never fires. On ATV the net stack is native (Gibbon), not fetch/XHR,
//   so we can't override fetch. Instead we target the JS that CONSUMES the CLCS response, the same
//   memory-scan+byte-edit way fastMASTER neuters getAdMetadata — a race-free play-time seam that
//   beats the ~30s appboot HH/MHU flag race. See killads.js:175 credit + NOTICE.
//
// STATUS: the ATV consumer string is UNKNOWN. clcsProbe (read-only) locates every heap hit of the
// op name and dumps the surrounding source to logcat so we can read the real anchor off-device on
// .211. Once identified, add the exact {a,off,chr,to,lbl} to CLCS_ANCHORS and the neuter goes live.
// Gated behind HH_ENABLED (household opt-in) so nothing runs unless the user enabled suppression.
// Nikflix's web op is PascalCase CLCSInterstitialPlaybackAndPostPlayback, but prior ATV heap recon
// (2026-08-13) found the ATV JS heap carries the camelCase `clcsInterstitialPlaybackAndPostPlayback`
// and — crucially — the HOUSEHOLD gate is a DIFFERENT op: `clcsInterstitialProfileGate`
// (QueryType.ProfileGate), which also drives legit profile-select, so any neuter must discriminate
// the MHU/household variant (see neuterMhuRenders). We probe the whole family + the ProfileGate router
// site so the on-device dump shows exactly which consumer string to anchor.
// FOCUSED probe (2026-08-30): the 4-marker sweep already told us the only JS-SOURCE anchor is
// `pushClcsInterstitialGate` (0x50c/0x53); the op names live only in network/telemetry buffers.
// Narrow to that one marker and dump WIDE context (before+after) to capture the router push fn AND
// its `d(e,t)` builder, so we can design a discriminating length-preserving neuter of the
// ProfileGate/MHU branch without touching generic profile-select.
var CLCS_MARKERS=[
  'pushClcsInterstitialGate'                       // router push seam — the JS-source anchor
];
// CLCS gate-dispatcher neuter (2026-08-30, from focused probe @0x5334054e). The gate router matches
// the server interstitial `type` against case labels; household ownership arrives as type
// "clcsInterstitialGate" and is pushed to the CLCS_INTERSTITIAL_GATE screen via pushClcsInterstitialGate.
// We flip the LEADING 'c' of that ONE case string literal ("clcsInterstitialGate"->"xlcsInterstitialGate",
// 1 byte, length-preserving) so the type never matches -> falls through to default = NO navigation, no
// household screen. Scope is precise: the sibling label "clcsInterstitialPreProfileGate" shares the body
// so it still fires via its OWN label, and "who's watching" profile-select is a DIFFERENT case
// (profileSelectionTransitionAnimation) — neither is touched. Write-once via apply() (NO scan loop, so
// no fastMASTER starvation). NOTE: also drops other clcsInterstitialGate-typed interstitials
// (price-change/upsell — desired); verify no load-bearing gate (maturity/PIN) shares the type on-device.
var CLCS_ANCHORS=[
  {a:'case"clcsInterstitialGate":case"clcsInterstitialPreProfileGate"', off:5, chr:'c', to:'x',
   lbl:'dispatch:clcsInterstitialGate-case-break'},
  // 2026-09-24 (.210, live challenge): the HOUSEHOLD prompt raised at profile select is fetched with
  // QueryType.ProfileGate, and the fetch builder labels it componentName:"clcsInterstitialPreProfileGate"
  // (not "clcsInterstitialGate"), so the label above never saw it. Break this label too, same 1-byte flip.
  {a:'case"clcsInterstitialPreProfileGate":', off:5, chr:'c', to:'x',
   lbl:'dispatch:clcsInterstitialPreProfileGate-case-break'}
];
var clcsFlipped={},clcsDone=false;
function patchCLCS(rs){ if(clcsDone||!HH_ENABLED)return; if(!CLCS_ANCHORS.length)return;
  var all=true;
  for(var ai=0;ai<CLCS_ANCHORS.length;ai++){ var AN=CLCS_ANCHORS[ai]; if(clcsFlipped[AN.lbl])continue; all=false;
    var p=pat(AN.a),off=(AN.off!=null?AN.off:AN.a.length-1),exp=(AN.chr||'0'),nb=(AN.to||'1').charCodeAt(0);
    for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
      try{var h=safeScanSync(r.base,r.size,p);for(var j=0;j<h.length;j++){var t=h[j].address.add(off);var cur=null;try{cur=t.readCString(1);}catch(e){}if(cur!==exp)continue;Memory.protect(t,1,'rw-');t.writeByteArray([nb]);clcsFlipped[AN.lbl]=true;L('PATCH CLCS: '+AN.lbl+' '+exp+'->'+(AN.to||'1')+' @'+t);}}catch(e){}}
  }
  if(all)clcsDone=true;
}
// fastCLCS (2026-09-24): race-win for the gate dispatcher. On .210 both labels were broken at +55s via
// apply() (which runs ~15 full scans per pass) and the household gate STILL routed — the ProfileGate
// interstitial is fetched + pushed while the profile screen loads, before apply() lands. This loop scans
// ONE combined pattern every 150ms from launch and flips both case-label bytes the instant the dispatcher
// source is resident, so V8 compiles the already-broken labels on the first call. Write-once.
var FC_ANCHOR='case"clcsInterstitialGate":case"clcsInterstitialPreProfileGate":', FC_OFFS=[5,32];
// ROUTE 2 (2026-09-24): clicking PLAY re-fetches an interstitial (the ATV twin of Nikflix's
// CLCSInterstitialPlaybackAndPostPlayback) and doRouteOnFetchedInterstitial pushes the household gate
// DIRECTLY (pushClcsInterstitialGate / replaceWithClcsInterstitialGate), never touching the dispatcher.
// Its first guard is `...fetchDgsData"}),!v){p.next=24;break}` = "no interstitial -> exit to playback".
// Flip the var byte to '0' (`!v` -> `!0`, always true) so every fetched playback interstitial is
// treated as absent -> straight to playback. Same effect as Nikflix returning {data:{}}.
// Anchored on Netflix's own debug string (stable across re-minify); verify var+`){` before writing.
// NOTE: also skips UMS notices fetched at playback (payment-hold etc.) — acceptable for this opt-in.
var FR_ANCHOR='doRouteOnFetchedInterstitial:fetchDgsData"}),!';
var frDone=false;
var _fcN=0, _frSeen=false, _frBad=false;
// Cold-start priority (2026-09-24): on a cold boot every full-memory scanner (fastMASTER, apply, observe)
// queued ahead of fastCLCS and its 2nd pass slipped to +52s — after the profile gate had already routed.
// While the household dispatcher is still unpatched (household opt-in only, max 30s), the other scanners
// step aside so fastCLCS owns the JS thread. Nothing can play before profile select, so the ad-kill loses
// no coverage; the 30s cap bounds the delay if the dispatcher anchor ever drifts.
function hhYield(){ return HH_ENABLED && !clcsDone && (Date.now()-_fcT0)<30000; }
// ASYNC sweep (2026-10, from phly95 #237): two async scans per cycle (dispatcher labels, route-2 guard)
// over every range, results applied from the match callback. Persistent for the whole session: the
// playback household module is evaluated ON PLAY, and a re-eval produces a FRESH unpatched copy, so the
// 2nd episode (or any play after a cap) would otherwise get the prompt ~1-2s into playback. Idempotent —
// already-flipped bytes are skipped.
// Match handlers (shared, so a future eval-hook could reuse them).
function clcsPairAt(a){ var w=0;
  for(var k=0;k<FC_OFFS.length;k++){ var t=a.add(FC_OFFS[k]); if(t.readU8()!==0x63) continue; Memory.protect(t,1,'rw-'); t.writeU8(0x78); w++; }
  return w; }
function clcsMarkDone(){ clcsDone=true; for(var ai=0;ai<CLCS_ANCHORS.length;ai++) clcsFlipped[CLCS_ANCHORS[ai].lbl]=true; }
function route2At(a){ var t2=a.add(FR_ANCHOR.length);       // 1 = wrote, 0 = already patched, -1 = guard shape unexpected
  var vc=t2.readU8(), c1=t2.add(1).readU8(), c2=t2.add(2).readU8();
  if(vc===0x30) return 0;                                      // already '0'
  if(!isAlpha(vc)||c1!==0x29||c2!==0x7b) return -1;            // expect <var>){
  Memory.protect(t2,1,'rw-'); t2.writeU8(0x30);
  L('PATCH CLCS(route2): doRouteOnFetchedInterstitial !'+String.fromCharCode(vc)+'->!0 (playback interstitial -> exit) @'+t2); return 1; }
function fastCLCS(){ if(!HH_ENABLED)return; _fcN++;
  var rs=null; try{ rs=rwRanges(); }catch(e){}
  if(!rs){ setTimeout(fastCLCS,2000); return; }
  var hit=0, wrote=0, hit2=0, wrote2=0, left=2;
  function fin(){ if(--left>0) return;
    if(hit&&!clcsDone) clcsMarkDone();
    if(wrote) L('PATCH CLCS(fast): gate case-labels broken x'+hit+' at +'+(Date.now()-_fcT0)+'ms (pass '+_fcN+')');
    if(hit2) frDone=true;
    if(wrote2) L('PATCH CLCS(route2): wrote x'+wrote2+' at +'+(Date.now()-_fcT0)+'ms (pass '+_fcN+')');
    // tight while the dispatcher is pending (~2 min), otherwise a light 2s sweep for the session.
    if(!clcsDone&&_fcN<800) setTimeout(fastCLCS,150);
    else setTimeout(fastCLCS,2000); }
  aScanAll(rs,pat(FC_ANCHOR),function(a){ hit++; wrote+=clcsPairAt(a); }, fin);
  aScanAll(rs,pat(FR_ANCHOR),function(a){ var r=route2At(a); if(r>=0) hit2++; if(r===1) wrote2++; }, fin);
}
// Read-only diagnostic: find each CLCS_MARKERS string in the JS heap and dump ~100 chars of context
// per hit so the runtime consumer site can be identified from logcat. Runs only while HH_ENABLED and
// stops once ANY marker is seen resident (per-marker recon showed household loads ~+30-44s in), to
// avoid log spam. Household family is JS-only (2026-08-13: libnetflix.so had 0 hits), so heap-scan
// is the correct surface — do NOT expect these in native memory.
// DEV-ONLY recon flag, decoupled from HH_ENABLED. The probe is a heavy multi-marker heap scan that
// competes with fastMASTER (the getAdMetadata pre-roll kill) on the single JS thread; leaving it on
// in a household build starves the ad-kill race and lets a pre-roll slip. It has ALREADY captured its
// target (2026-08-29: anchor = `pushClcsInterstitialGate` in JS source @0x50c/0x53; the ProfileGate /
// Playback op names appear only in network+telemetry buffers, not anchorable). Keep OFF unless re-recon.
// Run this build WITHOUT the household opt-in: pushClcsInterstitialGate is the GENERIC gate router
// (resident on any appboot), so fastHH never runs and the probe doesn't compete with fastMASTER —
// protecting the ad-kill race that the last (household+probe) build starved.
var CLCS_PROBE_ENABLED=false;
var CLCS_CTX_BEFORE=220, CLCS_CTX_AFTER=460;   // wide window: capture push fn + d(e,t) builder
var _clcsProbeN=0, clcsProbeDone=false;
function clcsProbe(){ if(!CLCS_PROBE_ENABLED||clcsProbeDone)return; _clcsProbeN++;
  var rs=rwRanges(), found=0;
  for(var mi=0;mi<CLCS_MARKERS.length;mi++){ var mk=CLCS_MARKERS[mi], mp=pat(mk), mhits=0;
    for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>128*1024*1024)continue;
      try{var h=safeScanSync(r.base,r.size,mp);
        for(var j=0;j<h.length&&mhits<6;j++){
          var addr=h[j].address, ctx=null;
          try{ctx=addr.sub(CLCS_CTX_BEFORE).readCString(CLCS_CTX_BEFORE+mk.length+CLCS_CTX_AFTER);}catch(e){}
          // JS source only: readable dumps contain the marker name; binary/network buffers won't.
          if(ctx==null||ctx.indexOf(mk)<0) continue;
          mhits++; found++;
          L('CLCS-PROBE hit@'+addr+' ctx='+JSON.stringify(ctx));
        }
      }catch(e){}
    }
  }
  if(found>0){ clcsProbeDone=true; L('CLCS-PROBE: '+found+' JS-source hit(s) on pass '+_clcsProbeN+' — design ProfileGate/MHU neuter from the d(e,t) builder'); return; }
  if(_clcsProbeN<240) setTimeout(clcsProbe, 250);   // ~60s, lighter cadence (no fastHH competing)
}

// ---------- (GIBBON BOOTSTRAP / V8 SCRIPT CACHE) ----------
// Netflix saves compiled copies of its scripts: e.cache(1) when a script loads, and e.cache(100) a moment after the
// UI is up, which also stores every function that has run by then. If the ad code ran before our edit, the unedited
// version is saved, survives restarts and "install over the old build", and V8 then ignores the edited source text:
// the log says PATCH V3-MASTER verify=OK and the ads still play. Clearing the clone's data fixed exactly that for
// #317 and #414. So in the bootstrap JS (in libgibbon.so on 13.2.x, inside libnetflix.so on 13.0.1),
// before it runs:
//  - every build: neutralize e.cache(100), so code that has already run is never saved again. e.cache(1) stays, it
//    holds nothing that has run, so launches after the first still start from a saved copy.
//  - first launch after an install or update: clearScriptCache() instead of the listener. This drops the old copies
//    and keeps the sign-in. The install is recognised by the folder Netflix's engine is in, which Android changes each time
//    (readProc returns at most 127 bytes, so 120 are kept).
//  - household builds (HH_ENABLED): clear on every launch and save nothing, as before.
var GIBBON_VARS = ['nrdp$1', 'nr'];   // Netflix's own object: nrdp$1 on 13.2.x, nr on 13.0.1
var GIBBON_LISTENER = '.script.addEventListener("script",(e=>{0!==e.version&&e.usedCache||e.cache(1)}))';
function gbRepl(v){ var r = v + '.script.clearScriptCache?.()/*'; while (r.length < v.length + GIBBON_LISTENER.length - 2) r += '*'; return r + '*/'; }
var GIBBON_CACHE100_ANCHOR = 'e.cache(100)';
var GIBBON_CACHE100_REPL   = 'void 0/*..*/';
// 13.2.2 (27250) + 13.2.3 (27285), 13.2.1 (27207), 13.0.1 (25028); others are scanned for
var GIBBON_VADDR_OFFS = [0x3c70f31, 0x3c6af99, 0x542c77a];
var GIBBON_LIBS = ['libgibbon.so', 'libnetflix.so'], GIBBON_MIN_SIZE = 20 << 20;   // on 13.2.x libnetflix.so is a 2 MB shell, not the engine
var GIBBON_WAIT_MS = 60000;   // 8 s was too short: with Netflix still loading in the background, the scans started and held this edit up for 22-31 s (#414)
var _gbDone = false, _gbMiss = 0, _gbSeen = 0, _gbPoll = 0, _gbGap = 0, _gbSlow = false;

// The launch scans hold the JS thread for seconds on a slow TV and would make this edit late, so they wait for it.
// Netflix's own JS can't exist before its engine is loaded, so there is nothing for them to find yet.
function gbWait(){ return !_gbDone && Date.now()-KT0 < GIBBON_WAIT_MS; }

// Which install is this? The folder Android put the engine library in is new for every install and update. Asking for
// libgadget.so's own path didn't work on a real TV (#414), so the engine's path is used, with the memory map as backup.
function gbInstallId(mod){
  var c = []; try { c.push(mod.path); } catch (e) {} try { var r = Process.findRangeByAddress(mod.base); c.push(r && r.file && r.file.path); } catch (e) {}
  for (var i = 0; i < c.length; i++) if (c[i] && String(c[i]).charAt(0) === '/') return String(c[i]).slice(0, 120);
  return null;
}
function gbMarkerPath(id){
  var c = readProc('/proc/self/cmdline'), m = c && /^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+/.exec(c);
  var pkg = m ? m[0] : (/\/([A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)+)-[^\/]*\/lib\//.exec(id || '') || [])[1];
  return pkg ? '/data/data/' + pkg + '/.killads-script-cache' : null;
}
// Unknown install or unreadable marker counts as new: clearing once too often only costs one slower start.
function gbNewInstall(id, p){ return !id || !p || readProc(p) !== id; }
// '' when the marker is in place, otherwise what went wrong (for the log).
function gbRemember(id, p){
  if (!id) return 'install folder unknown'; if (!p) return 'app name unknown';
  try {
    var o = Module.findGlobalExportByName('open'), w = Module.findGlobalExportByName('write'), c = Module.findGlobalExportByName('close');
    if (!o || !w || !c) return 'libc functions missing';
    var fd = new NativeFunction(o, 'int', ['pointer', 'int', 'int'])(Memory.allocUtf8String(p), 0x241, 0x180);   // O_WRONLY|O_CREAT|O_TRUNC, 0600
    if (fd < 0) return 'cannot create the marker';
    new NativeFunction(w, 'long', ['int', 'pointer', 'ulong'])(fd, Memory.allocUtf8String(id), id.length);
    new NativeFunction(c, 'int', ['int'])(fd);
    return readProc(p) === id ? '' : 'marker does not read back';
  } catch (e) { return String(e); }
}

function gbModule(){
  for (var i = 0; i < GIBBON_LIBS.length; i++) { var m = Process.findModuleByName(GIBBON_LIBS[i]); if (m && (i === 0 || m.size >= GIBBON_MIN_SIZE)) return m; }
  return null;
}
// The variable name in use at t, or null when this isn't the listener.
function gbVarAt(t){
  for (var i = 0; i < GIBBON_VARS.length; i++) { var w = GIBBON_VARS[i] + GIBBON_LISTENER; try { if (t.readCString(w.length) === w) return GIBBON_VARS[i]; } catch (e) {} }
  return null;
}
function gbFind(mod){
  for (var i = 0; i < GIBBON_VADDR_OFFS.length; i++) { var t = mod.base.add(GIBBON_VADDR_OFFS[i]); if (gbVarAt(t)) return t; }
  var parts = []; try { parts = mod.enumerateRanges('rw-'); } catch (e) {}   // the bootstrap JS sits in the writable data
  if (!parts.length) parts = [{ base: mod.base, size: mod.size }];
  for (var j = 0; j < parts.length; j++) {
    try {
      var hits = safeScanSync(parts[j].base, parts[j].size, pat(GIBBON_LISTENER.slice(0, 36)));
      for (var k = 0; k < hits.length; k++) for (var v = 0; v < GIBBON_VARS.length; v++) {
        var c = hits[k].address.sub(GIBBON_VARS[v].length); if (gbVarAt(c) === GIBBON_VARS[v]) return c;
      }
    } catch (e) {}
  }
  return null;
}

function patchGibbonBootstrap() {
  if (_gbDone) return;
  var now = Date.now(), gap = _gbPoll ? now - _gbPoll : 0; _gbPoll = now;
  var mod = gbModule();
  if (!mod) {   // not loaded yet: keep looking, but after a minute no longer hold the launch scans back
    var slow = now - KT0 >= GIBBON_WAIT_MS;
    if (slow && !_gbSlow) { _gbSlow = true; L('PATCH GIBBON: engine library not loaded yet, launch scans go ahead' + since()); }
    if (now - KT0 < 1800000) setTimeout(patchGibbonBootstrap, slow ? 1000 : 20);
    return;
  }
  if (!_gbSeen) { _gbSeen = now; _gbGap = gap; }
  var target = gbFind(mod);
  if (!target) {
    if (++_gbMiss < 5) { setTimeout(patchGibbonBootstrap, 50); return; }
    _gbDone = true; L('PATCH GIBBON: bootstrap code not recognised in ' + mod.name + ', saved scripts left as they are' + since()); return;
  }
  _gbDone = true;
  try {
    var id = gbInstallId(mod), mp = gbMarkerPath(id), fresh = gbNewInstall(id, mp), clear = HH_ENABLED || fresh, c100 = false;
    Memory.protect(target, 400, 'rw-');
    // Neutralize e.cache(100) in the uiLoaded handler that follows (offset 247-255 on the builds seen).
    var cIdx = target.readCString(350).indexOf(GIBBON_CACHE100_ANCHOR);
    if (cIdx !== -1) { target.add(cIdx).writeByteArray(bytesOf(GIBBON_CACHE100_REPL)); c100 = true; }
    if (clear) target.writeByteArray(bytesOf(gbRepl(gbVarAt(target))));
    // Nobody was looking for a while when the engine loaded: the bootstrap JS may already have run, so clear again next time.
    var late = _gbGap > 300, why = !fresh ? '' : late ? 'maybe too late, not checked for ' + _gbGap + ' ms' : gbRemember(id, mp);
    L('PATCH GIBBON: ' + (clear ? 'clearScriptCache armed' : 'saved scripts kept') + (c100 ? ' + e.cache(100) neutered' : ' (e.cache(100) not found)') +
      (fresh ? ' [first launch of this install' + (why ? ', clearing again next launch: ' + why : '') + ']' : '') +
      ' @' + target + ', ' + (Date.now() - _gbSeen) + ' ms after ' + mod.name + ' was seen' + since());
  } catch (e) { L('patchGibbonBootstrap write ERR: ' + e); }
}

// Slow TVs (#414, a 32-bit Philips/TPV on Android 11, 2026-12-29): one scan of memory took about 10 s there. V3 ran
// once at the top of a pass, just before Netflix's ad code had loaded, and only came round again after ten legacy and
// pause scans, so the ad kill landed at t+124.7 s. Now a pass that hasn't landed the kill looks for V3 again between
// those scans. Fast devices skip it: there the next pass is only a moment away.
var V3_PEEK_MS=3000, _launchV3Retry=false;
function v3Peek(){ if(masterDone||Date.now()-_v3last<V3_PEEK_MS) return; try{ patchV3(jsRanges()); }catch(e){} }

var tries=0, gibbonUp=false, killAt=0;
function apply(){ if(gbWait()){ setTimeout(apply,250); return; } if(hhYield()||adkDefer()){ setTimeout(apply,500); return; }
  if(rearmBusy){ setTimeout(apply,5000); return; }   // a REARM window owns the ad flags until it ends
  tries++; var pt0=Date.now(); var rs=rwRanges();
  // 'nrdp.gibbon' only has to be seen ONCE (was re-scanned on every pass).
  if(!gibbonUp){ var gp=pat('nrdp.gibbon');
    for(var i=0;i<rs.length&&!gibbonUp;i++){if(rs[i].size>128*1024*1024)continue;try{if(safeScanSync(rs[i].base,rs[i].size,gp).length)gibbonUp=true;}catch(e){}} }
  if(gibbonUp){
    // V3 re-anchor (#212/#232 re-minify): big-region aware, supersedes the legacy ad scans. Runs first;
    // once it lands (v3AdvDone && v3MasterDone) the legacy block below is skipped.
    if(!(v3AdvDone&&v3MasterDone)){ try{ patchV3(jsRanges()); }catch(e){} }
    // ...and every other copy of it (#370): Netflix may drop the copy V3 edited first and run another one.
    if(v3AdvDone&&v3MasterDone&&Date.now()-_v3SweepT>=V3_SWEEP_MS){ _v3SweepT=Date.now(); try{ v3SweepCopies('V3'); }catch(e){ L('V3 sweep ERR '+e); } }
    // MASTER supersedes A/A2/ADV/DAI on 13.0.1+ (see MASTER comment): once it landed, stop paying 5 full-heap
    // scans per pass for anchors that are known to scan-miss on this build.
    // v3Peek() goes back to V3 between those scans: see there.
    if(!masterDone){ var legacy=[patchA,patchA2,patchADV,function(r){ if(!advDone) patchADVw(r); },patchDAI,function(r){ patchMASTER(r); if(!masterDone) patchMASTERw(r); }];
      for(var li=0;li<legacy.length&&!masterDone;li++){ legacy[li](rs); v3Peek(); } }
    if(!pauseLanded()) patchB(rs);   // a route still missing after that is pauseRetry()'s job
    patchFP(rs);patchGAID(rs);patchCLCS(rs);}
  // Keep polling until applied. The ad-insertion source (ADV/DAI) and prepareAdBreakStates (A)
  // can load LATER than the pause module (B) — sometimes only once playback is exercised — so we
  // must NOT give up early. WRITE-ONCE per patch (done guards) — not a re-patch loop.
  var killed=(aDone||a2Done||masterDone);
  if(killed&&!killAt)killAt=Date.now();
  var fpOk=(!FP_ENABLED||fpDone);
  var gaidOk=(!GAID_ENABLED||gaidDone);
  var hhOk=(!HH_ENABLED||hhDone);
  if(killed&&pauseLanded()&&fpOk&&gaidOk&&hhOk){ L('apply DONE: A='+aDone+' A2='+a2Done+' ADV='+advDone+' DAI='+daiDone+' MASTER='+masterDone+'(m1='+m1Done+',m2='+m2Done+') B='+bDone+' B-PAGE='+bpDone+' FP='+(FP_ENABLED?fpDone:'off')+' GAID='+(GAID_ENABLED?gaidDone:'off')+' HH='+(HH_ENABLED?hhDone:'off')+' tries='+tries); return; }
  if(tries%15===0) L('apply waiting: A='+aDone+' A2='+a2Done+' ADV='+advDone+' DAI='+daiDone+' MASTER='+masterDone+'(m1='+m1Done+',m2='+m2Done+') B='+bDone+' B-PAGE='+bpDone+' HH='+(HH_ENABLED?hhDone:'off')+' tries='+tries);
  var now=Date.now();
  // Bounded hunt: after the kill landed we only look for optional leftovers (pause-ad B ...) for POST_KILL_MAX_MS.
  if(killed&&(now-killAt)>POST_KILL_MAX_MS){ L('apply STOP: kill landed, optional leftovers not found in '+Math.round(POST_KILL_MAX_MS/60000)+' min (B='+bDone+' B-PAGE='+bpDone+') tries='+tries+' — scanning stopped'); return; }
  if(!killed&&(now-T0)>NEVER_KILLED_MAX_MS){ L('apply STOP: no ad-kill anchor matched in '+Math.round(NEVER_KILLED_MAX_MS/60000)+' min tries='+tries); return; }
  // Adaptive back-off: a pass over the whole heap can take several seconds on a TV SoC. Fast only during the
  // launch race-win window; afterwards wait >= 3x the pass duration once killed (<=25% duty), >= 1x before.
  var dur=Date.now()-pt0;
  var base=(!killed&&(now-T0)<FAST_WINDOW_MS)?FAST_POLL_MS:SLOW_POLL_MS;
  setTimeout(apply, Math.max(base, dur*(killed?3:1)));
}

// ---------- (REARM) re-apply the ad kill when Netflix rebuilds its ad code in the same process (#370) ----------
// Every edit above is made once per COPY of Netflix's JavaScript, and after `apply DONE` nothing scans again.
// On Fire TV the clone survives sleep for a day or more. #370's logs (4K Max AFTKA, Fire OS 7, 1.62.4) show
// pre-rolls in a process patched ~23 h earlier (verify=OK, no restart, no new `killads ready`) right after
// the TV woke, while fresh processes were ad-free; #254 (onn) reads the same: "ads the next day, force stop
// fixes it". The leading explanation is that Netflix rebuilds its JS inside the process when it resumes, so
// the live ad code is a fresh, unpatched copy. REARM watches for that cheaply and re-runs what had landed:
//  - wake: a WAKE_TICK_MS timer that fires > WAKE_GAP_MS late (wall clock) means the process was suspended;
//  - sentinel: every SENTINEL_MS the bytes written at the last landing are re-read (through the kernel copy
//    on Amazon ARM32, so a freed page is an error value, not a fault); if they changed, that copy is gone;
//  - periodic (from #369): every SCAN_EVERY_MS a read-only scan looks for an UNPATCHED copy of a family that
//    landed. It covers a rebuild while the TV is awake that leaves the patched copy in memory, which the two
//    triggers above can't see (coffey, onn 4K Plus: ads back in a clone process alive ~41 h; #369).
// A trigger opens a window that clears the ad flags and re-runs only the families that had landed (V3,
// MASTER/MASTERw, A, A2, ADV/ADVw, DAI, B, B-PAGE). Their search tokens no longer match a copy we already edited,
// so every hit is unpatched code. After a landing, one more sweep looks for a second unpatched copy (V3
// edits the first hit only). If nothing is found within REARM_WINDOW_MS the previous state is restored:
// the patched copy is still the live one. Both outcomes are logged (`REARM #n: ...`), so a device log
// tells the two explanations apart. Cost: at most one window of launch-like scans per trigger; between
// triggers, a timestamp compare every 5 s, a few small reads every 15 s, and the periodic scan (~5 s on an
// onn 4K Plus every 5 min; every 15 min on Amazon, where every scan goes through the slower kernel copy).
var REARM_ENABLED=true;
var WAKE_TICK_MS=5000, WAKE_GAP_MS=60000, SENTINEL_MS=15000;
var REARM_WINDOW_MS=3*60*1000;          // nothing unpatched by then: the patched copy is still the live one
var REARM_CONFIRMED_MAX_MS=30*60*1000;  // unpatched code was found: keep hunting the families still missing
var rearmBusy=false, rearmN=0, rearmT=0, rearmPlan=null, rearmSaved=null, rearmFound=false, rearmChecked=false, _rearmPass=0;
var rearmPause=false;   // this window has looked for the pause route that never landed
var sentinels=[], _sentKey='', _sentLast=0, _wdLast=0, _sentBuf=null;
function secs(ms){ return (ms/1000).toFixed(1)+' s'; }
// Bytes at addr as a latin1 string, or null if unreadable. On Amazon ARM32 only the kernel reader is used: a
// patched page may have been freed, and a direct read fault is what crashes those Sticks (#317).
function readSite(addr,n){
  if(scanMode==='snapshot'){
    if(!kernelRead||n>128) return null;
    if(!_sentBuf) _sentBuf=Memory.alloc(128);
    var got=-1; try{ got=kernelRead(_sentBuf,addr,n); }catch(e){ return null; }
    if(got!==n) return null;
    addr=_sentBuf;
  }
  try{ var b=new Uint8Array(addr.readByteArray(n)), s=''; for(var i=0;i<n;i++) s+=String.fromCharCode(b[i]); return s; }
  catch(e){ return null; }
}
function sentinelKey(){ return [v3AdvDone&&v3AdvSite, v3M2Done&&v3M2Site, v3MasterDone&&v3M1Site, bDone&&bSite, bpDone&&bpSite, v3Copies.length].join(','); }
// Record what the last landing wrote. Without a fault-free reader (Amazon, kernel reader unavailable) there
// are no sentinels and only the wake trigger runs.
function noteSentinels(){
  _sentKey=sentinelKey(); sentinels=[];
  if(scanMode==='snapshot'&&!kernelRead) return;
  var want=[];
  if(v3AdvDone&&v3AdvSite) want.push(['V3-ADV',v3AdvSite.add(19),8]);
  if(v3M2Done&&v3M2Site) want.push(['V3-M2',v3M2Site,46]);
  if(v3MasterDone&&v3M1Site) want.push(['V3-M1',v3M1Site,1]);
  if(bDone&&bSite) want.push(['B',bSite,B_NEW.length]);
  if(bpDone&&bpSite) want.push(['B-PAGE',bpSite,BP_NEW.length]);
  for(var i=0;i<want.length;i++){ var x=readSite(want[i][1],want[i][2]); if(x!==null) sentinels.push({lbl:want[i][0],a:want[i][1],x:x}); }
  // Earlier patched copies (#370): keep watching each while it still holds our edit; drop it once it is gone.
  var keep=[], gone=[];
  for(var j=0;j<v3Copies.length;j++){ var c=v3Copies[j];
    if(c.x===undefined){ c.x=readSite(c.a,c.n); }
    if(c.x!==null&&readSite(c.a,c.n)===c.x){ keep.push(c); sentinels.push({lbl:c.lbl,a:c.a,x:c.x}); } else gone.push(c.lbl); }
  if(gone.length) L('REARM: earlier patched copy no longer in memory, stopped watching '+gone.join('+'));
  v3Copies=keep; _sentKey=sentinelKey();
}
function badSentinels(){ var bad=[]; for(var i=0;i<sentinels.length;i++){ var s=sentinels[i]; if(readSite(s.a,s.x.length)!==s.x) bad.push(s.lbl); } return bad; }
function sentinelSummary(){ if(!sentinels.length) return 'patched-copy check off';
  var bad=badSentinels(); return 'patched copy intact '+(sentinels.length-bad.length)+'/'+sentinels.length+(bad.length?' (changed: '+bad.join('+')+')':''); }
// The ad-kill state REARM clears, restores or partly resets.
function adState(){ return {aDone:aDone,a2Done:a2Done,advDone:advDone,advwDone:advwDone,daiDone:daiDone,m1Done:m1Done,m2Done:m2Done,
  masterDone:masterDone,mwDone:mwDone,bDone:bDone,bSite:bSite,bpDone:bpDone,bpSite:bpSite,v3AdvDone:v3AdvDone,v3MasterDone:v3MasterDone,v3M2Done:v3M2Done,
  v3Waited:v3Waited,v3AdvSite:v3AdvSite,v3M2Site:v3M2Site,v3M1Site:v3M1Site,v3M1Cond:v3M1Cond,v3FnArg:v3FnArg,v3AccVar:v3AccVar}; }
function setAdState(s){ aDone=s.aDone;a2Done=s.a2Done;advDone=s.advDone;advwDone=s.advwDone;daiDone=s.daiDone;m1Done=s.m1Done;m2Done=s.m2Done;
  masterDone=s.masterDone;mwDone=s.mwDone;bDone=s.bDone;bSite=s.bSite;bpDone=s.bpDone;bpSite=s.bpSite;v3AdvDone=s.v3AdvDone;v3MasterDone=s.v3MasterDone;v3M2Done=s.v3M2Done;
  v3Waited=s.v3Waited;v3AdvSite=s.v3AdvSite;v3M2Site=s.v3M2Site;v3M1Site=s.v3M1Site;v3M1Cond=s.v3M1Cond;v3FnArg=s.v3FnArg;v3AccVar=s.v3AccVar;
  _v3last=0; }
var AD_CLEAR={aDone:false,a2Done:false,advDone:false,advwDone:false,daiDone:false,m1Done:false,m2Done:false,masterDone:false,mwDone:false,
  bDone:false,bSite:null,bpDone:false,bpSite:null,v3AdvDone:false,v3MasterDone:false,v3M2Done:false,v3Waited:false,v3AdvSite:null,v3M2Site:null,v3M1Site:null,
  v3M1Cond:null,v3FnArg:null,v3AccVar:null};
// Clear only V3's state (and the shared flags V3 sets) so patchV3 starts over on another copy.
function v3Clear(){ var s=adState();
  s.v3AdvDone=s.v3MasterDone=s.v3M2Done=s.v3Waited=s.masterDone=s.mwDone=s.advwDone=false;
  s.v3AdvSite=s.v3M2Site=s.v3M1Site=s.v3M1Cond=s.v3FnArg=s.v3AccVar=null; setAdState(s); }
// Families that had landed, keyed by the names the PATCH lines use.
function planNow(){ return {'V3-ADV':v3AdvDone,'V3-MASTER':v3MasterDone,'MASTER':m1Done&&m2Done&&!mwDone,'MASTERw':mwDone&&!v3MasterDone,
  'A':aDone,'A2':a2Done,'ADV':advDone,'ADVw':advwDone&&!v3AdvDone,'DAI':daiDone,'B':bDone,'B-PAGE':bpDone}; }
function famDone(k){ switch(k){
  case 'V3-ADV': return v3AdvDone; case 'V3-MASTER': return v3MasterDone; case 'MASTER': case 'MASTERw': return masterDone;
  case 'A': return aDone; case 'A2': return a2Done; case 'ADV': return advDone; case 'ADVw': return advwDone;
  case 'DAI': return daiDone; case 'B': return bDone; case 'B-PAGE': return bpDone; } return true; }
// Families that have landed in this process: the current flags plus every family an earlier window planned.
function landedPlan(){ var p=planNow(), k; if(rearmPlan) for(k in rearmPlan) p[k]=p[k]||rearmPlan[k]; return p; }
function famList(p,landed){ var out=[]; for(var k in p) if(p[k]&&famDone(k)===landed) out.push(k); return out; }
function rearmEverLanded(){ return !!(rearmPlan||masterDone||aDone||a2Done||advDone||daiDone); }
function rearm(reason){ if(!REARM_ENABLED) return;
  var now=Date.now();
  if(rearmBusy){ rearmT=now; L('REARM #'+rearmN+': '+reason+' — window restarted'); return; }
  rearmN++;
  var p=landedPlan();   // a family once landed stays in the plan
  rearmPlan=p; rearmSaved=adState();
  var st=sentinelSummary();
  setAdState(AD_CLEAR); rearmBusy=true; rearmT=now; rearmFound=false; rearmChecked=false; rearmPause=false; _rearmPass=0;
  L('REARM #'+rearmN+': '+reason+'; '+st+'; re-checking '+famList(p,false).join('+')+' for up to '+secs(REARM_WINDOW_MS)+since());
  setTimeout(rearmPass,0);
}
// Fields each family owns in adState(), for putting back a family the window never found unpatched.
var FAM_FIELDS={'V3':['v3AdvDone','v3MasterDone','v3M2Done','v3Waited','v3AdvSite','v3M2Site','v3M1Site','v3M1Cond','v3FnArg','v3AccVar','masterDone','mwDone','advwDone'],
  'MASTER':['masterDone','mwDone','m1Done','m2Done'],'MASTERw':['masterDone','mwDone'],'A':['aDone'],'A2':['a2Done'],'ADV':['advDone'],
  'ADVw':['advwDone'],'DAI':['daiDone'],'B':['bDone','bSite'],'B-PAGE':['bpDone','bpSite']};
// A window that found SOME unpatched code (say B in a late copy) but not the rest: for the families it never
// found, the earlier patched copy is still the live one, so their saved state comes back (and their sentinels
// with it). Without this the ad-kill flags stayed false after the window and the main copy went unwatched.
function rearmKeepMissing(miss){ if(!miss.length||!rearmSaved) return;
  var s=adState(), back=[], v3=false, i, f, fam;
  for(i=0;i<miss.length;i++){ fam=(miss[i]==='V3-ADV'||miss[i]==='V3-MASTER')?'V3':miss[i];
    if(fam==='V3'){ if(v3) continue; v3=true; if(v3AdvDone||v3MasterDone) continue; }   // V3 is one copy's set of sites
    f=FAM_FIELDS[fam]; if(!f) continue;
    for(var k=0;k<f.length;k++){ var n=f[k]; if(typeof s[n]==='boolean') s[n]=s[n]||rearmSaved[n]; else if(s[n]==null) s[n]=rearmSaved[n]; }
    back.push(fam); }
  if(back.length){ setAdState(s); L('REARM #'+rearmN+': kept the earlier patch for '+back.join('+')+' (no unpatched copy of it found)'); } }
function rearmEnd(msg){ rearmBusy=false; L('REARM #'+rearmN+': '+msg+' (passes='+_rearmPass+')'+since()); noteSentinels(); _scanLast=Date.now();
  pauseLate('after REARM #'+rearmN);
  if(v3AdvDone&&v3MasterDone) followStart('after REARM #'+rearmN); }
function rearmPass(){ if(!rearmBusy) return;
  if(hhYield()||adkDefer()){ setTimeout(rearmPass,1000); return; }
  var t0=Date.now(), p=rearmPlan, el=t0-rearmT, rs=null, v3=p['V3-ADV']||p['V3-MASTER']; _rearmPass++;
  function R(){ return rs||(rs=rwRanges()); }
  try{
    if((p['V3-ADV']&&!v3AdvDone)||(p['V3-MASTER']&&!v3MasterDone)) patchV3(jsRanges());
    else if(v3&&!rearmChecked){ rearmChecked=true;   // V3 edits the first hit only: patch every other copy too
      v3SweepCopies('REARM #'+rearmN); }
    if((p['MASTER']||p['MASTERw'])&&!masterDone){ if(p['MASTER']) patchMASTER(R()); if(!masterDone&&p['MASTERw']) patchMASTERw(R()); }
    if(p['A']) patchA(R()); if(p['A2']) patchA2(R()); if(p['ADV']) patchADV(R()); if(p['ADVw']) patchADVw(R());
    if(p['DAI']) patchDAI(R()); if((p['B']&&!bDone)||(p['B-PAGE']&&!bpDone)) patchB(R(),p);
    // Both pause routes sit in one script, so a rebuilt copy of one usually brings the other: look once, right now.
    if(!rearmPause&&pauseLanded()){ rearmPause=true; pauseLate('REARM #'+rearmN); }
  }catch(e){ L('REARM pass ERR '+e); }
  var got=famList(p,true), miss=famList(p,false), now=Date.now();
  if(got.length&&!rearmFound){ rearmFound=true; L('REARM #'+rearmN+': unpatched ad code found and patched after '+secs(now-rearmT)+' ('+got.join('+')+')'); }
  if(!miss.length&&(!v3||rearmChecked)){ rearmEnd('ad kill re-applied ('+got.join('+')+') after '+secs(now-rearmT)); return; }
  if(!rearmFound&&el>=REARM_WINDOW_MS){ var st=sentinelSummary(); setAdState(rearmSaved);
    rearmEnd('no unpatched ad code in '+secs(REARM_WINDOW_MS)+'; the patched copy is still the live one ('+st+')'); return; }
  if(rearmFound&&el>=REARM_CONFIRMED_MAX_MS){ rearmKeepMissing(miss); rearmEnd('stopped after '+secs(el)+'; still missing: '+miss.join('+')); return; }
  var dur=now-t0, early=el<60000;
  setTimeout(rearmPass, Math.max(early?2000:(rearmFound?60000:20000), dur*(early?2:3)));
}
// Periodic check (from #369). Read-only: a patched site no longer matches its own anchor, so any hit is a fresh,
// unpatched copy, and the test on it mirrors what that family's patcher checks before writing. A hit opens a
// REARM window, which does the writing. Covers the families current builds land (V3, B, B-PAGE) plus the exact legacy
// anchors (ADV, MASTER, A2); A, DAI and the wildcard fallbacks are re-checked only by the wake and sentinel
// triggers. Reads go through readSite, so on Amazon ARM32 they use only the kernel reader (#317). Periodic
// re-arms are spaced SCAN_REARM_MIN_MS apart and capped at SCAN_REARM_MAX per process; at the cap only this
// check stops. The wake and sentinel triggers are not capped: each needs a real wake or a changed patched site.
var SCAN_FIRST_MS=5*60*1000, SCAN_EVERY_MS=5*60*1000, SCAN_EVERY_AMAZON_MS=15*60*1000, SCAN_LOG_MS=30*60*1000;
var SCAN_REARM_MIN_MS=10*60*1000, SCAN_REARM_MAX=12;
var _scanLast=0, _scanN=0, _scanLogT=0, _scanRearms=0, _scanRearmT=0, _scanOff=false;
function scanEvery(){ return scanMode==='snapshot'?SCAN_EVERY_AMAZON_MS:SCAN_EVERY_MS; }
function freshCopy(p){ var js=jsRanges(), a;
  function rx(re,back){ return function(x){ var b=back?x.sub(back):x, c=readSite(b,90); return (c&&re.test(c))?b:null; }; }
  function at(off,want){ return function(x){ return readSite(x.add(off),want.length)===want?x:null; }; }
  if(p['V3-ADV']&&(a=v3Find(js,V3_ADV_TOKEN,rx(V3_ADV_RE,0)))) return 'V3-ADV@'+a;
  if(p['V3-MASTER']&&(a=v3Find(js,V3_M2_TOKEN,rx(V3_M2_RE,14)))) return 'V3-M2@'+a;
  if(p['ADV']&&(a=v3Find(js,pat(ADV_ANCHOR),at(ADV_OFF,ADV_EXP)))) return 'ADV@'+a;
  if(p['MASTER']&&(a=v3Find(js,pat(M1_ANCHOR),at(M1_OFF,M1_EXP)))) return 'M1@'+a;
  if(p['A2']&&(a=v3Find(js,pat(A2_ANCHOR),at(A2_OFF,A2_EXP)))) return 'A2@'+a;
  if(p['B']&&(a=v3Find(js,B_TOKEN,function(x){ return bUnpatched(x,readSite)?x:null; }))) return 'B@'+a;
  if(p['B-PAGE']&&(a=v3Find(js,BP_TOKEN,function(x){ return bpUnpatched(x,readSite)?x:null; }))) return 'B-PAGE@'+a;
  return null; }
function periodicCheck(now){
  if(_scanOff) return;
  if(now-(_scanLast||KT0)<(_scanLast?scanEvery():SCAN_FIRST_MS)) return;
  if(hhYield()||adkDefer()) return;   // next tick
  if(scanMode==='snapshot'&&!kernelRead){ _scanOff=true; L('REARM check off: no fault-free reader on this device (wake and sentinel triggers stay on)'); return; }
  _scanLast=now; _scanN++;
  pauseLate('REARM check');   // a pause route that never landed is not in landedPlan(), so freshCopy() won't look for it
  var hit=null; try{ hit=freshCopy(landedPlan()); }catch(e){ L('REARM check ERR '+e); }
  var t1=Date.now(); _wdLast=t1;   // the scan's own run time is not a wake gap
  if(!hit){
    if(_scanN===1||t1-_scanLogT>=SCAN_LOG_MS){ _scanLogT=t1;
      L('REARM check ok: no unpatched ad code (check '+_scanN+', '+(t1-now)+' ms, every '+secs(scanEvery())+', periodic re-arms='+_scanRearms+')'+since()); }
    return; }
  if(_scanRearms>=SCAN_REARM_MAX){ _scanOff=true;
    L('REARM check: unpatched '+hit+', but the periodic re-arm cap ('+SCAN_REARM_MAX+') is reached; periodic check stopped (wake and sentinel triggers stay on)'); return; }
  if(_scanRearmT&&t1-_scanRearmT<SCAN_REARM_MIN_MS){
    L('REARM check: unpatched '+hit+'; re-arm deferred (last periodic one '+secs(t1-_scanRearmT)+' ago)'); return; }
  _scanRearms++; _scanRearmT=t1;
  rearm('periodic check: unpatched '+hit+' ('+_scanRearms+'/'+SCAN_REARM_MAX+')');
}
// Follow-up sweep (#370, Dec 10 initial log). In that process copy 1 was patched at t+32 s, dropped, and
// its replacement re-patched by REARM #1 at t+52 s; `apply DONE` followed at t+61 s and nothing scanned again
// until the periodic check at +5 min. A pre-roll still played at the first title, ~2.4 min after launch,
// most likely from a further copy Netflix built after the launch passes stopped (the household module is known
// to be re-evaluated on PLAY, see the HH section). So for FOLLOW_MS after the kill first lands, and again after
// every REARM window, a read-only check every FOLLOW_EVERY_MS looks for an unpatched V3 copy (reads through
// readSite, so only the kernel reader on Amazon ARM32) and, on a hit, patches every unpatched copy in place
// with v3SweepCopies. The patched copies stay as they are, so no flags are cleared and no window is opened.
var FOLLOW_MS=10*60*1000, FOLLOW_EVERY_MS=15000, FOLLOW_EVERY_AMAZON_MS=30000;
var _followUntil=0, _followLast=0, _followN=0, _followHits=0, _followOn=false;
// Off on Amazon ARM32 (#376). There every check copies memory through the kernel reader (about 2 GB over a
// follow-up window on a 4K Max), and all three AFTKA aborts came inside that window, about 5 s after playback
// started, with free memory briefly negative. forumaster's A/B on the same stick (2026-12-20): with the
// follow-up off, 0 aborts and 0 pre-rolls in 5 plays started inside what had been the window. The wake,
// sentinel and 15 min periodic checks stay on there. Other devices keep the follow-up.
var FOLLOW_ON_AMAZON=false, _followSkipLogged=false;
function followEvery(){ return scanMode==='snapshot'?FOLLOW_EVERY_AMAZON_MS:FOLLOW_EVERY_MS; }
function followStart(why){ if(!REARM_ENABLED) return;
  if(scanMode==='snapshot'&&!FOLLOW_ON_AMAZON){ _followUntil=Date.now()+FOLLOW_MS;   // set, so the watchdog doesn't ask again
    if(!_followSkipLogged){ _followSkipLogged=true;
      L('V3 follow-up: off on Amazon ARM32 (#376: its scans at playback start preceded the aborts there; wake, sentinel and periodic checks stay on; '+why+')'+since()); }
    return; }
  _followUntil=Date.now()+FOLLOW_MS; _followLast=Date.now();
  if(!_followOn){ _followOn=true; _followN=0; _followHits=0;
    L('V3 follow-up: checking for a further copy of the ad code every '+secs(followEvery())+' for '+secs(FOLLOW_MS)+' ('+why+')'+since()); } }
function followCheck(now){
  if(!_followOn) return false;
  if(now>=_followUntil){ _followOn=false;
    L('V3 follow-up: done ('+_followN+' checks, '+_followHits+' further cop'+(_followHits===1?'y':'ies')+' patched)'+since()); return false; }
  if(now-_followLast<followEvery()||!(v3AdvDone&&v3MasterDone)) return false;
  if(hhYield()||adkDefer()) return false;
  if(scanMode==='snapshot'&&!kernelRead) return false;
  _followLast=now; _followN++;
  var hit=null; try{ hit=v3Find(jsRanges(), V3_ADV_TOKEN, function(x){ var c=readSite(x,90); return (c&&V3_ADV_RE.test(c))?x:null; }); }catch(e){ L('V3 follow-up ERR '+e); }
  var n=0;
  if(hit){ try{ n=v3SweepCopies('V3 follow-up'); }catch(e){ L('V3 follow-up ERR '+e); } _followHits+=n; if(n) noteSentinels(); }
  _wdLast=Date.now();   // the scan's own run time is not a wake gap
  return true; }
// Pause-route retry (#414). Netflix has two pause-ad routes (see the pause patch section). When only one has landed,
// the other's code may simply not be loaded yet. So at a few fixed times after the ad kill and the first route are
// in, one read-only scan looks for the missing route, and a hit is patched in place: no flags are cleared and no
// REARM window opens. Two scans on Amazon ARM32, where scanning around playback start is what preceded the #376
// aborts. After that the foreground and periodic checks keep looking, one scan each, as they did before.
// A REARM window can stay open for 30 min, so the looks go on during it, and the window itself looks once when it
// patches a rebuilt copy of the other route. 1.73.1 did neither: on a Cube, `B` sat unpatched next to a patched B-PAGE
// until the window closed at t+1876 s (willster78, #414). A route found during a window is written to the state that
// window restores, not to its plan: in the plan it would count as a find and stretch a 3 min window to 30.
var PAUSE_RETRY_S=[10,20,40,60,90,120,180,240], PAUSE_RETRY_AMAZON_S=[30,90];
var _prT=0, _prN=0, _prOff=false;
// The route that has never landed in this process, or null (both have, or neither: then apply() is still looking).
function pauseMissing(){ var p=landedPlan(); return p['B']===p['B-PAGE']?null:(p['B']?'B-PAGE':'B'); }
function pauseLate(tag){ var miss=pauseMissing(), only={}; if(!miss||(scanMode==='snapshot'&&!kernelRead)) return false;
  var page=miss==='B-PAGE', un=page?bpUnpatched:bUnpatched;
  try{ var at=v3Find(jsRanges(), page?BP_TOKEN:B_TOKEN, function(x){ return un(x,readSite)?x:null; });
    if(!at) return false;
    L(tag+': '+miss+' code showed up after the other pause route had landed, patching it now');
    only[miss]=true; patchB(rwRanges(),only); }catch(e){ L(tag+': pause route ERR '+e); }
  if(!famDone(miss)) return false;
  if(rearmBusy){ if(page){ rearmSaved.bpDone=true; rearmSaved.bpSite=bpSite; } else { rearmSaved.bDone=true; rearmSaved.bSite=bSite; } }
  else noteSentinels();   // a window records them when it ends
  return true; }
function pauseRetry(now){
  if(_prOff||hhYield()) return false;
  var p=landedPlan(); if(!p['B']&&!p['B-PAGE']) return false;   // the plan, not the flags: a window clears those
  var miss=pauseMissing(); if(!miss){ _prOff=true; return false; }
  var at=scanMode==='snapshot'?PAUSE_RETRY_AMAZON_S:PAUSE_RETRY_S;
  if(!_prT){ _prT=now; L('pause retry: '+miss+' not found yet, looking again '+at.join(', ')+' s from now'+since()); return false; }
  var el=now-_prT; if(el<at[_prN]*1000) return false;
  while(_prN<at.length&&el>=at[_prN]*1000) _prN++;   // overdue times collapse into one scan
  var got=pauseLate('pause retry');
  if(got||_prN>=at.length){ _prOff=true; if(!got) L('pause retry: no '+miss+' code found; the foreground and periodic checks keep looking'+since()); }
  _wdLast=Date.now();   // the scan's own run time is not a wake gap
  return true; }
// Foreground trigger (#414). The wake trigger needs the process to be SUSPENDED: a 5 s timer firing over a
// minute late. A Fire TV Cube stays awake in standby (always-listening mic), so its timers keep ticking, no
// gap is ever seen, and after a 3 h standby the first title played a pre-roll in the same, once-patched
// process; until the next periodic check (15 min on Amazon) nothing looked. So the watchdog also tracks
// whether Netflix is the top app: Android moves the top app into the `top-app` cpuset only while the device
// is awake, so /proc/self/cpuset flips back to it on screen-on and when Netflix is reopened
// (/proc/self/oom_score_adj == 0 is the fallback where cpusets are missing). Coming back after at least
// FG_AWAY_MS away runs ONE read-only check for unpatched ad code (the periodic check's freshCopy, ~4 s on a
// 4K Max) and opens a REARM window only on a hit. A full window would scan for minutes right as playback
// starts, the moment the #376 aborts came on Amazon ARM32. Shorter trips (Home and back) only log.
// Cost: two small /proc reads every 5 s, plus one check per return.
var FG_ENABLED=true, FG_AWAY_MS=10*60*1000;
var _fg=null, _fgAwayT=0, _fgOff=false, _fgSrc='', _proc=null;
function readProc(path){
  try{
    if(!_proc){ var o=Module.findGlobalExportByName('open'), r=Module.findGlobalExportByName('read'), c=Module.findGlobalExportByName('close');
      if(!o||!r||!c) return null;
      _proc={open:new NativeFunction(o,'int',['pointer','int']), read:new NativeFunction(r,'long',['int','pointer','ulong']),
        close:new NativeFunction(c,'int',['int']), buf:Memory.alloc(128), paths:{}}; }
    var pp=_proc.paths[path]||(_proc.paths[path]=Memory.allocUtf8String(path));
    var fd=_proc.open(pp,0); if(fd<0) return null;
    var n=Number(_proc.read(fd,_proc.buf,127)); _proc.close(fd);
    return n>0?_proc.buf.readCString(n):null;
  }catch(e){ return null; }
}
// true = top app, false = not, null = unknown (neither file readable).
function fgNow(){
  var c=readProc('/proc/self/cpuset'); if(c!==null&&c.indexOf('/')>=0){ _fgSrc='cpuset'; return c.indexOf('top-app')>=0; }
  var o=readProc('/proc/self/oom_score_adj'); if(o!==null&&/^-?\d+/.test(o)){ _fgSrc='oom_score_adj'; return parseInt(o,10)<=0; }
  return null; }
// Returns how long Netflix was away when it has just come back to the top after FG_AWAY_MS or more, else 0.
function fgCheck(now){
  if(!FG_ENABLED||_fgOff) return 0;
  var fg=fgNow();
  if(fg===null){ _fgOff=true; L('FG trigger off: neither /proc/self/cpuset nor oom_score_adj is readable'); return 0; }
  if(_fg===null){ _fg=fg; _fgAwayT=fg?0:now; L('FG trigger armed ('+_fgSrc+'): Netflix is '+(fg?'':'not ')+'the top app; re-check after '+secs(FG_AWAY_MS)+' away'+since()); return 0; }
  if(fg===_fg) return 0;
  _fg=fg;
  if(!fg){ _fgAwayT=now; L('FG: Netflix left the top ('+_fgSrc+')'+since()); return 0; }
  var away=now-_fgAwayT; L('FG: Netflix back on top after '+secs(away)+' ('+_fgSrc+')'+since());
  return away>=FG_AWAY_MS?away:0; }
// The watchdog: wake gap first (even mid-window, it restarts the window), then the sentinel reads, then the
// periodic check.
function wakeWatch(){ var now=Date.now(), gap=_wdLast?now-_wdLast:0; _wdLast=now;
  setTimeout(wakeWatch,WAKE_TICK_MS);
  var back=fgCheck(now);   // tracked from the start, so the time away is right
  if(!rearmEverLanded()) return;
  if(gap>WAKE_GAP_MS){ rearm('wake: '+secs(gap)+' between '+secs(WAKE_TICK_MS)+' ticks (process was suspended)'); return; }
  if(back&&!rearmBusy){ pauseLate('FG check'); var hit=null; try{ hit=freshCopy(landedPlan()); }catch(e){ L('FG check ERR '+e); }
    var t1=Date.now(); _wdLast=t1;   // the check's own run time is not a wake gap
    if(hit){ rearm('foreground: unpatched '+hit+' after '+secs(back)+' away (#414)'); return; }
    L('FG check ok: no unpatched ad code after '+secs(back)+' away ('+(t1-now)+' ms)'+since()); return; }
  if(rearmBusy){ pauseRetry(now); return; }
  if(!_followUntil&&v3AdvDone&&v3MasterDone) followStart('ad kill landed');
  if(sentinelKey()!==_sentKey){ noteSentinels(); _sentLast=now; return; }
  if(sentinels.length&&now-_sentLast>=SENTINEL_MS){ _sentLast=now;
    var bad=badSentinels(); if(bad.length){ rearm('patched '+bad.join('+')+' no longer in memory'); return; } }
  if(followCheck(now)) return;
  if(pauseRetry(now)) return;
  periodicCheck(now);
}

// ---------- monitor (read-only) ----------
var KILLMARK=pat('__adkill'),REALPOD=pat('ads":[{'),DISPAD=pat('displayAd":{'),BM=pat('"bookmark":');
function readNumAfter(addr,skip){ try{var s=addr.add(skip).readCString(14);var m=/^([0-9]{1,12})/.exec(s);return m?parseInt(m[1],10):-1;}catch(e){return -1;} }
var cyc=0;
function observe(){ if(hhYield()||adkDefer()){ setTimeout(observe,1000); return; } cyc++;
  var rs=rwRanges();var kill=0,real=0,disp=0;var bset={};
  for(var i=0;i<rs.length;i++){var r=rs[i];if(r.size>64*1024*1024||r.size<256)continue;
    try{ kill+=safeScanSync(r.base,r.size,KILLMARK).length; real+=safeScanSync(r.base,r.size,REALPOD).length; disp+=safeScanSync(r.base,r.size,DISPAD).length;
      var bh=safeScanSync(r.base,r.size,BM); for(var k=0;k<bh.length&&k<40;k++){var v=readNumAfter(bh[k].address,11);if(v>0)bset[v]=1;}
    }catch(e){}
  }
  var bks=Object.keys(bset).map(Number).sort(function(a,b){return b-a}).slice(0,6);
  var tag=(kill>1?'  <<<MANIFEST-KILL':'')+(disp>0?'  <<<server-pauseAd(x'+disp+')':'')+(real>0?'  <<<rawRealPod(x'+real+')':'');
  // Drift alarm: raw pods present but nothing killed -> report which anchors installed so we can tell
  // string-drift (MASTER=0: anchor scan-missed) from semantic-drift (MASTER=1: matched but ineffective).
  if(real>0 && kill===0){ tag+='  <<<DRIFT[A='+(aDone?1:0)+' A2='+(a2Done?1:0)+' ADV='+(advDone?1:0)+' DAI='+(daiDone?1:0)+' MASTER='+(masterDone?1:0)+(mwDone?'w':'')+']'; }
  L('OBS'+cyc+': KILLMARK='+kill+' rawRealPods='+real+' rawDisplayAd='+disp+' bookmarks='+JSON.stringify(bks)+tag);
  if(cyc<560) setTimeout(observe,3000);   // ~28 min coverage
}

L('killads ready [stability build: scan budget + device-range filter, monitor '+(OBSERVE_ENABLED?'ON':'OFF')+'] (A/A2/ADV/DAI/MASTER ad-kill + B pause, single-shot per copy, REARM '+(REARM_ENABLED?'ON':'OFF')+')');
setTimeout(patchGibbonBootstrap,0);   // first: it has to land before Netflix's bootstrap JS runs
setTimeout(apply,5000);
if(OBSERVE_ENABLED) setTimeout(observe,9000);
// ANCHOR MAP (drift self-detection) — periodic at-a-glance hook state on its OWN timer, so the summary
// ALWAYS appears (apply()'s DONE line is gated on the whole loop completing and can be missed on some
// builds — reported on 1.36.0). Shows which anchors installed and whether MASTER/ADV used the wildcard
// fallback ('w'). ~8 snapshots over ~2.5 min covers the appboot settle window.
var _amN=0;
function anchorMap(){ _amN++;
  L('ANCHOR MAP: A='+(aDone?1:0)+' A2='+(a2Done?1:0)+' ADV='+(advDone?1:(advwDone?'w':0))+' DAI='+(daiDone?1:0)+' MASTER='+(masterDone?(mwDone?'1w':1):0)+' B='+(bDone?1:0)+' B-PAGE='+(bpDone?1:0)+' FP='+(FP_ENABLED?(fpDone?1:0):'off')+' GAID='+(GAID_ENABLED?(gaidDone?1:0):'off')+' HH='+(HH_ENABLED?(hhDone?1:0):'off')+' pass='+_amN);
  if(_amN<8) setTimeout(anchorMap,20000);
}
setTimeout(anchorMap,15000);
L('fastMASTER armed (getAdMetadata early race-win scanner — beat first-title pre/mid-roll)');
setTimeout(fastMASTER,200);
L('dumpMASTER armed (recon: dump getAdMetadata body if both exact+wildcard MASTER miss — #166)');
setTimeout(dumpMASTER,2000);
if(REARM_ENABLED){ L('wakeWatch armed (#370: re-apply the ad kill if Netflix rebuilds its ad code after sleep; foreground trigger '+(FG_ENABLED?'on':'off')+', #414; periodic check every 5 min, 15 min on Amazon, #369)'); setTimeout(wakeWatch,WAKE_TICK_MS); }
if(HH_ENABLED){ L('fastHH armed (household prompt suppression, early race-win scanner)'); setTimeout(fastHH,200);
}
if(CLCS_PROBE_ENABLED){ L('clcsProbe armed (DEV recon: locate runtime CLCS interstitial consumer — Nikflix seam)'); setTimeout(clcsProbe,200); }
if(HH_ENABLED){ L('fastCLCS armed (gate dispatcher race-win)'); setTimeout(fastCLCS,100); }
if(HH_ENABLED){ L('adkFirst armed (ad kill right after the gate dispatcher)'); setTimeout(adkFirst,300); }
