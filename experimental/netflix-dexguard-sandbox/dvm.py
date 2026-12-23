# Tiny smali interpreter: runs app bytecode against fake framework calls only (no native, no host access).
import re,struct,math,io,zipfile,sys,time
from collections import OrderedDict
import os
WORK=os.environ.get('NF_WORK','.').replace('\\','/').rstrip('/')+'/'  # see README
ROOT=WORK+'dec/'
def i32(x): x&=0xffffffff; return x-(1<<32) if x>>31 else x
def i64(x): x&=0xffffffffffffffff; return x-(1<<64) if x>>63 else x
class JThrow(Exception):
    def __init__(s,cls,msg=None,cause=None): super().__init__(cls,msg); s.cls=cls; s.msg=msg; s.cause=cause
class Obj:
    def __init__(s,cls): s.cls=cls; s.f={}
    def __repr__(s): return '<%s>'%s.cls
class Box:
    def __init__(s,t,v): s.t=t; s.v=v
    def __repr__(s): return 'Box%s(%r)'%(s.t,s.v)
    def __eq__(s,o): return isinstance(o,Box) and (o.t,o.v)==(s.t,s.v)
    def __hash__(s): return hash((s.t,s.v))
class Arr:
    __slots__=('t','d')
    def __init__(s,t,d): s.t=t; s.d=d
    def __repr__(s): return 'Arr[%s x%d]'%(s.t,len(s.d))
class JClass:
    cache={}
    def __new__(c,n,loader=None):
        k=(n,id(loader) if loader else 0)
        if k not in c.cache: o=object.__new__(c); o.n=n; o.loader=loader; c.cache[k]=o
        return c.cache[k]
    def __init__(s,n,loader=None): pass
    def __repr__(s): return 'Class(%s)'%s.n
class Member:
    def __init__(s,kind,cls,name,params): s.kind=kind; s.cls=cls; s.name=name; s.params=params
    def __repr__(s): return '%s %s.%s(%s)'%(s.kind,s.cls,s.name,','.join(p.n for p in s.params or []))
def tparse(sig):
    out=[];i=0
    while i<len(sig):
        j=i
        while sig[j]=='[': j+=1
        j=sig.index(';',j)+1 if sig[j]=='L' else j+1
        out.append(sig[i:j]); i=j
    return out
def esc(s):
    return re.sub(r'\\(u[0-9a-fA-F]{4}|.)',lambda m:{'n':'\n','t':'\t','r':'\r','b':'\b','f':'\f'}.get(m[1],m[1]) if m[1][0]!='u' or len(m[1])==1 else chr(int(m[1][1:],16)),s)
def num(s):
    s=s.split('#')[0].strip().rstrip('LstST')
    return int(s,16)
class Method:
    def __init__(s,cls,name,sig,static):
        s.cls=cls;s.name=name;s.sig=sig;s.static=static;s.code=[];s.lab={};s.tries=[];s.data={}
        p,r=sig[1:].split(')'); s.params=tparse(p); s.ret=r; s.nloc=0
