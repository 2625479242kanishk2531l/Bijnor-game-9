"""v147: objective fit metric. Signed distance (m) of every cloth vertex to the character's OWN clothing/skull surface in bind pose
(positive = cloth outside the surface = ease). Survivor = reference. Run: python3 metrics.py"""
import sys; sys.path.insert(0,'.')
import fit
from fit import *
# --- the exact v147 Kotlin maths, ported ---
SHD_X,SHD_X1,SHD_Y0,SHD_Y1=0.0545,0.27,1.3,1.7; WK,WY0,WY1,WZC=0.07,0.90,1.08,0.01
def top_v147(pos,si,sw):
    p=v136_top(pos,si,sw); w0=body_w(sw,si); ax=np.abs(p[:,0])
    p[:,0]-=np.where(p[:,0]>=0,1,-1)*SHD_X*sstep(0,SHD_X1,ax)*sstep(SHD_Y0,SHD_Y1,p[:,1])*w0; return p
def pants_v147(pos,si,sw,base):
    p=base(pos,si,sw); f=1+WK*sstep(WY0,WY1,p[:,1]); p[:,0]*=f; p[:,2]=WZC+(p[:,2]-WZC)*f; return p
if __name__=='__main__':
    import runpy
    print('== TOPS: mean |Kanishk ease - Survivor ease| at y 1.5/1.6/1.7/1.8 (torso verts), 4 tops ==')
    svS=sv_surface([6]); knS=kn_surface([8,9,10]); ys=[1.5,1.6,1.7,1.8]
    for name,fn in (('v146 (v136 fit)',v136_top),('v147',top_v147)):
        e=[]
        for id in ['t-shirt','sweater_pack','tee_violet_plaid','tee_desert_camo']:
            it=item(id); w0=body_w(it['sw'],it['si']); S=band_stats(it['pos'],signed(it['pos'],svS),w0>.7,ys)
            c=kn_cloth_bind(fn(it['pos'],it['si'],it['sw']),it['si'],it['sw']); K=band_stats(c,signed(c,knS),w0>.7,ys)
            e.append([abs(a[2]-b[2]) for a,b in zip(S,K)])
        print('  %-16s per-height cm %s  mean %.2f cm'%(name,np.round(np.mean(e,0)*100,2),np.mean(e)*100))
