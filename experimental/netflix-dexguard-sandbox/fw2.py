from fw import *
CTX=Obj('Landroid/app/Application;'); AI=Obj('Landroid/content/pm/ApplicationInfo;'); CL=Obj('Ldalvik/system/PathClassLoader;')
PKG='com.netflix.ninja'; APKP='/data/app/x/%s-y/base.apk'%PKG
AI.f.update({'sourceDir:'+STR:APKP,'publicSourceDir:'+STR:APKP,'nativeLibraryDir:'+STR:'/data/app/x/%s-y/lib/arm'%PKG,'dataDir:'+STR:'/data/user/0/'+PKG,'packageName:'+STR:PKG,'targetSdkVersion:I':36,'flags:I':0x20883e44&~2,'uid:I':10400,'splitSourceDirs:['+STR:None})
CX='Landroid/content/Context;'; AT='Landroid/app/ActivityThread;'
S[AT+'->currentApplication()Landroid/app/Application;']=const(CTX)
for c in(CX,'Landroid/app/Application;','Landroid/content/ContextWrapper;'):
    S.update({c+'->getApplicationContext()'+CX:const(CTX),c+'->getBaseContext()'+CX:const(CTX),c+'->getPackageName()'+STR:const(PKG),c+'->getApplicationInfo()Landroid/content/pm/ApplicationInfo;':const(AI),c+'->getClassLoader()Ljava/lang/ClassLoader;':const(CL),c+'->getPackageCodePath()'+STR:const(APKP),c+'->getPackageResourcePath()'+STR:const(APKP),c+'->toString()'+STR:const('android.app.Application@1')})
S[C_+'->getClassLoader()Ljava/lang/ClassLoader;']=const(CL)
for v,t in(('SDK_INT','I'),): S['F:Landroid/os/Build$VERSION;->SDK_INT:I']=const(34)
for k,v in {'MODEL':'onn. 4K Plus','DEVICE':'coffey','PRODUCT':'coffey','MANUFACTURER':'onn','BRAND':'onn','FINGERPRINT':'onn/coffey/coffey:14/UTT1.240131.001/1:user/release-keys','TAGS':'release-keys','TYPE':'user','HARDWARE':'amlogic','BOARD':'coffey','CPU_ABI':'armeabi-v7a','ID':'UTT1'}.items(): S['F:Landroid/os/Build;->%s:%s'%(k,STR)]=const(v)
S['F:Landroid/os/Build$VERSION;->RELEASE:'+STR]=const('14')
# files (memory only)
FS={}; F_='Ljava/io/File;'
def path(o): return o.f['path']
S.update({F_+'-><init>('+STR+')V':lambda s,o,p:o.f.update(path=p),F_+'-><init>('+F_+STR+')V':lambda s,o,d,p:o.f.update(path=path(d)+'/'+p),F_+'-><init>('+STR+STR+')V':lambda s,o,d,p:o.f.update(path=(d or '')+'/'+p),
F_+'->getPath()'+STR:lambda s,o:path(o),F_+'->getAbsolutePath()'+STR:lambda s,o:path(o),F_+'->getCanonicalPath()'+STR:lambda s,o:path(o),F_+'->getName()'+STR:lambda s,o:path(o).split('/')[-1],F_+'->length()J':lambda s,o:len(FS.get(path(o),b'')),F_+'->exists()Z':lambda s,o:int(path(o) in FS),F_+'->delete()Z':const(1),F_+'->mkdirs()Z':const(1),F_+'->mkdir()Z':const(1),F_+'->isDirectory()Z':const(0),F_+'->isFile()Z':lambda s,o:int(path(o) in FS),F_+'->canRead()Z':lambda s,o:int(path(o) in FS)})
# input streams
IS='Ljava/io/InputStream;'
def rd1(s,o):
    b,p=o.f['b'],o.f['p']
    if p>=len(b): return -1
    o.f['p']=p+1; return b[p]
