import socket,struct,subprocess,base64,sys,threading
from cryptography.hazmat.primitives.asymmetric import rsa,padding,utils
from cryptography.hazmat.primitives import hashes
C=lambda s:struct.unpack('<I',s)[0]
modo=sys.argv[1]
def rd(c,n):
    b=b''
    while len(b)<n:
        x=c.recv(n-len(b)); assert x; b+=x
    return b
def msg(c):
    h=rd(c,24); cmd,a,b,n,s,m=struct.unpack('<6I',h); d=rd(c,n); assert m==cmd^0xffffffff and s==sum(d)&0xffffffff; return struct.pack('<I',cmd),a,b,d
def snd(c,cmd,a,b,d=b''): c.sendall(struct.pack('<4s5I',cmd,a,b,len(d),sum(d)&0xffffffff,C(cmd)^0xffffffff)+d)
s=socket.socket(); s.setsockopt(socket.SOL_SOCKET,socket.SO_REUSEADDR,1); s.bind(('127.0.0.1',5555)); s.listen(5)
while 1:
    c,_=s.accept()
    try:
        assert msg(c)[0]==b'CNXN'
        if modo=='auth':
            tok=bytes(range(20)); snd(c,b'AUTH',1,0,tok); k,a,_,sig=msg(c); assert (k,a)==(b'AUTH',2)
            snd(c,b'AUTH',1,0,tok); k,a,_,pk=msg(c); assert (k,a)==(b'AUTH',3)
            raw=base64.b64decode(pk.split(b' ')[0]); w,n0=struct.unpack('<2I',raw[:8]); n=int.from_bytes(raw[8:264],'little'); rr=int.from_bytes(raw[264:520],'little'); e=C(raw[520:524])
            assert w==64 and len(raw)==524 and rr==pow(2,4096,n) and (n0*n)%2**32==2**32-1
            rsa.RSAPublicNumbers(e,n).public_key().verify(sig,tok,padding.PKCS1v15(),utils.Prehashed(hashes.SHA1())); print('assinatura e chave conferem',flush=True)
        snd(c,b'CNXN',0x01000000,4096,b'device::')
        lid=50
        while 1:
            k,a,b,d=msg(c)
            if k==b'OPEN':
                lid+=1; snd(c,b'OKAY',lid,a); cmd=d[6:-1].decode(); out=subprocess.run(['sh','-c',cmd],capture_output=True); o=out.stdout+out.stderr
                print('CMD',cmd,flush=True)
                if o: snd(c,b'WRTE',lid,a,o); assert msg(c)[0]==b'OKAY'
                snd(c,b'CLSE',lid,a)
    except AssertionError as x: print('fim',repr(x),flush=True)
    except Exception as x: print('ERRO',repr(x),flush=True)
