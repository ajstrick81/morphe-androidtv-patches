'use strict';
// Host test (no device): node experimental/netflix-ad-trace/test_adtrace.js
const fs=require('fs'),vm=require('vm'),path=require('path'),assert=require('assert');
const K=path.join(__dirname,'../../patches/src/main/resources/netflix/native/killads.js');
const M=Buffer.alloc(4<<20); let brk=0x1000,clock=1e12; const logs=[],writes=[]; let timers=[];
const alloc=n=>{const a=brk;brk+=(n+15)&~15;return a;};
class P{constructor(o){this.o=Number(o)>>>0;} add(n){return new P(this.o+Number(n));} sub(n){return new P(this.o-Number(n instanceof P?n.o:n));}
 compare(p){return Math.sign(this.o-p.o);} toInt32(){return this.o|0;} chk(n){if(this.o<0x1000||this.o+n>M.length)throw Error('av');}
 readCString(n){this.chk(1);let e=this.o,l=n==null?M.length:Math.min(M.length,this.o+n);while(e<l&&M[e])e++;return M.toString('latin1',this.o,e);}
 readByteArray(n){this.chk(n);return M.buffer.slice(M.byteOffset+this.o,M.byteOffset+this.o+n);} readU8(){return M[this.o];}
 writeU8(){writes.push(this.o);} writeByteArray(){writes.push(this.o);} toString(){return '0x'+this.o.toString(16);}}
const find=(b,s,p)=>{const d=Buffer.from(p.split(' ').map(h=>parseInt(h,16)||0)),o=[];for(let i=b.o;(i=M.indexOf(d,i))>=0&&i+d.length<=b.o+s;i++)o.push({address:new P(i),size:d.length});return o;};
const files={}; class File{constructor(n){this.n=n;files[n]='';} write(b){files[this.n]+=Buffer.from(b).toString('latin1');} close(){}}
const ranges=[]; const sb={File,console,JSON,Math,Object,String,Number,Uint8Array,parseInt,isNaN,isFinite,Date:{now:()=>clock},NativePointer:P,ptr:x=>new P(x),
 NativeFunction:class{constructor(){return(l,t,m)=>{logs.push(t.readCString()+' '+m.readCString());return 0;};}},Module:{findGlobalExportByName(){return new P(16);}},
 Process:{enumerateRanges:()=>ranges,findRangeByAddress:()=>null,findModuleByName:()=>null},setTimeout(f,ms){timers.push({f,at:clock+ms});return 0;},
 Memory:{protect(){},alloc:n=>new P(alloc(n)),allocUtf8String(s){const a=alloc(s.length+1);M.write(s+'\0',a,'latin1');return new P(a);},scanSync:find,
  scan(b,s,p,cb){for(const h of find(b,s,p))if(cb.onMatch(h.address,h.size)==='stop')break;cb.onComplete();}}};
const put=s=>{const a=alloc(8192);M.write(s,a+4096,'latin1');ranges.push({base:new P(a),size:8192,file:null});};
put('{"adverts":{"adBreaks":[{"locationMs":0,"url":"https://x.example/a?token=SECRETSECRET&b=1","k":"'+'A'.repeat(48)+'"}]}}');
put('T.adBreaks:null===(o=T.adverts.adBreaks)?void 0:p.map(function(a,b){var c=e.normalize(a.x);return c})');
const PAUSE='function z(){f=null==e?void 0:e.displayAd;if(f)go(f)}'; put(PAUSE);
vm.createContext(sb); const kill=fs.readFileSync(K,'latin1').replace('HH_ENABLED=false','HH_ENABLED=true');
vm.runInContext(kill,sb); timers=[];                       // killads' own timers off: only the trace runs
vm.runInContext(fs.readFileSync(path.join(__dirname,'adtrace.js'),'latin1'),sb);
const run=ms=>{const end=clock+ms;for(;;){timers.sort((a,b)=>a.at-b.at);if(!timers.length||timers[0].at>end)break;const t=timers.shift();clock=Math.max(clock,t.at);t.f();}clock=end;};
const tr=()=>logs.filter(l=>l.startsWith('ADTRACE')).join('\n');
run(60000); assert(/STATE .*adKillWaiting=1/.test(tr())); assert(!/PASS/.test(tr()),'no heap scan before 75 s');
run(60000); const o=tr();
assert(/PASS 1 .*manifest\.adBreaks=1 .*unpatchedAdCode=1/.test(o),o); assert(/HIT manifest\.adBreaks/.test(o)); assert(/LEAK/.test(o)); assert(/pauseAd\.code=1/.test(o)&&/CODE pauseAd\.code .*void 0:e\.displayAd;if/.test(o),o);
assert.deepEqual(Object.values(files),[PAUSE],'whole script saved once'); assert(/pauseAd\.utf16=0/.test(o)); assert(/adKillWaiting=0/.test(o));
assert(!/SECRET|A{32}/.test(o),'tokens and ids are removed'); assert.equal((o.match(/HIT manifest\.adBreaks /g)||[]).length,1,'de-duplicated');
assert.equal(writes.length,0,'trace writes nothing'); console.log('PASS adtrace: waits, finds, redacts, de-duplicates, writes nothing');
