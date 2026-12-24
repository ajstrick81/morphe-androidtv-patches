# fake Android/Java framework for dvm.py
from dvm import *
import hashlib,random,zlib
S={}
def stub(sig):
    def d(f): S[sig]=f; return f
    return d
const=lambda v:(lambda s,*a:v)
V='Landroid/view/ViewConfiguration;->'
for n,t,v in [('getTapTimeout','I',100),('getMaximumDrawingCacheSize','I',1536000),('getLongPressTimeout','I',500),('getScrollBarSize','I',10),('getDoubleTapTimeout','I',300),('getEdgeSlop','I',12),('getWindowTouchSlop','I',16),('getMinimumFlingVelocity','I',50),('getMaximumFlingVelocity','I',8000),('getTouchSlop','I',8),('getFadingEdgeLength','I',12),('getPressedStateDuration','I',64),('getJumpTapTimeout','I',500),('getScrollDefaultDelay','I',300),('getScrollBarFadeDuration','I',250),('getKeyRepeatDelay','I',50),('getKeyRepeatTimeout','I',400),('getZoomControlsTimeout','J',3000),('getScrollFriction','F',0.015),('getGlobalActionKeyTimeout','J',500)]:
    S[V+n+'()'+t]=const(v)
S.update({'Landroid/os/Process;->myTid()I':const(24460),'Landroid/os/Process;->myPid()I':const(24460),'Landroid/os/Process;->myUid()I':const(10400),
'Landroid/os/Process;->getElapsedCpuTime()J':const(400),'Landroid/os/Process;->getGidForName(Ljava/lang/String;)I':const(-1),'Landroid/os/Process;->getThreadPriority(I)I':const(0),
'Landroid/os/SystemClock;->elapsedRealtime()J':const(1120845123),'Landroid/os/SystemClock;->uptimeMillis()J':const(1120845123),'Landroid/os/SystemClock;->currentThreadTimeMillis()J':const(300),'Landroid/os/SystemClock;->elapsedRealtimeNanos()J':const(1120845123000000),
'Landroid/view/View;->resolveSize(II)I':lambda s,a,b:a if b==0 else 0,'Landroid/view/View;->resolveSizeAndState(III)I':lambda s,a,b,c:a,'Landroid/view/View;->combineMeasuredStates(II)I':lambda s,a,b:a|b,'Landroid/view/View;->getDefaultSize(II)I':lambda s,a,b:a,
'Landroid/view/View$MeasureSpec;->getSize(I)I':lambda s,a:a&0x3fffffff,'Landroid/view/View$MeasureSpec;->getMode(I)I':lambda s,a:i32(a&0xc0000000),'Landroid/view/View$MeasureSpec;->makeMeasureSpec(II)I':lambda s,a,b:a+b,
'Landroid/view/KeyEvent;->getModifierMetaStateMask()I':const(0x770ff),'Landroid/view/KeyEvent;->getMaxKeyCode()I':const(316),'Landroid/view/KeyEvent;->keyCodeFromString(Ljava/lang/String;)I':const(0),'Landroid/view/KeyEvent;->normalizeMetaState(I)I':lambda s,a:a,'Landroid/view/KeyEvent;->getDeadChar(II)I':const(0),
'Landroid/widget/ExpandableListView;->getPackedPositionChild(J)I':const(-1),'Landroid/widget/ExpandableListView;->getPackedPositionGroup(J)I':const(0),'Landroid/widget/ExpandableListView;->getPackedPositionType(J)I':const(0),'Landroid/widget/ExpandableListView;->getPackedPositionForGroup(I)J':const(0),'Landroid/widget/ExpandableListView;->getPackedPositionForChild(II)J':const(i64(1<<63)),
'Landroid/graphics/ImageFormat;->getBitsPerPixel(I)I':const(-1),'Landroid/graphics/drawable/Drawable;->resolveOpacity(II)I':const(0),'Landroid/view/Gravity;->getAbsoluteGravity(II)I':const(0),'Landroid/text/AndroidCharacter;->getMirror(C)C':lambda s,c:c,
'Landroid/graphics/PointF;->length(FF)F':lambda s,a,b:math.hypot(a,b),'Landroid/util/TypedValue;->complexToFloat(I)F':const(0.0),'Landroid/util/TypedValue;->complexToFraction(IFF)F':const(0.0),
'Landroid/util/TypedValue;->applyDimension(IFLandroid/util/DisplayMetrics;)F':const(0.0),'Landroid/util/TypedValue;->complexToDimension(ILandroid/util/DisplayMetrics;)F':const(0.0),'Landroid/util/TypedValue;->complexToDimensionPixelSize(ILandroid/util/DisplayMetrics;)I':const(0),'Landroid/util/TypedValue;->complexToDimensionPixelOffset(ILandroid/util/DisplayMetrics;)I':const(0),
'Landroid/media/AudioTrack;->getMaxVolume()F':const(1.0),'Landroid/media/AudioTrack;->getMinVolume()F':const(0.0),'Landroid/os/Debug;->getNativeHeapSize()J':const(0),
'Landroid/graphics/Color;->red(I)I':lambda s,a:a>>16&255,'Landroid/graphics/Color;->green(I)I':lambda s,a:a>>8&255,'Landroid/graphics/Color;->blue(I)I':lambda s,a:a&255,'Landroid/graphics/Color;->alpha(I)I':lambda s,a:(a>>24)&255,'Landroid/graphics/Color;->rgb(III)I':lambda s,a,b,c:i32(0xff000000|a<<16|b<<8|c),'Landroid/graphics/Color;->argb(IIII)I':lambda s,z,a,b,c:i32(z<<24|a<<16|b<<8|c),
'Landroid/text/TextUtils;->getTrimmedLength(Ljava/lang/CharSequence;)I':lambda s,a:len(a.strip()),'Landroid/text/TextUtils;->getCapsMode(Ljava/lang/CharSequence;II)I':const(0),
'Landroid/text/TextUtils;->indexOf(Ljava/lang/CharSequence;C)I':lambda s,a,c:a.find(chr(c)),'Landroid/text/TextUtils;->indexOf(Ljava/lang/CharSequence;CI)I':lambda s,a,c,i:a.find(chr(c),i),'Landroid/text/TextUtils;->indexOf(Ljava/lang/CharSequence;CII)I':lambda s,a,c,i,j:a.find(chr(c),i,j),
'Landroid/text/TextUtils;->indexOf(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)I':lambda s,a,b:a.find(b),'Landroid/text/TextUtils;->indexOf(Ljava/lang/CharSequence;Ljava/lang/CharSequence;I)I':lambda s,a,b,i:a.find(b,i),'Landroid/text/TextUtils;->indexOf(Ljava/lang/CharSequence;Ljava/lang/CharSequence;II)I':lambda s,a,b,i,j:a.find(b,i) if j>i or b=='' else -1,
'Landroid/text/TextUtils;->lastIndexOf(Ljava/lang/CharSequence;C)I':lambda s,a,c:a.rfind(chr(c)),'Landroid/text/TextUtils;->lastIndexOf(Ljava/lang/CharSequence;CI)I':lambda s,a,c,i:-1,'Landroid/text/TextUtils;->lastIndexOf(Ljava/lang/CharSequence;CII)I':lambda s,a,c,i,j:-1,
'Landroid/text/TextUtils;->getOffsetAfter(Ljava/lang/CharSequence;I)I':const(0),'Landroid/text/TextUtils;->getOffsetBefore(Ljava/lang/CharSequence;I)I':const(0),
'Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z':lambda s,a:int(not a),'Landroid/text/TextUtils;->equals(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Z':lambda s,a,b:int(a==b),
'Landroid/telephony/cdma/CdmaCellLocation;->convertQuartSecToDecDegrees(I)D':const(0.0),'Landroid/os/Build$VERSION;->x':const(0)})
for t,b in BOX.items():
    S[b+'->valueOf(%s)%s'%(t,b)]=(lambda t:lambda s,v:Box(t,v))(t)
    nm={'I':'int','C':'char','B':'byte','J':'long','S':'short','Z':'boolean','F':'float','D':'double'}[t]
    S[b+'->%sValue()%s'%(nm,t)]=lambda s,o:o.v if isinstance(o,Box) else npe()