def rda(s,o,a,i=0,n=None):
    n=len(a.d) if n is None else n; b,p=o.f['b'],o.f['p']; c=b[p:p+n]
    if n and not c: return -1
    a.d[i:i+len(c)]=[x-256 if x>127 else x for x in c]; o.f['p']=p+len(c); return len(c)
def skip(s,o,n): n=min(n,len(o.f['b'])-o.f['p']); o.f['p']+=n; return n
for c in(IS,'Ljava/io/DataInputStream;','Ljava/io/BufferedInputStream;','Ljava/io/FilterInputStream;','Ljava/util/zip/InflaterInputStream;','Ljava/util/zip/ZipInputStream;','Ljava/util/zip/GZIPInputStream;','Ljava/io/ByteArrayInputStream;','Ljava/io/FileInputStream;'):
    S.update({c+'->read()I':rd1,c+'->read([B)I':rda,c+'->read([BII)I':rda,c+'->close()V':const(None),c+'->available()I':lambda s,o:len(o.f['b'])-o.f['p'],c+'->skip(J)J':skip,c+'->readFully([B)V':rda,c+'->readInt()I':lambda s,o:(lambda b:struct.unpack('>i',bytes(b))[0])([rd1(s,o) for _ in range(4)]),
    c+'-><init>('+IS+')V':lambda s,o,i:o.f.update(b=i.f['b'],p=i.f['p'])})
def readall(s,i):
    if s.isa(i.cls,IS) and s.load(i.cls):
        out=bytearray()
        while True:
            a=Arr('B',[0]*8192); n=s.call(i.cls+'->read([BII)I',[i,a,0,8192],'virtual')
            if n<=0: break
            out+=by(Arr('B',a.d[:n]))
        return bytes(out)
    return i.f['b'][i.f['p']:]
def inflinit(raw):
    def g(s,o,i,*a):
        d=readall(s,i); 
        nowrap=raw or (a and isinstance(a[0],Obj) and a[0].f.get('nw'))
        o.f.update(b=zlib.decompressobj(-15 if nowrap else 15).decompress(d),p=0)
    return g
S['Ljava/util/zip/InflaterInputStream;-><init>('+IS+')V']=inflinit(False); S['Ljava/util/zip/InflaterInputStream;-><init>('+IS+'Ljava/util/zip/Inflater;)V']=inflinit(False); S['Ljava/util/zip/InflaterInputStream;-><init>('+IS+'Ljava/util/zip/Inflater;I)V']=inflinit(False)
S['Ljava/io/ByteArrayInputStream;-><init>([B)V']=lambda s,o,a:o.f.update(b=by(a),p=0); S['Ljava/io/ByteArrayInputStream;-><init>([BII)V']=lambda s,o,a,i,n:o.f.update(b=by(a)[i:i+n],p=0)
I_='Ljava/util/zip/Inflater;'
def infl(s,o,a,i=0,n=None):
    n=len(a.d) if n is None else n; z=o.f.setdefault('z',zlib.decompressobj(-15 if o.f.get('nw') else 15)); c=z.decompress(o.f.get('in',b''),n) ; o.f['in']=z.unconsumed_tail; o.f['eof']=z.eof
    a.d[i:i+len(c)]=[x-256 if x>127 else x for x in c]; o.f['tot']=o.f.get('tot',0)+len(c); return len(c)