class VM:
    def __init__(s,trace=False):
        s.cls={};s.st={};s.stubs={};s.trace=trace;s.steps=0;s.log=[];s.unk=set();s.inited=set();s.maxsteps=10**9
        s.t0=time.time()
    def load(s,desc):
        if desc in s.cls: return s.cls[desc]
        n=desc[1:-1]; t=None
        for d in ('smali/','smali_classes2/','smali_classes3/','hidden/'):
            try: t=open(ROOT+d+n+'.smali',encoding='utf-8').read(); break
            except OSError: pass
        if t is None: s.cls[desc]=None; return None
        C={'m':{},'super':None}; s.cls[desc]=C; m=None; pend=None
        L=t.split('\n'); i=0
        while i<len(L):
            l=L[i].strip(); i+=1
            if not l or l.startswith('#'): continue
            if l.startswith('.super'): C['super']=l.split()[1]
            elif l.startswith('.field'):
                mm=re.match(r'\.field (.*?)([\w$\-<>]+):(\S+)(?: = (.*))?$',l)
                if mm and 'static' in mm[1]:
                    v=None if mm[3][0] in 'L[' else 0
                    if mm[4]:
                        q=mm[4].strip()
                        v=esc(q[1:-1]) if q[0]=='"' else (1 if q=='true' else 0 if q=='false' else ord(esc(q[1:-1])) if q[0]=="'" else s.fnum(q,mm[3]))
                    s.st[desc+'->'+mm[2]+':'+mm[3]]=v
            elif l.startswith('.method'):
                q=l.split(); ns=q[-1]; k=ns.index('('); m=Method(desc,ns[:k],ns[k:],'static' in q[:-1]); m.native='native' in q[:-1] or 'abstract' in q[:-1]; C['m'][ns]=m
            elif l=='.end method': m=None
            elif m is None: continue
            elif l.startswith('.locals'): m.nloc=int(l.split()[1])
            elif l.startswith('.catch'):
                mm=re.match(r'\.catch(all)?\s*(\S+)? ?\{(\S+) \.\. (\S+)\} (\S+)',l.replace('.catchall {','.catchall X {'))
                m.tries.append((mm[3],mm[4],mm[5],None if mm[1] else mm[2]))
            elif l[0]==':': m.lab[l]=len(m.code)
            elif l.startswith('.array-data'):
                w=int(l.split()[1]); d=[]
                while L[i].strip()!='.end array-data':
                    q=L[i].strip().split('#')[0].strip()
                    if q: d.append(num(q))
                    i+=1
                i+=1; m.data[len(m.code)]=(w,d); m.code.append(('nop',''))
            elif l.startswith('.packed-switch') or l.startswith('.sparse-switch'):
                sp=l.startswith('.packed'); base=num(l.split()[1]) if sp else 0; tb={}; e='.end packed-switch' if sp else '.end sparse-switch'
                while L[i].strip()!=e:
                    q=L[i].strip()
                    if q:
                        if sp: tb[base]=q; base+=1
                        else: a,b=q.split(' -> '); tb[num(a)]=b
                    i+=1
                i+=1; m.data[len(m.code)]=tb; m.code.append(('nop',''))
            elif l[0]=='.':
                if l.startswith('.annotation'):
                    while L[i].strip()!='.end annotation': i+=1
                    i+=1
            else:
                op,_,a=l.partition(' '); m.code.append((op,a))
        return C
    def fnum(s,q,t):
        q=q.strip()
        if q=='null': return None
        if t in 'FD':
            return float(q.rstrip('f').replace('Infinity','inf').replace('In','inf') if 'In' in q else q.rstrip('f'))
        return num(q)
    def clinit(s,desc):
        if desc in s.inited: return
        s.inited.add(desc); C=s.load(desc)
        if C and '<clinit>()V' in C['m'] : s.run(C['m']['<clinit>()V'],[])
    def find(s,desc,ns):
        while desc:
            C=s.load(desc)
            if not C: return None
            if ns in C['m']: return C['m'][ns]
            desc=C['super']
        return None
    def call(s,ref,args,kind='static'):
        desc,ns=ref.split('->',1)
        if kind in('virtual','interface') and args and isinstance(args[0],Obj) and args[0].cls!=desc and s.load(args[0].cls):
            m=s.find(args[0].cls,ns)
            if m and not m.native: return s.run(m,args)
        m=s.find(desc,ns)
        if ref in s.stubs: return s.stubs[ref](s,*args)
        if m and not m.native:
            if m.static: s.clinit(desc)
            return s.run(m,args)
        return s.ext(ref,args)
    def ext(s,ref,args):
        h=s.stubs.get(ref) or s.stubs.get(ref.split('->')[0]+'->*') or s.stubs.get('*->'+ref.split('->')[1])
        if s.trace: s.log.append((ref,repr(args)[:200]))
        if h is None:
            s.unk.add(ref); raise NotImplementedError(ref+' '+repr(args)[:200])
        return h(s,*args) if ref in s.stubs else h(s,ref,*args)
    def comp(s,m):
        # pre-parse operands
        if hasattr(m,'pc'): return m.pc
        out=[]; np=m.nloc
        pm={};k=0
        if not m.static: pm['p0']=np; k=1
        for t in m.params:
            pm['p%d'%k]=np+k
            k+=2 if t in 'JD' else 1
        m.nreg=np+k
        def R(x): x=x.strip(); return int(x[1:]) if x[0]=='v' else np+int(x[1:])
        for op,a in m.code:
            if op.startswith('invoke') or op.startswith('filled-new'):
                mm=re.match(r'\{(.*?)\}, (.*)$',a)
                rs=mm[1].strip()
                if '..' in rs: x,y=rs.split('..'); regs=list(range(R(x),R(y)+1))
                else: regs=[R(x) for x in rs.split(',')] if rs else []
                ref=mm[2]
                if op.startswith('invoke'):
                    kind=op.split('-')[1].split('/')[0]; sg=ref[ref.index('('):]; ps=tparse(sg[1:sg.index(')')]); use=[];j=0
                    if kind!='static': use.append(regs[0]); j=1
                    for t in ps: use.append(regs[j]); j+=2 if t in 'JD' else 1
                    out.append(('invoke',kind,use,ref))
                else: out.append(('fna',regs,ref))
            elif op.startswith('const-string'): r,q=a.split(', ',1); out.append(('cs',R(r),esc(q[1:-1])))
            elif op=='const-class': r,q=a.split(', '); out.append(('cc',R(r),q))
            elif op.startswith('const'): r,q=a.split(', ',1); out.append(('const',R(r),num(q)))
            elif op in('return-void','nop'): out.append((op,))
            elif op.startswith('goto'): out.append(('goto',m.lab[a.strip()]))
            elif op.startswith('if-'):
                q=a.split(', '); out.append((op,)+tuple(R(x) for x in q[:-1])+(m.lab[q[-1]],))
            elif op=='fill-array-data' or op.endswith('-switch'): r,q=a.split(', '); out.append((op.split('-')[0] if op=='fill-array-data' else 'switch',R(r),m.data[m.lab[q]]))
            elif op.startswith(('sget','sput')): r,q=a.split(', '); out.append((op[:4],R(r),q))
            elif op.startswith(('iget','iput')): r,o,q=a.split(', '); out.append((op[:4],R(r),R(o),q.split('->')[1],q))
            elif op in('new-instance','check-cast'): r,q=a.split(', '); out.append((op,R(r),q))
            elif op in('new-array','instance-of'): r,o,q=a.split(', '); out.append((op,R(r),R(o),q))
            elif op.startswith('move-result'): out.append(('mr',R(a)))
            elif op=='move-exception': out.append(('me',R(a)))
            elif op.startswith('move'): r,o=a.split(', '); out.append(('mv',R(r),R(o)))
            elif op.startswith('aget'): q=[R(x) for x in a.split(',')]; out.append(('aget',)+tuple(q))
            elif op.startswith('aput'): q=[R(x) for x in a.split(',')]; out.append(('aput',)+tuple(q))
            elif op=='rsub-int' or '/lit' in op: q=a.split(', '); out.append(('bin',op.split('/')[0],R(q[0]),R(q[1]),None,num(q[2])))
            elif op.endswith('/2addr'): q=[R(x) for x in a.split(',')]; out.append(('bin',op[:-6],q[0],q[0],q[1],0))
            elif re.match(r'(add|sub|rsub|mul|div|rem|and|or|xor|shl|shr|ushr)-',op): q=[R(x) for x in a.split(',')]; out.append(('bin',op,q[0],q[1],q[2],0))
            elif op.startswith('cmp'): q=[R(x) for x in a.split(',')]; out.append((op.split('-')[0],op.split('-')[1])+tuple(q))
            else: q=[R(x) for x in a.split(',')] if a else []; out.append((op,)+tuple(q))
        m.tr=[(m.lab[a],m.lab[b],m.lab[c],t) for a,b,c,t in m.tries]
        m.pc=out; return out
    def isa(s,cls,want):
        if want is None or want in('Ljava/lang/Throwable;',cls): return True
        while cls:
            if cls==want: return True
            C=s.load(cls)
            if C: cls=C['super']; continue
            cls=SUP.get(cls,'Ljava/lang/Exception;' if cls.endswith('Exception;') and cls!='Ljava/lang/Exception;' else None)
        return False
    def run(s,m,args):
        if m.native: return s.ext(m.cls+'->'+m.name+m.sig,args)
        code=s.comp(m); r=[0]*(m.nreg+1); k=m.nloc
        ts=([] if m.static else ['L'])+m.params
        for t,a in zip(ts,args): r[k]=a; k+=2 if t in 'JD' else 1
        pc=0;res=None;exc=None;st=s.st
        while True:
            s.steps+=1
            if s.steps>s.maxsteps: raise TimeoutError
            I=code[pc]; op=I[0]
            try:
                if op=='bin':
                    _,o,d,a,b,l=I; x=r[a]; y=r[b] if b is not None else l
                    k,_,ty=o.partition('-')
                    if ty in('float','double'):
                        x=s.F(x);y=s.F(y); r[d]={'add':x+y,'sub':x-y,'mul':x*y}.get(k) if k in('add','sub','mul') else (x/y if k=='div' and y else math.fmod(x,y) if y else float('nan')); pc+=1; continue
                    if isinstance(x,float): x=s.B(x)
                    if isinstance(y,float): y=s.B(y)
                    lg=ty=='long'; w=i64 if lg else i32; sh=63 if lg else 31
                    if k=='add': v=x+y
                    elif k=='xor': v=x^y
                    elif k=='and': v=x&y
                    elif k=='or': v=x|y
                    elif k=='sub': v=x-y
                    elif k=='rsub': v=y-x
                    elif k=='mul': v=x*y
                    elif k=='shl': v=x<<(y&sh)
                    elif k=='shr': v=x>>(y&sh)
                    elif k=='ushr': v=(x&(0xffffffffffffffff if lg else 0xffffffff))>>(y&sh)
                    else:
                        if y==0: raise JThrow('Ljava/lang/ArithmeticException;','divide by zero')
                        q=abs(x)//abs(y); q=-q if (x<0)!=(y<0) else q
                        v=q if k=='div' else x-q*y
                    r[d]=w(v)
                elif op=='mv': r[I[1]]=r[I[2]]
                elif op=='aget':
                    a=r[I[2]]
                    if a is None or a==0: raise JThrow('Ljava/lang/NullPointerException;')
                    i=r[I[3]]
                    if not 0<=i<len(a.d): raise JThrow('Ljava/lang/ArrayIndexOutOfBoundsException;',str(i))
                    r[I[1]]=a.d[i]
                elif op=='aput':
                    a=r[I[2]]
                    if a is None or a==0: raise JThrow('Ljava/lang/NullPointerException;')
                    i=r[I[3]]
                    if not 0<=i<len(a.d): raise JThrow('Ljava/lang/ArrayIndexOutOfBoundsException;',str(i))
                    v=r[I[1]]
                    if a.t[0] in 'L[' and v==0 and not isinstance(v,(Box,str,Obj)): v=None
                    a.d[i]=v
                elif op=='const': r[I[1]]=I[2]
                elif op=='goto': pc=I[1]; continue
                elif op=='invoke':
                    _,kind,use,ref=I; av=[r[x] for x in use]; s.at=(code,pc)
                    res=s.call(ref,s.fix(ref,av,kind),kind)
                    if ref.startswith('Ljava/lang/String;-><init>'):
                        o=av[0]
                        for q in range(len(r)):
                            if r[q] is o: r[q]=o.f['str']
                elif op=='mr': r[I[1]]=res
                elif op=='sget':
                    c=I[2].split('->')[0]; s.clinit(c)
                    if I[2] in st: r[I[1]]=st[I[2]]
                    elif I[2].endswith('->TYPE:Ljava/lang/Class;'): r[I[1]]=JClass(PRIM[c])
                    else:
                        q=s.stubs.get('F:'+I[2])
                        if q is None: raise NotImplementedError('field '+I[2])
                        r[I[1]]=q(s)
                elif op=='sput': s.clinit(I[2].split('->')[0]); st[I[2]]=r[I[1]] if not(I[2].split(':')[1][0] in 'L[' and r[I[1]]==0 and isinstance(r[I[1]],int)) else None
                elif op=='iget':
                    o=r[I[2]]
                    if (o is None or o==0 or not isinstance(o,Obj)):
                        if not getattr(s,'lenient',False): raise JThrow('Ljava/lang/NullPointerException;',I[3])
                        r[I[1]]={'targetSdkVersion:I':36}.get(I[3],None if I[3].split(':')[1][0] in 'L[' else 0); pc+=1; continue
                    r[I[1]]=o.f.get(I[3],None if I[3].split(':')[1][0] in 'L[' else 0)
                elif op=='iput':
                    if isinstance(r[I[2]],Obj): r[I[2]].f[I[3]]=r[I[1]]
                    elif not getattr(s,'lenient',False): raise JThrow('Ljava/lang/NullPointerException;',I[3])
                elif op[:3]=='if-':
                    if len(I)==3:
                        x=r[I[1]]; z=x is None or (isinstance(x,(int,float)) and x==0); c=op[3:-1]
                        t=z if c=='eq' else not z if c=='ne' else {'lt':x<0,'ge':x>=0,'gt':x>0,'le':x<=0}[c]
                    else:
                        x=r[I[1]];y=r[I[2]];c=op[3:]
                        if c in('eq','ne'):
                            e=(x is y) or (isinstance(x,(int,float)) and isinstance(y,(int,float)) and x==y) or (x in(None,0) and y in(None,0) if not isinstance(x,(Box,Arr,Obj,str)) and not isinstance(y,(Box,Arr,Obj,str)) else False)
                            t=e if c=='eq' else not e
                        else: t={'lt':x<y,'ge':x>=y,'gt':x>y,'le':x<=y}[c]
                    if t: pc=I[-1]; continue
                elif op=='cs': r[I[1]]=I[2]
                elif op=='cc': r[I[1]]=JClass(jn(I[2]))
                elif op=='int-to-byte': r[I[1]]=((r[I[2]]+128)&255)-128
                elif op=='int-to-char': r[I[1]]=r[I[2]]&0xffff
                elif op=='int-to-short': r[I[1]]=((r[I[2]]+32768)&0xffff)-32768
                elif op=='int-to-long': r[I[1]]=r[I[2]]
                elif op=='long-to-int': r[I[1]]=i32(r[I[2]])
                elif op in('int-to-float','int-to-double','long-to-float','long-to-double'): r[I[1]]=float(r[I[2]])
                elif op in('float-to-double','double-to-float'): r[I[1]]=s.F(r[I[2]])
                elif op in('float-to-int','double-to-int'): r[I[1]]=int(s.F(r[I[2]]))
                elif op=='neg-int': r[I[1]]=i32(-r[I[2]])
                elif op=='not-int': r[I[1]]=~r[I[2]]
                elif op=='neg-long': r[I[1]]=i64(-r[I[2]])
                elif op=='not-long': r[I[1]]=~r[I[2]]
                elif op=='new-array':
                    n=r[I[2]]
                    if n<0: raise JThrow('Ljava/lang/NegativeArraySizeException;')
                    r[I[1]]=Arr(I[3][1:],[None if I[3][1] in 'L[' else 0]*n)
                elif op=='array-length':
                    if r[I[2]] in (None,0) and not isinstance(r[I[2]],Arr): raise JThrow('Ljava/lang/NullPointerException;','array-length')
                    r[I[1]]=len(r[I[2]].d)
                elif op=='fill':
                    w,d=I[2]; a=r[I[1]]; c=a.t
                    a.d[:len(d)]=[x&0xffff for x in d] if c=='C' else d
                elif op=='fna': res=Arr(I[2][1:],[ (None if r[x]==0 and isinstance(r[x],int) and I[2][1] in 'L[' else r[x]) for x in I[1]])
                elif op=='new-instance': r[I[1]]=Obj(I[2]); s.clinit(I[2])
                elif op=='check-cast': pass
                elif op=='instance-of': r[I[1]]=1 if s.inst(r[I[2]],I[3]) else 0
                elif op=='cmp': x=r[I[2+0]] if False else r[I[3]]; y=r[I[4]]; r[I[2]]=(x>y)-(x<y)
                elif op in('cmpl','cmpg'): x=s.F(r[I[3]]);y=s.F(r[I[4]]); r[I[2]]=(x>y)-(x<y) if x==x and y==y else (-1 if op=='cmpl' else 1)
                elif op in('return','return-object','return-wide'):
                    return r[I[1]]
                elif op=='return-void': return None
                elif op=='throw':
                    e=r[I[1]]
                    if e is None or e==0: raise JThrow('Ljava/lang/NullPointerException;','throw null')
                    raise e.exc if isinstance(e,Obj) and hasattr(e,'exc') else JThrow(e.cls,e.f.get('msg'),e.f.get('cause')) if isinstance(e,Obj) else e
                elif op=='me': r[I[1]]=exc
                elif op=='switch':
                    t=I[2].get(r[I[1]])
                    if t: pc=m.lab[t]; continue
                elif op in('nop','monitor-enter','monitor-exit'): pass
                else: raise NotImplementedError('op '+op)
                pc+=1
            except JThrow as e:
                if not hasattr(e,'where'): e.where=[]
                if len(e.where)<12: e.where.append('%s.%s pc=%d'%(m.cls,m.name,pc))
                for a,b,h,t in m.tr:
                    if a<=pc<b and s.isa(e.cls,t): exc=e; pc=h; break
                else: raise
    def F(s,x): return x if isinstance(x,float) else struct.unpack('<f',struct.pack('<i',i32(x)))[0]
    def B(s,x): return struct.unpack('<i',struct.pack('<f',x))[0]
    def fix(s,ref,av,kind):
        p=ref.index('(')
        ts=tparse(ref[p+1:ref.index(')')]); o=0 if kind=='static' else 1
        for i,t in enumerate(ts):
            v=av[i+o]
            if t[0] in 'L[' and isinstance(v,int) and v==0: av[i+o]=None
            elif t in 'FD' and isinstance(v,int): av[i+o]=s.F(v) if t=='F' else struct.unpack('<d',struct.pack('<q',v))[0]
        return av
    def inst(s,o,t):
        if o is None: return False
        c=jdesc(o)
        if t==c or t=='Ljava/lang/Object;': return True
        if isinstance(o,Obj): return s.isa(o.cls,t)
        return False