S.update({'Ljava/lang/Number;->intValue()I':lambda s,o:i32(o.v),'Ljava/lang/Long;->intValue()I':lambda s,o:i32(o.v)})
def npe(): raise JThrow('Ljava/lang/NullPointerException;')
def jstr(o):
    if o is None: return 'null'
    if isinstance(o,str): return o
    if isinstance(o,Box): return {'C':chr(o.v)}.get(o.t) if o.t=='C' else str(bool(o.v)).lower() if o.t=='Z' else str(o.v)
    if isinstance(o,JClass): return 'class '+o.n
    if isinstance(o,Obj) and 'path' in o.f: return o.f['path']
    return repr(o)
L='Ljava/lang/'; STR='Ljava/lang/String;'; SB='Ljava/lang/StringBuilder;'
def shash(x):
    h=0
    for c in x: h=i32(31*h+ord(c))
    return h
def enc(cs): return {'ISO-8859-1':'latin-1','UTF-8':'utf-8','UTF-16LE':'utf-16-le','US-ASCII':'ascii','UTF-16':'utf-16'}.get(cs,cs)
def by(a): return bytes(x&255 for x in a.d)
def ba(b): return Arr('B',[x-256 if x>127 else x for x in b])
def sidx(x,i):
    if not 0<=i<len(x): raise JThrow('Ljava/lang/StringIndexOutOfBoundsException;')
    return ord(x[i])
