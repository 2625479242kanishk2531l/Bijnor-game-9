import sys; sys.path.insert(0,'/home/claude')
import numpy as np
sys.path.insert(0,'/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/work')
import rp
from PIL import Image
import kn_space as ks
import warp as wp
from load import item as _item
SK=np.array([.77,.56,.42])
def draw(cv,pos,idx,col,cam):
    nor=rp.normals(pos,idx.reshape(-1,3)); c=np.tile(np.array(col,float),(len(pos),1)) if np.ndim(col)==1 else col
    cv.draw(pos,nor,idx.reshape(-1,3),c,cam)
def kn_body(cv,cam,hide=(8,9,10,11,12,15)):
    for i,p in enumerate(ks.P):
        if i in hide: continue
        col=[.15,.1,.08] if i in(0,) and False else (SK if i in(0,13,14) else [.25,.2,.18])
        draw(cv,ks.KNS[i],p['idx'],col,cam)
def sv_body(cv,cam,hide=(6,7,9)):
    for i,p in enumerate(ks.SP):
        if i in hide: continue
        draw(cv,ks.SVS[i],p['idx'],SK if i in(0,8) else [.25,.25,.25],cam)
def cloth(cv,cam,ids,kn,warpfn=None):
    for id in ids:
        it=_item(id); pos=it['pos'].copy(); cat=it['it'].get('cat') or 'top'
        if kn: pos=(warpfn or wp.apply)(cat if cat in('pants','shoes') else 'top',pos,it['si'],it['sw'])
        draw(cv,pos,it['idx'],it['col']/255. if it['col'].max()>1.5 else it['col'],cam)
def render(fn,yaws,out,W=330,H=640):
    ims=[]
    for y in yaws:
        cv=rp.Canvas(W,H,ss=1); cam=dict(yaw=np.radians(y),pitch=0,dist=6,center=[0,1.05,0],scale=H/2.3)
        fn(cv,cam); ims.append(Image.fromarray((np.clip(cv.img,0,1)*255).astype(np.uint8)))
    w,h=ims[0].size; s=Image.new('RGB',(w*len(ims),h))
    for i,im in enumerate(ims): s.paste(im,(i*w,0))
    s.save(out)
if __name__=='__main__':
    ids=sys.argv[2:]; tag=sys.argv[1]
    def f(kn):
        def g(cv,cam):
            (kn_body if kn else sv_body)(cv,cam); cloth(cv,cam,ids,kn)
        return g
    render(f(False),(0,90,180),f'/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/work/{tag}_sv.png')
    render(f(True),(0,90,180),f'/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/work/{tag}_kn.png')