S.update({I_+'-><init>()V':const(None),I_+'-><init>(Z)V':lambda s,o,z:o.f.update(nw=z),I_+'->setInput([B)V':lambda s,o,a:o.f.update({'in':by(a)}),I_+'->setInput([BII)V':lambda s,o,a,i,n:o.f.update({'in':by(a)[i:i+n]}),I_+'->inflate([B)I':infl,I_+'->inflate([BII)I':infl,I_+'->end()V':const(None),I_+'->finished()Z':lambda s,o:int(o.f.get('eof',0))})
B_='Ljava/io/ByteArrayOutputStream;'
def bw(s,o,a,i=0,n=None): n=len(a.d) if n is None else n; o.f['o']+=by(Arr('B',a.d[i:i+n]))
for c in(B_,'Ljava/io/FileOutputStream;','Ljava/io/OutputStream;'):
    S.update({c+'-><init>()V':lambda s,o:o.f.update(o=bytearray()),c+'-><init>(I)V':lambda s,o,n:o.f.update(o=bytearray()),c+'-><init>('+F_+')V':lambda s,o,f:o.f.update(o=FS.setdefault(path(f),bytearray())),c+'->write([B)V':bw,c+'->write([BII)V':bw,c+'->write(I)V':lambda s,o,v:o.f['o'].append(v&255),c+'->toByteArray()[B':lambda s,o:ba(bytes(o.f['o'])),c+'->close()V':const(None),c+'->flush()V':const(None),c+'->size()I':lambda s,o:len(o.f['o']),c+'->getFD()Ljava/io/FileDescriptor;':lambda s,o:Obj('Ljava/io/FileDescriptor;')})
S['Ljava/io/FileDescriptor;->sync()V']=const(None)
# buffers + class loaders: capture loaded dex
BB='Ljava/nio/ByteBuffer;'
def wrap(s,a,*r): o=Obj(BB); b=by(a); o.f.update(b=b[r[0]:r[0]+r[1]] if r else b); return o
S.update({BB+'->wrap([B)'+BB:wrap,BB+'->wrap([BII)'+BB:wrap,BB+'->allocateDirect(I)'+BB:lambda s,n:wrap(s,Arr('B',[])),BB+'->put([B)'+BB:lambda s,o,a:(o.f.update(b=o.f['b']+by(a)),o)[1],BB+'->position(I)Ljava/nio/Buffer;':lambda s,o,n:o})
DEX=[]
def cap(s,o,*a):
    for x in a:
        for y in (x.d if isinstance(x,Arr) else [x]):
            if isinstance(y,Obj) and y.cls==BB: DEX.append(y.f['b']); print('*** captured in-memory dex',len(y.f['b']),y.f['b'][:8])
            elif isinstance(y,str) and y in FS: DEX.append(bytes(FS[y])); print('*** captured dex file',y,len(FS[y]))
    o.f['n']=len(DEX); s.loaders.append(o)
VM.loaders=[]
for sig in('('+BB+'Ljava/lang/ClassLoader;)V','(['+BB+'Ljava/lang/ClassLoader;)V','(['+BB+STR+'Ljava/lang/ClassLoader;)V'): S['Ldalvik/system/InMemoryDexClassLoader;-><init>'+sig]=cap
for c in('DexClassLoader','PathClassLoader'):
    for sig in('('+STR+STR+STR+'Ljava/lang/ClassLoader;)V','('+STR+'Ljava/lang/ClassLoader;)V'): S['Ldalvik/system/%s;-><init>%s'%(c,sig)]=cap
S['Ljava/lang/ClassLoader;->getParent()Ljava/lang/ClassLoader;']=const(CL)
S['Ljava/lang/ClassLoader;->getSystemClassLoader()Ljava/lang/ClassLoader;']=const(CL)
# digest / cipher
MD='Ljava/security/MessageDigest;'
def mdg(s,n): o=Obj(MD); o.f.update(n=n.replace('-','').lower(),b=b''); return o
def mdd(s,o,*a):
    if a: o.f['b']+=by(a[0])
    r=hashlib.new(o.f['n'],o.f['b']).digest(); o.f['b']=b''; return ba(r)
