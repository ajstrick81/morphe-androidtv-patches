from oracle import *
import glob
part,parts=int(sys.argv[1]),int(sys.argv[2])
def targets():
    out=[]
    for d in('smali/','smali_classes2/'):
        for f in glob.glob(ROOT+d+'**/*.smali',recursive=True):
            t=open(f,encoding='utf-8').read()
            if 'getParentFragment;->M0s8NeYn(' not in t and 'reflect/Member;' not in t: continue
            c=re.search(r'^\.class .*?(L\S+;)',t,re.M)[1]
            for m in re.finditer(r'^\.method [^\n]*? ?(\S+)$(.*?)^\.end method',t,re.S|re.M):
                b=m[2]
                if re.search(r'IJI\)\[Ljava/lang/Object;$',m[1]): continue
                if 'Toast;->makeText' in b or ('RuntimeException;-><init>(Ljava/lang/String;)V' in b and 'getParentFragment;->M0s8NeYn(' in b) or ('reflect/Member;' in b and 'Field;->getInt' in b): out.append((c,m[1]))
    return sorted(set(out))
FLD=['Lkotlin/reflect/jvm/internal/impl/load/java/typeEnhancement/PredefinedEnhancementInfoKt$$Lambda$28;->M135Cu0D:I','Lo/getActivity;->M1cMYXGO:I','Lcom/google/android/gms/tasks/zzt;->M135Cu0D:I','Lcom/netflix/mediaclient/media/audiorecord/JAudioRecord$$ExternalSyntheticLambda17;->N:I']
G0=time.time(); T=targets()[part::parts]; random.seed(part)
if part==0: print('total targets',len(targets()))
res=collections.Counter()
for c,m in T:
    row={}
    for bad in(0,31,'F'):
        for k in range(3):
            vm=nv(0); vm.ident=random.getrandbits(27); a=runm(vm,APP,'onCreate()V'); assert a=='ok',a
            pre=[n for n in('onCreate(Landroid/os/Bundle;)V','onStart()V') if m in('onStart()V','onResume()V') and n!=m and n in vm.load(c)['m'] and not(m=='onStart()V' and n=='onStart()V')]
            for n in pre: 
                try: runm(vm,c,n)
                except Exception: pass
            if bad=='F':
                for x in FLD: vm.st[x]=12345
            vm.bad=bad if bad!='F' else 0; vm.ident=random.getrandbits(27); vm.kf={} if k%2==0 else vm.kf; vm.checks=0; vm.reads=[]
            try: r=runm(vm,c,m)
            except Exception as e: r='HARNESS '+type(e).__name__+' '+str(e)[:80]
            row.setdefault(bad,[]).append((r,vm.checks,len(vm.reads)))
    ck=all(x[0]=='ok' for x in row[0]); fk=any(x[0]!='ok' for x in row[31]+row['F']); tch=max(x[1]+x[2] for x in row[0])
    res[('clean ok' if ck else 'clean NOT ok','control crashes' if fk else 'control silent','exercised' if tch else 'not exercised')]+=1
    if not(ck and fk and tch): print('%.0fs'%(time.time()-G0),c[1:70],m[:50],'CLEAN',sorted(set(row[0]))[:2],'| BAD',sorted(set(row[31]))[:1],'| FIELD',sorted(set(row['F']))[:1])
print(dict(res),'%.0fs'%(time.time()-G0))
