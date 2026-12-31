// ---------- ADTRACE (read-only recon; NEVER ship) ----------
// Appended to the bundled killads.js by build-trace-apk.sh. Logs to `logcat -s ADTRACE`; writes no app memory.
//   STATE  when the household work ends, when the ad kill lands, and whether Netflix is the top app
//   PASS   how often each ad-delivery marker is in memory (approximate: freed strings linger)
//   HIT    new text around a marker, de-duplicated, query strings and long ids removed
//   LEAK   ad code that the ad kill has not patched
//   CODE   Netflix's pause-ad JavaScript around a marker, unredacted ("?" and "=" are code there)
//   DUMP   the whole script holding that code, saved to DUMP_DIR/pausead_N.js. Create the folder and empty,
//          world-writable files with adb first: files the app creates itself can't be read back
// Heap scans wait for the ad kill (or 75 s), so they can't slow the race they are measuring.
(function(){
  var TAGT=Memory.allocUtf8String('ADTRACE');
  function T(m){ for(var i=0,n=0;i<m.length&&n<6;i+=900,n++) logw(4,TAGT,Memory.allocUtf8String((n?'  +':'')+m.slice(i,i+900))); }
  // Needles are split so this script's own source does not match them.
  var KEYS=[
    {n:'manifest.adBreaks', s:'"adBr'+'eaks":[{', w:700},        // ad breaks listed in the title manifest
    {n:'manifest.adBreaks.empty', s:'"adBr'+'eaks":[]', w:0},
    {n:'manifest.adverts', s:'"adv'+'erts":{', w:700},
    {n:'manifest.ads', s:'"a'+'ds":[{', w:600},                   // legacy ad pod list
    {n:'insertionType', s:'adInsert'+'ionType":"', w:300},       // static or dynamic insertion
    {n:'playgraph.adSegment', s:':ad-'+'0-', w:260},             // ad stitched into the playback plan
    {n:'playgraph.typeAd', s:'"type":'+'"ad"', w:260},
    {n:'auxManifest', s:'auxiliary'+'Manifests":[{', w:500}      // ad manifests fetched beside the title
    ,{n:'pauseAd.code', s:'display'+'Ad', w:1500, b:900, code:1} // every use of the pause ad, patched or not (#414)
    ,{n:'pauseAd.page', s:'PlaymodePause'+'AdPage', w:1500, b:900, code:1}
    ,{n:'pauseAd.patched', s:'{page:'+'null   ', w:1500, b:2500, code:1}   // sites our pause patch changed
    ,{n:'pauseAd.flag', s:'pauseAds'+'Enabled', w:900, b:600, code:1}
    ,{n:'pauseAd.loaded', s:'onPauseAd'+'Loaded', w:1500, b:900, code:1}
    ,{n:'pauseAd.component', s:'.Pause'+'Ad=', w:1500, b:300, code:1}
    ,{n:'pauseAd.utf16', s:'display'+'Ad', w:0, wide:1}          // two-byte copy of the source: patch B can't match it
    ,{n:'pauseAd.server', s:'"display'+'Ad":{', w:500}           // a pause ad sent by the server
  ];
  var MAX_HITS=300, MAX_DUMPS=30, seen={}, dumps={}, passN=0, pending=0;
  // Mapped byte by byte: quotes become ' and '-' becomes '_', so logged text never matches a needle again.
  function text(a,before,len){
    var u; try{ u=new Uint8Array(a.sub(before).readByteArray(before+len)); }
    catch(e){ try{ u=new Uint8Array(a.readByteArray(64)); }catch(e2){ return null; } before=0; }
    var o='', st=before; while(st>0&&u[st-1]>=32&&u[st-1]<127) st--;
    for(var i=st;i<u.length;i++){ var c=u[i]; if(c<32||c>126) break; o+=c===34?"'":(c===45?'_':String.fromCharCode(c)); }
    return o.replace(/\?[A-Za-z0-9_]+=[^'\s]*/g,'?<query>').replace(/[A-Za-z0-9_+\/=]{32,}/g,'<id>'); }
  function code(a,before,len){ var u; try{ u=new Uint8Array(a.sub(before).readByteArray(before+len)); }catch(e){ return null; }
    var o='', st=before; while(st>0&&u[st-1]>=9&&u[st-1]!==127) st--;
    for(var i=st;i<u.length;i++){ var c=u[i]; if(c<9||c===127) break; o+=c===34?"'":(c<32||c>126?' ':String.fromCharCode(c)); }
    return /function|void 0|=>/.test(o)?o:null; }
  // Save the whole script around a hit: it runs from the last to the next pair of NUL bytes.
  var DUMP_DIR='/sdcard/Android/data/com.netflix.ninja.clone/files/', saved=[], savedBytes=0, dumpOff=typeof File==='undefined';
  function edge(a,dir){ var S=16384, n=0;
    while(n<8*1024*1024){ var at=dir<0?a.sub(n+S):a.add(n), h; try{ h=Memory.scanSync(at,S,'00 00'); }catch(e){ return n; }
      if(h.length) return dir<0?n+S-(h[h.length-1].address.sub(at).toInt32()+2):n+h[0].address.sub(at).toInt32();
      n+=S; } return n; }
  function dump(a){ if(dumpOff||saved.length>=16||savedBytes>64*1024*1024) return;
    for(var i=0;i<saved.length;i++) if(a.compare(saved[i].s)>=0&&a.compare(saved[i].e)<0) return;
    var b=edge(a,-1), len=b+edge(a,1), s=a.sub(b), f, off=0; saved.push({s:s,e:s.add(len)}); savedBytes+=len;
    var name='pausead_'+saved.length+'.js';
    try{ f=new File(DUMP_DIR+name,'wb'); }catch(e){ dumpOff=true; T('DUMP off: '+e); return; }
    (function part(){ var n=Math.min(262144,len-off);
      try{ if(n>0){ f.write(s.add(off).readByteArray(n)); off+=n; setTimeout(part,0); return; } }catch(e){ T('DUMP cut short at '+off+': '+e); }
      try{ f.close(); }catch(e){} T('DUMP '+name+' @'+s+' '+off+' of '+len+' bytes'+since()); })(); }
  function flags(){ return 'top='+(_fg===null?'?':_fg?1:0)+' hh='+(HH_ENABLED?(hhLanded()?'landed':'clcs'+(clcsDone?1:0)+'/route'+(frDone?1:0)+'/gate'+(hhDone?1:0)):'off')
    +' adKillWaiting='+(adkDefer()?1:0)+' adv='+(v3AdvDone||advDone||advwDone?1:0)+' master='+(masterDone?1:0)+' pauseAd='+(bDone?1:0)+' pausePage='+(bpDone?1:0)+' copies='+_v3CopyN+' rearm='+rearmN+(rearmBusy?'*':'')+' passes='+tries; }
  var last='', lastT=0;
  function state(){ var f=''; try{ f=flags(); }catch(e){ f='ERR '+e; } var k=f.replace(/ passes=\d+/,''), now=Date.now();
    if(k!==last||now-lastT>30000){ T('STATE '+f+since()); last=k; lastT=now; } setTimeout(state,1000); }
  function scanKey(rs,sig,onHit,done){ var i=0;
    (function next(){ if(i>=rs.length){ done(); return; } var r=rs[i++], fin=false;
      function end(){ if(!fin){ fin=true; setTimeout(next,0); } }
      try{ Memory.scan(r.base,r.size,sig,{ onMatch:function(a){ try{ return onHit(a)===false?'stop':undefined; }catch(e){} }, onError:end, onComplete:end }); }catch(e){ end(); } })(); }
  function pass(){
    if(!masterDone&&Date.now()-KT0<75000){ setTimeout(pass,1000); return; }
    var t0=Date.now(), rs=jsRanges(), out=[], k=0; passN++;
    (function nextKey(){
      if(k>=KEYS.length){ leak(rs,function(n){ T('PASS '+passN+' '+out.join(' ')+' unpatchedAdCode='+n+' took='+(Date.now()-t0)+'ms'+since());
        setTimeout(pass,Math.max(10000,2*(Date.now()-t0))); }); return; }
      var key=KEYS[k++], n=0;
      scanKey(rs,key.wide?pat(key.s).split(' ').join(' 00 '):pat(key.s),function(a){ n++;
        if(key.w&&(dumps[key.n]||0)<MAX_DUMPS){ var c=key.code?code(a,key.b,key.w):text(a,60,key.w);
          if(c&&c.length>20&&c.indexOf("pat('")<0){ var id=key.n+(key.code?c:c.slice(0,200)); if(!seen[id]){ seen[id]=1; dumps[key.n]=(dumps[key.n]||0)+1; if(key.code) dump(a); T((key.code?'CODE ':'HIT ')+key.n+' @'+a+' '+c+since()); } } }
        return n<MAX_HITS; },function(){ out.push(key.n+'='+n+(n>=MAX_HITS?'+':'')); nextKey(); }); })(); }
  function leak(rs,done){ var n=0; scanKey(rs,V3_ADV_TOKEN,function(a){ if(v3AdvTest(a)){ n++; T('LEAK unpatched ad-break code @'+a+' adv='+(v3AdvDone?1:0)+since()); } return true; },function(){ done(n); }); }
  T('ready: read-only ad trace, household '+(HH_ENABLED?'ON':'OFF'));
  state(); setTimeout(pass,1000);
})();
