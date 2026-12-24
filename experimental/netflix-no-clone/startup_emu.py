# Run Netflix's own nativeGibbonStartup (ARM machine code) with a fake JNI and a chosen certificate.
# Reports what it asks for and whether it goes on to start the engine.
import sys,struct
from elftools.elf.elffile import ELFFile
from unicorn import *
from unicorn.arm_const import *
lib,cert,thumb=sys.argv[1],open(sys.argv[2],'rb').read(),sys.argv[3]=='thumb'
FN,ENGINE,REJECT,GLOB=[int(x,16) for x in sys.argv[4:8]]
B=0x40000000; T=0x70000000; H=0x60000000; ST=0x7f000000
uc=Uc(UC_ARCH_ARM,UC_MODE_THUMB if thumb else UC_MODE_ARM)
raw=open(lib,'rb').read(); e=ELFFile(open(lib,'rb'))
segs=[s for s in e.iter_segments() if s['p_type']=='PT_LOAD']
end=max(s['p_vaddr']+s['p_memsz'] for s in segs); uc.mem_map(B,(end+0xffff)&~0xffff)
for s in segs: uc.mem_write(B+s['p_vaddr'],raw[s['p_offset']:s['p_offset']+s['p_filesz']])
uc.mem_map(0,0x1000); uc.mem_map(T,0x2000); uc.mem_map(H,0x10000); uc.mem_map(ST,0x100000)
uc.mem_write(T,struct.pack('<I',0xe12fff1e)*0x400)           # every JNI slot is just "bx lr"
env=H; tbl=H+0x100; uc.mem_write(env,struct.pack('<I',tbl)); uc.mem_write(tbl,b''.join(struct.pack('<I',T+4*i) for i in range(256)))
CERT=H+0x2000; uc.mem_write(CERT,cert); STR=H+0x1000; uc.mem_write(STR,b'x\0')
SVC,CLS,PM,PI,SIGS,SIG,BYTES,ANY=range(0x101,0x109); MID_EVT=0x900
uc.mem_write(B+GLOB+4,struct.pack('<II',CLS,MID_EVT))
strs={}; mids={}; out={'end':'returned without starting the engine'}
def cstr(a): b=bytes(uc.mem_read(a,200)); return b[:b.index(0)].decode()
def u32(a): return struct.unpack('<I',uc.mem_read(a,4))[0]
def jni(uc,addr,size,_):
    if not T<=addr<T+0x400: return
    i=(addr-T)//4; r=[uc.reg_read(x) for x in (UC_ARM_REG_R0,UC_ARM_REG_R1,UC_ARM_REG_R2,UC_ARM_REG_R3)]; v=0
    if i==31: v=CLS
    elif i in(33,94):
        n=cstr(r[2]); v=0x200+len(mids); mids[v]=n
    elif i==35:
        n=mids[r[2]]
        if n=='getPackageInfo': print('   asks: getPackageInfo("%s", 0x%x)'%(strs[u32(r[3])],u32(r[3]+4)))
        v={'getPackageManager':PM,'getPackageInfo':PI,'toByteArray':BYTES}[n]
    elif i==95: assert mids[r[2]]=='signatures'; v=SIGS
    elif i==167: v=0x300+len(strs); strs[v]=cstr(r[1])
    elif i==169: v=STR
    elif i==171: v=1 if r[1]==SIGS else len(cert)
    elif i==173: v=SIG
    elif i==184: v=CERT
    elif i in(15,16,17,22,23,170,192,228): v=0
    else: print('   other JNI call',i)
    uc.reg_write(UC_ARM_REG_R0,v)
def code(uc,addr,size,_):
    a=addr-B
    if a==ENGINE: out['end']='STARTS THE ENGINE'; uc.emu_stop()
    elif a==REJECT:
        out['end']='REJECTED: takes the onJniEvent(4, -1) path, engine never started'; uc.emu_stop()
    elif addr<0x1000: print('   unresolved import, lr=',hex(uc.reg_read(UC_ARM_REG_LR)-B)); uc.emu_stop()
uc.hook_add(UC_HOOK_CODE,jni,begin=T,end=T+0x400); uc.hook_add(UC_HOOK_CODE,code)
sp=ST+0x80000; uc.mem_write(sp,struct.pack('<5I',0x401,0x402,1,0,0))
for reg,v in ((UC_ARM_REG_SP,sp),(UC_ARM_REG_R0,env),(UC_ARM_REG_R1,SVC),(UC_ARM_REG_R2,ANY),(UC_ARM_REG_R3,0x400),(UC_ARM_REG_LR,T+0x1000)): uc.reg_write(reg,v)
try: uc.emu_start(B+FN+(1 if thumb else 0),T+0x1000,count=3000000)
except UcError as x: out['end']='emulation error %s at %s'%(x,hex(uc.reg_read(UC_ARM_REG_PC)-B))
print('   result:',out['end'])