S.update({STR+'->length()I':lambda s,x:len(x),STR+'->charAt(I)C':sidx and (lambda s,x,i:sidx(x,i)),STR+'->codePointAt(I)I':lambda s,x,i:sidx(x,i),
STR+'->substring(I)'+STR:lambda s,x,i:x[i:],STR+'->substring(II)'+STR:lambda s,x,i,j:x[i:j],STR+'->intern()'+STR:lambda s,x:x,STR+'->toCharArray()[C':lambda s,x:Arr('C',[ord(c) for c in x]),
STR+'->hashCode()I':lambda s,x:shash(x),STR+'->equals(Ljava/lang/Object;)Z':lambda s,x,y:int(x==y),STR+'->endsWith('+STR+')Z':lambda s,x,y:int(x.endswith(y)),STR+'->startsWith('+STR+')Z':lambda s,x,y:int(x.startswith(y)),STR+'->contains(Ljava/lang/CharSequence;)Z':lambda s,x,y:int(y in x),
STR+'->lastIndexOf('+STR+')I':lambda s,x,y:x.rfind(y),STR+'->indexOf('+STR+')I':lambda s,x,y:x.find(y),STR+'->indexOf(I)I':lambda s,x,y:x.find(chr(y)),STR+'->lastIndexOf(I)I':lambda s,x,y:x.rfind(chr(y)),STR+'->isEmpty()Z':lambda s,x:int(not x),STR+'->toLowerCase()'+STR:lambda s,x:x.lower(),STR+'->toUpperCase()'+STR:lambda s,x:x.upper(),STR+'->trim()'+STR:lambda s,x:x.strip(),STR+'->toString()'+STR:lambda s,x:x,
STR+'->replace(CC)'+STR:lambda s,x,a,b:x.replace(chr(a),chr(b)),STR+'->concat('+STR+')'+STR:lambda s,x,y:x+y,STR+'->getBytes()[B':lambda s,x:ba(x.encode('utf-8')),STR+'->getBytes('+STR+')[B':lambda s,x,c:ba(x.encode(enc(c))),
STR+'->valueOf(I)'+STR:lambda s,v:str(v),STR+'->valueOf(Ljava/lang/Object;)'+STR:lambda s,v:jstr(v),STR+'->valueOf([C)'+STR:lambda s,a:''.join(map(chr,a.d)),STR+'->valueOf(C)'+STR:lambda s,v:chr(v),
STR+'->split('+STR+')['+STR:lambda s,x,y:Arr(STR,re.split(y,x)),
'Ljava/lang/CharSequence;->length()I':lambda s,x:len(x)})
class SBuf(Obj): pass
def sbapp(f): 
    def g(s,o,v): o.f['b']=o.f.get('b','')+f(v); return o
    return g
S.update({SB+'-><init>()V':lambda s,o:o.f.update(b=''),SB+'-><init>(I)V':lambda s,o,n:o.f.update(b=''),SB+'-><init>('+STR+')V':lambda s,o,x:o.f.update(b=x),SB+'->toString()'+STR:lambda s,o:o.f['b'],SB+'->length()I':lambda s,o:len(o.f['b']),SB+'->append(C)'+SB:sbapp(chr),SB+'->append(I)'+SB:sbapp(str),SB+'->append(J)'+SB:sbapp(str),SB+'->append('+STR+')'+SB:sbapp(jstr),SB+'->append(Ljava/lang/Object;)'+SB:sbapp(jstr),SB+'->append(Z)'+SB:sbapp(lambda v:str(bool(v)).lower())})
# String ctor: strings are immutable py objects -> handled through a proxy
def newstr(f):
    def g(s,o,*a): o.f['str']=f(*a); o.isstr=True
    return g