S.update({MD+'->getInstance('+STR+')'+MD:mdg,MD+'->update([B)V':lambda s,o,a:o.f.update(b=o.f['b']+by(a)),MD+'->update([BII)V':lambda s,o,a,i,n:o.f.update(b=o.f['b']+by(a)[i:i+n]),MD+'->digest()[B':mdd,MD+'->digest([B)[B':mdd})
def fobj(p): o=Obj(F_); o.f.update(path=p); return o
for c in(CX,'Landroid/app/Application;'):
    for n,p in(('getFilesDir','/files'),('getCacheDir','/cache'),('getCodeCacheDir','/code_cache'),('getNoBackupFilesDir','/no_backup'),('getDataDir','')): S[c+'->'+n+'()'+F_]=(lambda p:lambda s,*a:fobj('/data/user/0/'+PKG+p))(p)
    S[c+'->getDir('+STR+'I)'+F_]=lambda s,o,n,m:fobj('/data/user/0/'+PKG+'/app_'+n)
S[F_+'->getParentFile()'+F_]=lambda s,o:fobj(path(o).rsplit('/',1)[0]); S[F_+'->getParent()'+STR]=lambda s,o:path(o).rsplit('/',1)[0]
S[F_+'->createTempFile('+STR+STR+F_+')'+F_]=lambda s,a,b,d:fobj(path(d)+'/'+a+'1'+(b or '.tmp'))
S[F_+'->toURI()Ljava/net/URI;']=lambda s,o:o
U_='Ljava/net/URL;'
def geturl(s,c,n):
    k=n.lstrip('/')
    if k not in RES: return None
    o=Obj(U_); o.f.update(u='jar:file:'+APKP+'!/'+k,path='jar:file:'+APKP+'!/'+k,k=k); return o
S[C_+'->getResource('+STR+')'+U_]=geturl
S.update({U_+'->toString()'+STR:lambda s,o:o.f['u'],U_+'->toExternalForm()'+STR:lambda s,o:o.f['u'],U_+'->getPath()'+STR:lambda s,o:o.f['u'][4:],U_+'->getFile()'+STR:lambda s,o:o.f['u'][4:],U_+'->getProtocol()'+STR:const('jar'),U_+'->openStream()'+IS:lambda s,o:ras(s,None,o.f['k'])})
APKZ=zipfile.ZipFile(WORK+'base.apk'); APKB=open(WORK+'base.apk','rb').read(); FS[APKP]=APKB
Z_='Ljava/util/zip/ZipFile;'; ZE='Ljava/util/zip/ZipEntry;'
def zent(s,o,n):
    s.refl.append(('zip.getEntry',n))
    try: i=APKZ.getinfo(n)
    except KeyError: return None
    e=Obj(ZE); e.f.update(i=i); return e
def zis(s,o,e): r=Obj(IS); r.f.update(b=APKZ.read(e.f['i'].filename),p=0); return r
for z in(Z_,'Ljava/util/jar/JarFile;'):
    S.update({z+'-><init>('+F_+')V':const(None),z+'-><init>('+STR+')V':const(None),z+'->getEntry('+STR+')'+ZE:zent,z+'->getInputStream('+ZE+')'+IS:zis,z+'->close()V':const(None),z+'->entries()Ljava/util/Enumeration;':lambda s,o:mkit([(lambda e:(e.f.update(i=i),e)[1])(Obj(ZE)) for i in APKZ.infolist()])})
S.update({ZE+'->getName()'+STR:lambda s,e:e.f['i'].filename,ZE+'->getSize()J':lambda s,e:e.f['i'].file_size,ZE+'->getTime()J':const(0),ZE+'->getCrc()J':lambda s,e:e.f['i'].CRC,ZE+'->getCompressedSize()J':lambda s,e:e.f['i'].compress_size})
def binit(s,o,i,*a):
    if s.load(i.cls): o.f.update(b=readall(s,i),p=0)
    else: o.f.update(b=i.f['b'],p=i.f['p'])
    o.f['in:'+IS]=i
