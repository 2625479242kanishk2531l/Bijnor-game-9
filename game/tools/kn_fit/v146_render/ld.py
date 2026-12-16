from p import *
import numpy as np
def surv():
    j=json.loads(opn('models/character/survivor.json')); b=opn('models/character/bin_05.bin')
    P=[]
    for p in j['prims']:
        n=p['n']
        P.append(dict(pos=np.frombuffer(b,'<f4',n*3,p['pos']).reshape(n,3).astype(float),
          si=np.frombuffer(b,'u1',n*4,p['si']).reshape(n,4),sw=np.frombuffer(b,'u1',n*4,p['sw']).reshape(n,4),
          idx=np.frombuffer(b,'<u2',p['i'],p['idx']).astype(int)))
    return j,P
_st=None
def store():
    global _st
    if _st is None:
        _st=(json.load(open(ROOT+'/store/store.json')),open(ROOT+'/store/store.bin','rb').read())
    return _st
def item(id):
    j,b=store(); it=[x for x in j['items'] if x['id']==id][0]; n=it['n']
    return dict(pos=np.frombuffer(b,'<f4',n*3,it['fit']['survivor']).reshape(n,3).astype(float),
      si=np.frombuffer(b,'u1',n*4,it['si']).reshape(n,4),sw=np.frombuffer(b,'u1',n*4,it['sw']).reshape(n,4),
      col=np.frombuffer(b,'u1',n*3,it['col']).reshape(n,3)/255.,idx=np.frombuffer(b,'<u2',it['i'],it['idx']).astype(int),it=it)