S.update({STR+'-><init>([C)V':newstr(lambda a:''.join(map(chr,a.d))),STR+'-><init>([CII)V':newstr(lambda a,o,n:''.join(map(chr,a.d[o:o+n]))),STR+'-><init>([B)V':newstr(lambda a:by(a).decode('utf-8','replace')),STR+'-><init>([B'+STR+')V':newstr(lambda a,c:by(a).decode(enc(c),'replace')),STR+'-><init>([BI)V':newstr(lambda a,h:''.join(chr((h&255)<<8|b) for b in by(a))),STR+'-><init>([BII)V':newstr(lambda a,o,n:by(a)[o:o+n].decode('utf-8','replace')),STR+'-><init>([BII'+STR+')V':newstr(lambda a,o,n,c:by(a)[o:o+n].decode(enc(c),'replace'))})
# Object / Class / reflection
def getm(kind):
    def g(s,c,name,params):
        ps=params.d if params else []; d=nd(c.n); ns=name+'('+''.join(nd(p.n) for p in ps)+')'
        C=s.load(d) if d[0]=='L' else None
        if C:
            x=d
            while x and s.load(x):
                if any(k.startswith(ns) for k in s.load(x)['m']): return Member('m',x,name,ps)
                x=s.load(x)['super']
            raise JThrow('Ljava/lang/NoSuchMethodException;',c.n+'.'+ns)
        return Member('m',d,name,ps)
    return g
def forname(s,n,*a):
    if not re.match(r'^[\w$.\[;/]+$',n or ''): raise JThrow('Ljava/lang/ClassNotFoundException;',repr(n))
    s.refl.append(('forName',n)); return JClass(n)
def getf(s,c,n):
    d=nd(c.n); s.refl.append(('field',c.n,n)); return Member('f',d,n,None)
def unbox(v,t): return v.v if t in P1.values() and isinstance(v,Box) else v
def boxr(v,t): return Box(t,v) if t in BOX else v
def rets(s,d,ns):
    x=d
    while x and s.load(x):
        for k in s.load(x)['m']:
            if k.startswith(ns): return x,k
        x=s.load(x)['super']
    return None
def invoke(s,m,o,args):
    ps=[nd(p.n) for p in m.params]; a=[unbox(v,t) for v,t in zip(args.d if args else [],ps)]
    ns=m.name+'('+''.join(ps)+')'; s.refl.append(('invoke',m.cls,ns,repr(a)[:160]))
    hit=rets(s,m.cls,ns)
    try:
        if hit:
            meth=s.load(hit[0])['m'][hit[1]]; r=s.call(hit[0]+'->'+hit[1],([] if meth.static else [o])+a,'virtual' if not meth.static else 'static'); return boxr(r,meth.ret)
        for cand in [k for k in s.stubs if k.startswith(m.cls+'->'+ns)]+[k for k in s.stubs if k.split('->')[-1].startswith(ns) and o is not None and k.split('->')[0]==jdesc(o)]:
            inst=o is not None; r=s.stubs[cand](s,*(([o] if inst else [])+a)); return boxr(r,cand[cand.index(')')+1:])
    except JThrow as e: raise JThrow('Ljava/lang/reflect/InvocationTargetException;',None,e)
    s.unk.add(m.cls+'->'+ns); raise NotImplementedError('reflect '+m.cls+'->'+ns+' on '+repr(o)+repr(a)[:200])
def newinst(s,m,args):
    ps=[nd(p.n) for p in m.params]; a=[unbox(v,t) for v,t in zip(args.d if args else [],ps)]
    s.refl.append(('new',m.cls,''.join(ps),repr(a)[:160])); o=Obj(m.cls); s.clinit(m.cls) if s.load(m.cls) else None
    try: s.call(m.cls+'-><init>('+''.join(ps)+')V',[o]+a,'direct')
    except JThrow as e: raise JThrow('Ljava/lang/reflect/InvocationTargetException;',None,e)
    return o.f['str'] if getattr(o,'isstr',0) else getattr(o,'exc',o)
