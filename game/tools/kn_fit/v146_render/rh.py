import sys; sys.path.insert(0,'/home/claude')
from rk import *
from load import item as _item
out='/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/work/'
DZ={'cap_red_baseball':.065,'cap_brown_flat':.075,'cap_grey_beanie':.045}
def headfit(id,pos):
    pos=pos.copy()
    if id.startswith('hair_'): pos[:,0]*=1.06; pos[:,1]+=.008; pos[:,2]+=.088
    elif id.startswith('sunglasses_'): pos[:,2]+=.09
    else: pos[:,2]+=DZ.get(id,0)
    return pos
def head(kn,ids,hidehair):
    def g(cv,cam):
        if kn:
            for i,p in enumerate(ks.P):
                if i in (8,9,10,11,12,14,13) or (hidehair and i==15): continue
                draw(cv,ks.KNS[i],p['idx'],SK if i in(0,) else [.3,.2,.12] if i==15 else [.25,.2,.18],cam)
        else:
            for i,p in enumerate(ks.SP):
                if i in (6,7,9,8) or (hidehair and i==5): continue
                draw(cv,ks.SVS[i],p['idx'],SK if i==0 else [.25,.2,.15],cam)
        for id in ids:
            it=_item(id); pos=headfit(id,it['pos']) if kn else it['pos']
            draw(cv,pos,it['idx'],it['col'],cam)
    return g
def r(fn,yaws,o,W=260,H=300):
    ims=[]
    for y in yaws:
        cv=rp.Canvas(W,H,ss=1); cam=dict(yaw=np.radians(y),pitch=0,dist=6,center=[0,1.95,0],scale=H/.55)
        fn(cv,cam); ims.append(Image.fromarray((np.clip(cv.img,0,1)*255).astype(np.uint8)))
    w,h=ims[0].size; s=Image.new('RGB',(w*len(ims),h))
    for i,im in enumerate(ims): s.paste(im,(i*w,0))
    return s
def _main():
  rows=[]
  for ids in (['cap_brown_flat'],['cap_grey_beanie'],['hair_black_crew']):
    for kn in (False,True):
      rows.append(r(head(kn,ids,True),(0,90,180),None)); rows[-1].save(out+'h_%s_%d.png'%(ids[0],kn))
if __name__=='__main__': _main()
