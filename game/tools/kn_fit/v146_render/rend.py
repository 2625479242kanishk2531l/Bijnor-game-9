from ld import *
import rp, sys
from PIL import Image
j,P=surv()
SK=np.array([.77,.56,.42])
def prim_draw(cv,p,col,cam,mats=None,pos=None):
    pos=p['pos'] if pos is None else pos
    nor=rp.normals(pos,p['idx'].reshape(-1,3))
    c=np.tile(np.array(col,float),(len(pos),1)) if np.ndim(col)==1 else col
    cv.draw(pos,nor,p['idx'].reshape(-1,3),c,cam)
def scene(items,yaw,out,own=(),W=380,H=700,warp=None):
    cv=rp.Canvas(W,H,ss=1)
    cam=dict(yaw=yaw,pitch=0,dist=6,center=[0,1.05,0],scale=W*2.0)
    cam['scale']=H/2.3*1.0
    for pi in (0,1,2,3,4,5,8):
        prim_draw(cv,P[pi],SK if pi in(0,8) else [.2,.2,.2],cam)
    for pi in own: prim_draw(cv,P[pi],[.6,.6,.7],cam)
    for it,pos in items:
        prim_draw(cv,dict(idx=it['idx']),it['col'],cam,pos=pos)
    return cv
def sheet(items_fn,name,own=(),yaws=(0,90,180,270)):
    ims=[]
    for y in yaws:
        cv=scene(items_fn(),np.radians(y),None,own=own); 
        ims.append(cv.save('/dev/null.png') if False else Image.fromarray((np.clip(cv.img,0,1)*255).astype(np.uint8)))
    w,h=ims[0].size; s=Image.new('RGB',(w*len(ims),h))
    for i,im in enumerate(ims): s.paste(im,(i*w,0))
    s.save(name)
if __name__=='__main__':
    ids=sys.argv[2:]
    sheet(lambda:[(item(i),item(i)['pos']) for i in ids],sys.argv[1])