C_='Ljava/lang/Class;'; M_='Ljava/lang/reflect/Method;'; FL='Ljava/lang/reflect/Field;'; CT='Ljava/lang/reflect/Constructor;'; O_='Ljava/lang/Object;'
def fget(s,f,o):
    d=f.cls
    if s.load(d):
        s.clinit(d)
        if o is None:
            for k,v in s.st.items():
                if k.startswith(d+'->'+f.name+':'): return boxr(v,k.split(':')[1])
        else:
            for k,v in o.f.items():
                if k.startswith(f.name+':'): return boxr(v,k.split(':')[1])
    for k in s.stubs:
        if k.startswith('F:'+d+'->'+f.name+':'): return boxr(s.stubs[k](s) if o is None else s.stubs[k](s,o),k.split(':')[-1])
    raise NotImplementedError('fget '+d+'->'+f.name)
def fset(s,f,o,v):
    for k in s.st:
        if k.startswith(f.cls+'->'+f.name+':'): s.st[k]=unbox(v,k.split(':')[1]); return
    raise NotImplementedError('fset '+f.cls+f.name)
S.update({C_+'->forName('+STR+')'+C_:forname,C_+'->forName('+STR+'ZLjava/lang/ClassLoader;)'+C_:forname,
C_+'->getMethod('+STR+'['+C_+')'+M_:getm('m'),C_+'->getDeclaredMethod('+STR+'['+C_+')'+M_:getm('m'),
C_+'->getField('+STR+')'+FL:getf,C_+'->getDeclaredField('+STR+')'+FL:getf,
C_+'->getDeclaredConstructor(['+C_+')'+CT:lambda s,c,p:Member('c',nd(c.n),'<init>',p.d if p else []),C_+'->getConstructor(['+C_+')'+CT:lambda s,c,p:Member('c',nd(c.n),'<init>',p.d if p else []),
C_+'->getName()'+STR:lambda s,c:c.n,C_+'->getSimpleName()'+STR:lambda s,c:c.n.split('.')[-1],C_+'->getComponentType()'+C_:lambda s,c:JClass(jn(nd(c.n)[1:])),C_+'->isInstance('+O_+')Z':lambda s,c,o:int(s.inst(o,nd(c.n))),
M_+'->invoke('+O_+'['+O_+')'+O_:invoke,CT+'->newInstance(['+O_+')'+O_:newinst,M_+'->setAccessible(Z)V':const(None),FL+'->setAccessible(Z)V':const(None),CT+'->setAccessible(Z)V':const(None),
FL+'->get('+O_+')'+O_:fget,FL+'->getInt('+O_+')I':lambda s,f,o:fget(s,f,o).v,FL+'->getLong('+O_+')J':lambda s,f,o:fget(s,f,o).v,FL+'->set('+O_+O_+')V':fset,
O_+'-><init>()V':const(None),O_+'->getClass()'+C_:lambda s,o:JClass(jn(jdesc(o)),getattr(o,'loader',None)),O_+'->hashCode()I':lambda s,o:shash(o) if isinstance(o,str) else id(o)&0x7fffff,O_+'->equals('+O_+')Z':lambda s,a,b:int(a is b or a==b),O_+'->toString()'+STR:lambda s,o:jstr(o),
'Ljava/lang/System;->identityHashCode('+O_+')I':lambda s,o:0x2345678,'Ljava/lang/System;->currentTimeMillis()J':const(1798000000000),'Ljava/lang/System;->nanoTime()J':const(1120845123000000),
'Ljava/lang/Math;->abs(I)I':lambda s,a:abs(a),'Ljava/lang/Math;->min(II)I':lambda s,a,b:min(a,b),'Ljava/lang/Math;->max(II)I':lambda s,a,b:max(a,b)})
def arraycopy(s,a,i,b,j,n):
    if a is None or b is None: npe()
    if i<0 or j<0 or n<0 or i+n>len(a.d) or j+n>len(b.d): raise JThrow('Ljava/lang/ArrayIndexOutOfBoundsException;')
    b.d[j:j+n]=a.d[i:i+n]