S['Ljava/io/BufferedInputStream;-><init>('+IS+'I)V']=binit
for c in('Ljava/io/BufferedInputStream;','Ljava/io/DataInputStream;','Ljava/util/zip/ZipInputStream;'): S[c+'-><init>('+IS+')V']=binit
def filt(s,o,i): o.f['in:'+IS]=i; o.f.update(b=i.f.get('b',b''),p=i.f.get('p',0))
S['Ljava/io/FilterInputStream;-><init>('+IS+')V']=filt
S[IS+'-><init>()V']=const(None)
def readall(s,i):
    if s.load(i.cls):
        out=bytearray(); ref=i.cls+'->read([BII)I'
        while True:
            a=Arr('B',[0]*4096); n=s.call(ref,[i,a,0,4096],'virtual')
            if n<0: break
            out+=by(Arr('B',a.d[:n]))
            if n==0: break
        return bytes(out)
    return i.f['b'][i.f['p']:]
ZS='Ljava/util/zip/ZipInputStream;'; ZIPS=[]
def zsinit(s,o,i): o.f['all']=readall(s,i); ZIPS.append(o.f['all']); print('*** zip stream',len(o.f['all']),o.f['all'][:8]); o.f.update(z=zipfile.ZipFile(io.BytesIO(o.f['all'])),n=0)
def zsnext(s,o):
    l=o.f['z'].infolist()
    if o.f['n']>=len(l): return None
    e=Obj(ZE); e.f['i']=l[o.f['n']]; o.f['n']+=1; o.f.update(b=o.f['z'].read(e.f['i'].filename),p=0); print('*** zip entry',e.f['i'].filename,len(o.f['b']),o.f['b'][:8]); return e
S[ZS+'-><init>('+IS+')V']=zsinit; S[ZS+'->getNextEntry()'+ZE]=zsnext; S[ZS+'->closeEntry()V']=const(None)
S[BB+'->put([BII)'+BB]=lambda s,o,a,i,n:(o.f.update(b=o.f['b']+by(Arr('B',a.d[i:i+n]))),o)[1]
for n in('position(I)Ljava/nio/Buffer;','flip()Ljava/nio/Buffer;','rewind()Ljava/nio/Buffer;','clear()Ljava/nio/Buffer;'): S['Ljava/nio/Buffer;->'+n]=S[BB+'->'+n]=lambda s,o,*a:o
S[BB+'->limit(I)Ljava/nio/Buffer;']=lambda s,o,n:o
DP='Ldalvik/system/DexPathList;'; DE='Ldalvik/system/DexPathList$Element;'
def plist(s,o):
    if 'pl' not in o.f:
        p=Obj(DP); p.f['dexElements:['+DE]=Arr(DE,[Obj(DE)]); o.f['pl']=p
    return o.f['pl']
S['F:Ldalvik/system/BaseDexClassLoader;->pathList:'+DP]=plist
_of=fset
def fset2(s,f,o,v):
    if o is not None:
        for k in list(o.f):
            if k.startswith(f.name+':'): o.f[k]=unbox(v,k.split(':')[1]); return
        if s.load(f.cls):
            o.f[f.name+':'+O_]=v; return
    return _of(s,f,o,v)
S[FL+'->set('+O_+O_+')V']=fset2
_fg=fget
def fget2(s,f,o):
    if isinstance(o,Obj):
        for k,v in o.f.items():
            if isinstance(k,str) and k.startswith(f.name+':'): return boxr(v,k.split(':')[1])
    return _fg(s,f,o)
S[FL+'->get('+O_+')'+O_]=fget2; S[FL+'->getInt('+O_+')I']=lambda s,f,o:fget2(s,f,o).v; S[FL+'->getLong('+O_+')J']=lambda s,f,o:fget2(s,f,o).v
S['Ljava/lang/ClassLoader;-><init>(Ljava/lang/ClassLoader;)V']=lambda s,o,p:o.f.update(parent=p); S['Ljava/lang/ClassLoader;-><init>()V']=const(None)
NE='Ldalvik/system/DexPathList$NativeLibraryElement;'
def plist(s,o):
    if 'pl' not in o.f:
        p=Obj(DP); l=Obj('Ljava/util/ArrayList;'); l.f['l']=[fobj('/data/app/x/%s-y/lib/arm'%PKG)]
        p.f.update({'dexElements:['+DE:Arr(DE,[Obj(DE)]),'nativeLibraryDirectories:Ljava/util/List;':l,'nativeLibraryPathElements:['+NE:Arr(NE,[Obj(NE)])}); o.f['pl']=p
    return o.f['pl']
