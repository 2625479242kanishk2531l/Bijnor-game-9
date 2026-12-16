"""v147 prototype of the Kotlin KnFit tops fit (shoulder retarget). Mirrors Cloth.kt knBodyFit kind 3."""
import numpy as np
from lib import *
def sstep(a,b,x):
    t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
# Kanishk shoulder joint in Survivor space (display space of the knnative mapping)
KSH=F3@PV[7]*S
SSH=np.array(SVJ['bind']['upperR'][12:15])
def body_w(sw,si,bones=(0,)):
    w=sw/np.maximum(sw.sum(1,keepdims=True),1e-9); return (w*np.isin(si,bones)).sum(1)
def top_fit(pos,si,sw,P):
    pos=pos.copy(); w0=body_w(sw,si)
    x=pos[:,0];y=pos[:,1]
    d=np.array([abs(KSH[0])-SSH[0], KSH[1]-SSH[1], KSH[2]-SSH[2]])*P.get('sh',1.0)   # dx(inward<0), dy, dz at the joint
    ax=np.abs(x); side=np.sign(x)
    g=sstep(P['gx0'],P['gx1'],ax)*sstep(P['gy0'],P['gy1'],y)
    pos[:,0]+=side*d[0]*g*w0; pos[:,1]+=d[1]*g*w0*P.get('ky',1.0); pos[:,2]+=d[2]*g*w0*P.get('kz',1.0)
    return pos
DEF=dict(gx0=0.08,gx1=0.27,gy0=1.40,gy1=1.70)
if __name__=='__main__': print('KSH',KSH,'SSH',SSH)

TORSO_Y=np.array([1.0,1.2,1.3,1.4,1.5,1.6,1.7,1.8,1.9]); TORSO_DZ=np.array([0.0,0.006,0.006,0.016,0.024,0.045,0.066,0.100,0.110])
def v136_top(pos,si,sw):
    pos=pos.copy(); w0=body_w(sw,si); pos[:,2]+=np.interp(pos[:,1],TORSO_Y,TORSO_DZ)*w0; return pos

# ---------------- objective fit metric: signed distance cloth -> character's own clothing surface (bind pose) ----------------
from scipy.spatial import cKDTree
def _surf(pos,idx):
    nor=rp.normals(pos,idx.reshape(-1,3)); return cKDTree(pos),nor
def sv_surface(prims):
    P=[];I=[];off=0
    for i in prims:
        p=SVP[i]; P.append(p['pos']); I.append(p['idx']+off); off+=len(p['pos'])
    P=np.concatenate(P); I=np.concatenate(I); return (P,)+_surf(P,I)
def kn_surface(prims):
    Mk=kn_native_mats({}); P=[];I=[];off=0
    for i in prims:
        p=kn_body_pos(i,Mk); P.append(p); I.append(KNP[i]['idx']+off); off+=len(p)
    P=np.concatenate(P); I=np.concatenate(I); return (P,)+_surf(P,I)
def signed(pos,surf):
    P,tree,nor=surf; d,i=tree.query(pos); s=np.sign(((pos-P[i])*nor[i]).sum(1)); s[s==0]=1; return s*d
def kn_cloth_bind(pos,si,sw):
    return kn_cloth_pos(pos,si,sw,kn_native_mats({}))
def band_stats(pos,sd,mask,ys,half=0.05):
    out=[]
    for y in ys:
        m=mask&(np.abs(pos[:,1]-y)<half)
        out.append((y,int(m.sum()),np.median(sd[m]) if m.sum()>8 else np.nan, np.percentile(sd[m],10) if m.sum()>8 else np.nan, np.percentile(sd[m],90) if m.sum()>8 else np.nan))
    return out