S.update({'Ljava/lang/System;->arraycopy('+O_+'I'+O_+'II)V':arraycopy,'Ljava/lang/reflect/Array;->newInstance('+C_+'I)'+O_:lambda s,c,n:Arr(nd(c.n),[None if nd(c.n)[0] in 'L[' else 0]*n),'Ljava/lang/reflect/Array;->getLength('+O_+')I':lambda s,a:len(a.d),'Ljava/lang/reflect/Array;->get('+O_+'I)'+O_:lambda s,a,i:boxr(a.d[i],a.t),'Ljava/lang/reflect/Array;->set('+O_+'I'+O_+')V':lambda s,a,i,v:a.d.__setitem__(i,unbox(v,a.t)),'Ljava/util/Arrays;->fill([BB)V':lambda s,a,v:a.d.__setitem__(slice(None),[v]*len(a.d))})
T_='Ljava/lang/Throwable;'
def cause(s,e): return e.cause if isinstance(e,JThrow) else e.f.get('cause')
S.update({T_+'->getCause()'+T_:cause,'Ljava/lang/reflect/InvocationTargetException;->getCause()'+T_:cause,T_+'->addSuppressed('+T_+')V':const(None),T_+'->getMessage()'+STR:lambda s,e:e.msg})
for x in('RuntimeException','IllegalStateException','Exception','ClassNotFoundException','UnsatisfiedLinkError'):
    d='Ljava/lang/%s;'%x
    S[d+'-><init>()V']=const(None);S[d+'-><init>('+STR+')V']=lambda s,o,m:o.f.update(msg=m);S[d+'-><init>('+T_+')V']=lambda s,o,c:o.f.update(cause=c);S[d+'-><init>('+STR+T_+')V']=lambda s,o,m,c:o.f.update(msg=m,cause=c)
# collections
def hk(k): return k
for m in('Ljava/util/HashMap;','Ljava/util/Map;'):
    S.update({m+'-><init>()V':lambda s,o:o.f.update(d={}),m+'->get('+O_+')'+O_:lambda s,o,k:o.f['d'].get(k),m+'->put('+O_+O_+')'+O_:lambda s,o,k,v:o.f['d'].__setitem__(k,v),m+'->containsKey('+O_+')Z':lambda s,o,k:int(k in o.f['d'])})
for m in('Ljava/util/ArrayList;','Ljava/util/List;','Ljava/util/Collection;'):
    S.update({m+'-><init>()V':lambda s,o:o.f.update(l=[]),m+'-><init>(Ljava/util/Collection;)V':lambda s,o,c:o.f.update(l=list(c.f['l'])),m+'->add('+O_+')Z':lambda s,o,v:(o.f['l'].append(v),1)[1],m+'->size()I':lambda s,o:len(o.f['l']),m+'->get(I)'+O_:lambda s,o,i:o.f['l'][i],m+'->iterator()Ljava/util/Iterator;':lambda s,o:mkit(o.f['l'])})
def mkit(l): o=Obj('Ljava/util/Iterator;'); o.f.update(l=list(l),i=0); return o
def nxt(s,o): o.f['i']+=1; return o.f['l'][o.f['i']-1]
S.update({'Ljava/util/Iterator;->hasNext()Z':lambda s,o:int(o.f['i']<len(o.f['l'])),'Ljava/util/Iterator;->next()'+O_:nxt})
# java.util.Random (exact LCG)
R_='Ljava/util/Random;'
def rn(o,b): o.f['s']=(o.f['s']*0x5DEECE66D+0xB)&((1<<48)-1); return i32(o.f['s']>>(48-b)) if b==32 else o.f['s']>>(48-b)
def rint(s,o,n):
    if n&(n-1)==0: return i32((n*rn(o,31))>>31)
    while True:
        b=rn(o,31); v=b%n
        if b-v+(n-1)<1<<31: return v
S.update({R_+'-><init>()V':lambda s,o:o.f.update(s=0x1234),R_+'-><init>(J)V':lambda s,o,x:o.f.update(s=(x^0x5DEECE66D)&((1<<48)-1)),R_+'->setSeed(J)V':lambda s,o,x:o.f.update(s=(x^0x5DEECE66D)&((1<<48)-1)),R_+'->nextInt(I)I':rint,R_+'->nextInt()I':lambda s,o:rn(o,32),R_+'->nextBoolean()Z':lambda s,o:rn(o,1)})
# streams over the two payload files
RES={'a-':open(WORK+'a-','rb').read(),'b-':open(WORK+'b-','rb').read()}
def ras(s,c,n):
    s.refl.append(('getResourceAsStream',n)); k=n.lstrip('/')
    if k not in RES: return None
    o=Obj('Ljava/io/InputStream;'); o.f.update(b=RES[k],p=0); return o
S[C_+'->getResourceAsStream('+STR+')Ljava/io/InputStream;']=ras
def newvm():
    vm=VM(); vm.stubs=S; vm.refl=[]; return vm
