import sys; sys.path.insert(0,'/home/claude')
from prot import *
import json, numpy as np
root='/home/claude/w/game/app/src/main/assets'
K=1.046; S=1.2048*K
def native():
    j=json.load(open('/home/claude/dec/kn_native.json'))
    b=opn(root,'models/character/kn_native.bin')
    P=[]
    for p in j['prims']:
        n=p['n']
        pos=np.frombuffer(b,'<f4',n*3,p['pos']).reshape(n,3).astype(float)
        si=np.frombuffer(b,'u1',n*4,p['si']).reshape(n,4)
        sw=np.frombuffer(b,'u1',n*4,p['sw']).reshape(n,4)
        P.append(dict(pos=pos,mat=p['mat'],si=si,sw=sw,idx=np.frombuffer(b,'<u2',p['i'],p['idx']).astype(int)))
    return j,P
def native_world(P):
    out=[]
    for p in P:
        q=p['pos']*np.array([-S,S,-S]); out.append(q)
    return out
def game(name):
    j=json.load(open(f'/home/claude/dec/{name}.json'))
    b=opn(root,'models/character/'+j['bin'])
    P=[]
    for p in j['prims']:
        n=p['n']
        pos=np.frombuffer(b,'<f4',n*3,p['pos']).reshape(n,3).astype(float)
        si=np.frombuffer(b,'u1',n*4,p['si']).reshape(n,4)
        sw=np.frombuffer(b,'u1',n*4,p['sw']).reshape(n,4)
        P.append(dict(pos=pos,mat=p['mat'],si=si,sw=sw,idx=np.frombuffer(b,'<u2',p['i'],p['idx']).astype(int)))
    return j,P
_st=None
def store():
    global _st
    if _st is None:
        j=json.load(open(root+'/store/store.json')); b=open(root+'/store/store.bin','rb').read()
        _st=(j,b)
    j,b=_st
    return j,b
def item(id):
    j,b=store()
    it=[x for x in j['items'] if x['id']==id][0]
    n=it['n']
    pos=np.frombuffer(b,'<f4',n*3,it['fit']['survivor']).reshape(n,3).astype(float)
    si=np.frombuffer(b,'u1',n*4,it['si']).reshape(n,4)
    sw=np.frombuffer(b,'u1',n*4,it['sw']).reshape(n,4)
    col=np.frombuffer(b,'u1',n*3,it['col']).reshape(n,3)
    idx=np.frombuffer(b,'<u2',it['i'],it['idx']).astype(int)
    return dict(pos=pos,si=si,sw=sw,col=col,idx=idx,it=it)
