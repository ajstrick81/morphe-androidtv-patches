from fw2 import *
import fw2
N=int(sys.argv[1]) if len(sys.argv)>1 else 25
vm=newvm()
try: vm.clinit('Lo/getParentFragment;'); print('clinit OK')
except NotImplementedError as e: print('UNIMPL',e)
except JThrow as e:
    print('THROW',e.cls,e.msg,e.where[:6]); c=e.cause
    while c: print('  cause',c.cls,c.msg,getattr(c,'where',None)); c=c.cause
print('steps',vm.steps,'%.1fs'%(time.time()-vm.t0))
for i,d in enumerate(DEX): open(WORK+'hidden%d.dex'%i,'wb').write(d)
vm.refl=[r for r in vm.refl if r[0]!='forName' and 'put([BII)' not in str(r) and "'read([B)'" not in str(r)]
for r in vm.refl[-N:]: print(r)