S['F:Ldalvik/system/BaseDexClassLoader;->pathList:'+DP]=plist
S[O_+'->getClass()'+C_]=lambda s,o:JClass(jn(jdesc(o)))
def lc(s,o,n,*a):
    n=n.replace('/','.'); s.refl.append(('loadClass',n)); d='L'+n.replace('.','/')+';'
    if s.load(d) or n.startswith(('java.','android.','dalvik.')): return JClass(n)
    raise JThrow('Ljava/lang/ClassNotFoundException;',n)
LC_='Ljava/lang/ClassLoader;'
S[LC_+'->loadClass('+STR+')'+C_]=lc; S[LC_+'->loadClass('+STR+'Z)'+C_]=lc
S[LC_+'->findLoadedClass('+STR+')'+C_]=const(None)
CB='Ljava/nio/CharBuffer;'
def acb(s,o): r=Obj(CB); b=o.f['b']; r.f.update(c=[b[i]<<8|b[i+1] for i in range(0,len(b)-1,2)],p=0); return r
def cbget(s,o,a,i=0,n=None):
    n=len(a.d) if n is None else n; a.d[i:i+n]=o.f['c'][o.f['p']:o.f['p']+n]; o.f['p']+=n; return o
S.update({BB+'->asCharBuffer()'+CB:acb,CB+'->get([C)'+CB:cbget,CB+'->get([CII)'+CB:cbget,CB+'->length()I':lambda s,o:len(o.f['c']),CB+'->remaining()I':lambda s,o:len(o.f['c'])-o.f['p'],
'Ljava/util/Map;->clear()V':lambda s,o:o.f['d'].clear(),'Ljava/lang/Exception;->printStackTrace()V':const(None),'Ljava/lang/ClassNotFoundException;->getSuppressed()[Ljava/lang/Throwable;':lambda s,e:Arr('Ljava/lang/Throwable;',[]),'F:Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;':const(Box('Z',0)),'F:Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;':const(Box('Z',1)),
C_+'->getSuperclass()'+C_:lambda s,c:JClass(jn(s.load(nd(c.n))['super'])) if s.load(nd(c.n)) else JClass('java.lang.Object'),
'Ljava/lang/IllegalArgumentException;-><init>('+STR+')V':lambda s,o,m:o.f.update(msg=m)})
S[F_+'->canWrite()Z']=const(1); S[F_+'->canExecute()Z']=const(1); S[F_+'->setReadOnly()Z']=const(1)
S[LC_+'->getParent()'+LC_]=const(None)
import os
_ra=readall
def readall(s,i):
    if i.cls=='Lo/getRetainInstance;':   # cache the app cipher's output, keyed by its input
        q=i
        for v in i.f.values():
            if isinstance(v,Obj) and 'b' in v.f and v.cls.startswith('Ljava/io'): q=v
        k=WORK+'stream_%s.bin'%hashlib.sha256(bytes(q.f.get('b',b''))).hexdigest()[:16]
        if q is not i and os.path.exists(k): return open(k,'rb').read()
        r=_ra(s,i)
        if q is not i: open(k,'wb').write(r)
        return r
    return _ra(s,i)
RT='Ljava/lang/Runtime;'
S.update({RT+'->getRuntime()'+RT:const(Obj(RT)),RT+'->totalMemory()J':const(48234496),RT+'->freeMemory()J':const(8388608),RT+'->maxMemory()J':const(268435456),RT+'->availableProcessors()I':const(4),'Landroid/os/Process;->getStartElapsedRealtime()J':const(1120844000),'Landroid/os/Process;->getStartUptimeMillis()J':const(1120844000),'Landroid/view/MotionEvent;->axisFromString(Ljava/lang/String;)I':const(-1)})