SUP={'Ljava/lang/reflect/InvocationTargetException;':'Ljava/lang/ReflectiveOperationException;','Ljava/lang/ReflectiveOperationException;':'Ljava/lang/Exception;','Ljava/lang/Exception;':None}
PRIM={'Ljava/lang/Integer;':'int','Ljava/lang/Character;':'char','Ljava/lang/Byte;':'byte','Ljava/lang/Long;':'long','Ljava/lang/Short;':'short','Ljava/lang/Boolean;':'boolean','Ljava/lang/Float;':'float','Ljava/lang/Double;':'double','Ljava/lang/Void;':'void'}
P1={'int':'I','char':'C','byte':'B','long':'J','short':'S','boolean':'Z','float':'F','double':'D','void':'V'}
BOX={'I':'Ljava/lang/Integer;','C':'Ljava/lang/Character;','B':'Ljava/lang/Byte;','J':'Ljava/lang/Long;','S':'Ljava/lang/Short;','Z':'Ljava/lang/Boolean;','F':'Ljava/lang/Float;','D':'Ljava/lang/Double;'}
def jn(d): return d[1:-1].replace('/','.') if d[0]=='L' else d.replace('/','.') if d[0]=='[' else [k for k,v in P1.items() if v==d][0]
def nd(n): return P1[n] if n in P1 else n.replace('.','/') if n[0]=='[' else 'L'+n.replace('.','/')+';'
def jdesc(o):
    if isinstance(o,str): return 'Ljava/lang/String;'
    if isinstance(o,Box): return BOX[o.t]
    if isinstance(o,Arr): return '['+o.t
    if isinstance(o,JClass): return 'Ljava/lang/Class;'
    if isinstance(o,Member): return 'Ljava/lang/reflect/'+{'m':'Method','f':'Field','c':'Constructor'}[o.kind]+';'
    if isinstance(o,JThrow): return o.cls
    if isinstance(o,Obj): return o.cls
    if isinstance(o,dict): return 'Ljava/util/HashMap;'
    if isinstance(o,list): return 'Ljava/util/ArrayList;'
    return '?'
