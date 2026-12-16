import sys; sys.path.insert(0,'/home/claude')
from load import *
import kn_tmap as kt
j,P=native(); sj,SP=game('survivor'); kj,KP=game('kanishk')
def dom(p): return p['si'][np.arange(len(p['si'])),p['sw'].argmax(1)]
def nat_to_surv(pos,si,sw):
    sw=sw.astype(float); s=sw.sum(1,keepdims=True); s[s==0]=1; sw=sw/s
    out=np.zeros_like(pos)
    for i in range(18):
        A,t=kt.T[i]; q=pos@A.T+t
        wb=np.zeros(len(pos))
        for k in range(4): wb+=sw[:,k]*(si[:,k]==i)
        out+=q*wb[:,None]
    return out
KNS=[nat_to_surv(p['pos'],p['si'],p['sw']) for p in P]      # knnative surfaces in survivor input space
KGS=[p['pos']*K for p in KP]                                # kanishk game-model surfaces (x K) in survivor input space
SVS=[p['pos'] for p in SP]
