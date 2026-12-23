# Runs the app's own check code with (a) synthetic clean results or (b) failing results. App/business calls are no-ops.
import sys; sys.stdout.reconfigure(encoding='utf-8',errors='backslashreplace')
from fw2 import *
import random,glob,collections
M32=0xffffffff
def scr(x): x&=M32; x^=(x<<13)&M32; x^=x>>17; x^=(x<<5)&M32; return i32(x)
KC,KX=130446575,1610184529
def I1(v): return Arr('I',[v])
def result(isctx,ID,seed,bad):
    st=scr(seed+(KX if isctx else KC)+(16 if bad else 0)); v=i32(ID^bad)
    return Arr(O_,[I1(ID),None,I1(v),I1(st)] if isctx else [I1(ID),None,I1(st),I1(v)])
EXP={-72206745,-856073625,-1563278996,-1677803733}
class HV(VM):
    lenient=True; target=None; bad=0; ident=0x2345678
    def call(s,ref,args,kind='static'):
        desc,ns=ref.split('->',1); s.calls[ref.split('(')[0]]+=1
        if desc=='Lo/getParentFragment;':
            if ns.startswith('M135Cu0D(I)'): return None
            if ns.startswith('N(CII)'): return JClass('java.lang.Object')
            if ns.startswith('M0s8NeYn(CIII'):
                f=Obj(FL); f.key=args[3]; f.pt=args[6]; return f
            return None
        if ref.startswith(FL):
            f=args[0]; op=ns.split('(')[0]
            if isinstance(f,Member):
                k=[x for x in s.st if x.startswith(f.cls+'->'+f.name+':')]
                if not k: s.load(f.cls); k=[x for x in s.st if x.startswith(f.cls+'->'+f.name+':')]
                if op.startswith('get'): s.reads.append((f.cls,s.st[k[0]])); return s.st[k[0]]
                s.writes.append((f.cls,args[2])); s.st[k[0]]=args[2]; return None
            if f is None: return 0
            if op=='get': return s.kf.get(f.key)
            if op.startswith('get'): v=s.kf.get(f.key,-1); return v.v if isinstance(v,Box) else v
            if op.startswith('set') and op!='setAccessible': s.kf[f.key]=args[2]
            return None
        if ref.startswith(C_+'->forName'): return forname(s,args[0]) if re.match(r'^(o|com|kotlin|org|android|androidx|java)\.[\w.$]+$',args[0] or '') else JClass('?')
        if ref.startswith((C_+'->getMethod',C_+'->getDeclaredMethod')): return Member('m','?','?',args[2].d if args[2] else [])
        if ref.startswith(M_+'->invoke'):
            m=args[0]; pt=m.pt if isinstance(m,Obj) else m.params
            if isinstance(m,Obj): return None
            P=[p.n for p in pt]; a=args[2].d if args[2] else []
            if P[-3:]==['int','long','int'] and len(P) in(4,5): 
                s.checks+=1; return result(len(P)==5,a[-3].v,a[-1].v,s.bad)
            code,pc=s.at; T=None
            for q in code[pc+1:pc+5]:
                if q[0]=='check-cast': T=q[2]; break
            if P==['java.lang.Object']: return Box('I',s.ident)
            if T is None: return None
            if T[0]=='[': return Arr(T[1:],[])
            if T=='Ljava/lang/Long;': return Box('J',1120845123+s.checks*7)
            if T=='Ljava/lang/Integer;': return Box('I',s.ident)
            if T=='Ljava/lang/Boolean;': return Box('Z',0)
            return '?' if T==STR else Obj(T)
        if 'System;->identityHashCode' in ref: return s.ident
        if 'Toast;->makeText' in ref: s.toast+=1; return None
        C=s.load(desc)
        if C:
            m=C['m'].get(ns)
            if m and not m.native and (ns.endswith('([III)I') or (ns.endswith(('()V','()I')) and m.static and s.holder(desc))):
                s.clinit(desc); return s.run(m,args)
            if m and m.static and ns.endswith('[Ljava/lang/Object;)V') :  # string decoder: out-param
                args[-1].d[0]='?'; return None
        h=s.stubs.get(ref)
        if h and desc.startswith(('Ljava/lang/','Landroid/view/','Landroid/os/Process','Landroid/os/SystemClock','Landroid/graphics/','Landroid/text/','Landroid/util/TypedValue','Landroid/widget/Exp','Landroid/telephony','Landroid/media/AudioTrack','Ljava/util/Random','Ljava/util/ArrayList','Ljava/util/List')):
            try: return h(s,*args)
            except (AttributeError,TypeError,KeyError): pass
        r=ns.split(')')[1]
        return None if r[0] in 'L[V' else 0
    PC={}; HC={}
    def load(s,desc):
        if desc in s.cls: return s.cls[desc]
        if desc not in HV.PC:
            old=s.st; s.st={}; C=VM.load(s,desc); HV.PC[desc]=(C,s.st); s.st=old
        C,st=HV.PC[desc]; s.cls[desc]=C; s.st.update(st); return C
    def holder(s,d):
        if d not in HV.HC: HV.HC[d]=s.holder0(d)
        return HV.HC[d]
    def holder0(s,d):
        n=d[1:-1]
        for r in('smali/','smali_classes2/','smali_classes3/'):
            try: return 'Ljava/lang/reflect/Member;' in open(ROOT+r+n+'.smali',encoding='utf-8').read()
            except OSError: pass
        return False
    def clinit(s,desc):
        if desc in s.inited: return
        s.inited.add(desc); C=s.load(desc)
        if C and '<clinit>()V' in C['m'] and ((s.holder(desc) and len(C['m']['<clinit>()V'].code)<60) or desc==s.target):
            try: s.run(C['m']['<clinit>()V'],[])
            except (JThrow,NotImplementedError): 
                if desc!=s.target: raise
def nv(bad):
    v=HV(); v.stubs=S; v.refl=[]; v.calls=collections.Counter(); v.bad=bad; v.kf={}; v.reads=[]; v.writes=[]; v.checks=0; v.toast=0; return v
S['F:']=None
def default(vm,o): return None
_o=HV.run
def runm(vm,cls,ns):
    m=vm.load(cls)['m'][ns]; a=[None if t[0] in 'L[' else 0 for t in m.params]
    a=[Obj(t) if t[0]=='L' else x for t,x in zip(m.params,a)]
    t0=vm.toast; vm.maxsteps=vm.steps+400000; vm.target=cls; vm.clinit(cls)
    try: vm.run(m,([] if m.static else [Obj(cls)])+a); return 'ok' if vm.toast==t0 else 'FAILSITE'
    except JThrow as e: return 'CRASH %s %s @%s'%(e.cls.split('/')[-1],str(e.msg)[:50],getattr(e,'where',['?'])[0].split('.')[-1])
    except TimeoutError: return 'TIMEOUT'
    except NotImplementedError as e: return 'UNIMPL '+str(e)[:90]
APP='Lcom/netflix/ninja/NetflixApplication;'
if __name__=='__main__':
    for bad in(0,31):
        vm=nv(bad); r=runm(vm,APP,'onCreate()V'); print('verdict','clean' if not bad else 'FAILING','->',r,'| checks',vm.checks,'| writes',vm.writes,'| all expected:',bool(vm.writes) and all(w[1] in EXP for w in vm.writes),'| steps',vm.steps)
