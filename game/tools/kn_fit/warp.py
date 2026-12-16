import numpy as np
LEGT=np.load('/home/claude/legtab.npy')   # y,xcS,xcK,zcS,zcK,sx,sz
FS=0.75
def lerp(tab_y,tab_v,y): return np.interp(y,tab_y,tab_v)
TORSO_Y=[1.0,1.2,1.3,1.4,1.5,1.6,1.7,1.8,1.9]
TORSO_DZ=[0.0,0.006,0.006,0.016,0.024,0.045,0.066,0.100,0.110]
def leg_warp(v,side):   # side=+1 right (x>0)
    y=v[:,1]; ax=np.abs(v[:,0])
    xcS=lerp(LEGT[:,0],LEGT[:,1],y); xcK=lerp(LEGT[:,0],LEGT[:,2],y)
    zcS=lerp(LEGT[:,0],LEGT[:,3],y); zcK=lerp(LEGT[:,0],LEGT[:,4],y)
    sx=1+FS*(lerp(LEGT[:,0],LEGT[:,5],y)-1); sz=1+FS*(lerp(LEGT[:,0],LEGT[:,6],y)-1)
    out=v.copy()
    out[:,0]=side*(xcK+(ax-xcS)*sx)
    out[:,2]=zcK+(v[:,2]-zcS)*sz
    return out
def torso_warp(v):
    out=v.copy(); out[:,2]+=lerp(TORSO_Y,TORSO_DZ,v[:,1]); return out
# shoes
SH=dict(xc_s=0.156,xc_k=0.1135,zc_s=-0.065,zc_k=-0.111,sz=1.10,sy=1.09)
def shoe_warp(v,side):
    out=v.copy(); ax=np.abs(v[:,0])
    out[:,0]=side*(SH['xc_k']+(ax-SH['xc_s']))
    out[:,2]=SH['zc_k']+(v[:,2]-SH['zc_s'])*SH['sz']
    out[:,1]=v[:,1]*SH['sy']
    return out
def bw(si,sw):
    sw=sw.astype(float); s=sw.sum(1,keepdims=True); s[s==0]=1; sw=sw/s
    W=np.zeros((len(si),12))
    for k in range(4):
        for i in range(len(si)): W[i,si[i,k]]+=sw[i,k]
    return W
def apply(cat,v,si,sw):
    W=bw(si,sw)
    w0=W[:,0]; wL=W[:,1]+W[:,3]; wR=W[:,2]+W[:,4]
    out=v.copy()
    if cat=='shoes':
        sgn=np.where(wR>=wL,1,-1)
        a=shoe_warp(v,1); b=shoe_warp(v,-1)
        t=np.where((sgn>0)[:,None],a,b)
        wt=(wL+wR)[:,None]
        return v+(t-v)*wt
    # tops / pants
    tw=torso_warp(v)
    out=v+(tw-v)*w0[:,None]
    if cat=='pants':
        sgn=np.where(wR>=wL,1,-1)
        a=leg_warp(v,1); b=leg_warp(v,-1)
        t=np.where((sgn>0)[:,None],a,b)
        out=out+(t-v)*(wL+wR)[:,None]
    return out
