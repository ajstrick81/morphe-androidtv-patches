from fw2 import *
import random,glob
M32=0xffffffff
def scr(x): x&=M32; x^=(x<<13)&M32; x^=x>>17; x^=(x<<5)&M32; return x
def unscr(y):
    y&=M32
    x=y
    for _ in range(7): x=y^((x<<5)&M32)
    y=x; x=y^(y>>17)
    y=x
    for _ in range(3): x=y^((x<<13)&M32)
    return x
assert all(unscr(scr(v))==v for v in (0,1,0xdeadbeef,0x7fffffff,12345678))
def natives(vm,mode):
    r=random.Random(7)
    for f in glob.glob(ROOT+'hidden/o/*.smali'):
        t=open(f,encoding='utf-8').read(); d=re.search(r'^\.class .*?(L\S+;)',t,re.M)[1]
        for m in re.findall(r'^\.method .*\bnative (\S+)$',t,re.M):
            ret=m.split(')')[1]
            def g(s,*a,ret=ret,m=m):
                s.nat.append(m)
                if ret=='V': return None
                if ret=='J' and mode=='bad':
                    for x in a:
                        if isinstance(x,Arr) and x.t=='['+STR and len(x.d): x.d[0]=Arr(STR,['r1','r2','r3'])
                    return r.getrandbits(63)
                return ord('A') if ret=='C' else 0
            vm.stubs[d+'->'+m]=g
def wrappers():
    out=[]
    for d in('smali/','smali_classes2/'):
        for f in glob.glob(ROOT+d+'**/*.smali',recursive=True):
            t=open(f,encoding='utf-8').read()
            for m in re.findall(r'^\.method public static (\S+\((?:Ljava/lang/Class;|Landroid/content/Context;\[Ljava/lang/String;)IJI\)\[Ljava/lang/Object;)$',t,re.M):
                out.append((re.search(r'^\.class .*?(L\S+;)',t,re.M)[1],m))
    return out
def st_cls(m): return '(Ljava/lang/Class' in m
def state_key(m,seed,o):
    # Class wrappers: [2] state, [3] verdict. Context wrappers: [2] verdict, [3] state.
    # A failing verdict adds 0x10 to the state input; take it off to get the clean K.
    st,vd=(2,3) if st_cls(m) else (3,2)
    failed=o[0]!=o[vd]
    return i32(unscr(o[st])-seed-(0x10 if failed else 0)),failed,o[vd]
def boot(mode='bad'):
    vm=newvm(); vm.nat=[]; natives(vm,mode)
    vm.clinit('Lo/getParentFragment;'); return vm
if __name__=='__main__':
    vm=boot(); print('clinit OK %.1fs'%(time.time()-vm.t0)); W=wrappers(); print(len(W),'wrappers')
    from collections import Counter; Ks=Counter(); err=Counter()
    for d,m in W:
        res=[]
        for fl in (0,2,1,4):
            ID,SEED=random.getrandbits(31),random.getrandbits(31); vm.maxsteps=vm.steps+300000; vm.nat.clear()
            a=[None,ID,fl,SEED] if '(Ljava/lang/Class' in m else [None,None,ID,fl,SEED]
            if fl==2 and '(Ljava/lang/Class' in m: a[0]=JClass('java.lang.Object')
            try:
                r=vm.call(d+'->'+m,a)
                o=[x.d[0] if isinstance(x,Arr) and x.d else x for x in r.d]
                K,failed,vd=state_key(m,SEED,o); Ks[('class' if st_cls(m) else 'context',hex(K&M32),'failed' if failed else 'clean')]+=1; res.append((fl,K,o[0]==ID,vd==ID))
            except JThrow as e: c=e
            except Exception as e: err[type(e).__name__+' '+str(e)[:130]]+=1; res.append((fl,'ERR'))
            else: continue
            if isinstance(c,JThrow):
                while c.cause: c=c.cause
                err['J '+c.cls+str(c.msg)[:60]]+=1; res.append((fl,'JT'))
        print(d[1:60],m[:12],res)
    print(Ks); print(err)
