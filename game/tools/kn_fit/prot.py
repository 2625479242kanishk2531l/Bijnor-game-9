import zlib, sys, os
SALT=0x5D17E3A9
M=0xFFFFFFFF
def descramble(path,b):
    h=0x811C9DC5
    for c in path:
        h=((h ^ ord(c))*16777619)&M
    s=(h^SALT)&M
    if s==0: s=1
    out=bytearray(len(b))
    for i,x in enumerate(b):
        s^=(s<<13)&M; s^=(s>>17); s^=(s<<5)&M
        out[i]=x^(s>>24)
    return bytes(out)
def opn(root,path):
    raw=open(os.path.join(root,path),'rb').read()
    p=descramble(path,raw)
    if path.endswith('.bin'): p=zlib.decompress(p)
    return p
