import sys; sys.path.insert(0,'/home/claude')
from rh import *
from load import item as _item
def kh(show15,ids):
    def g(cv,cam):
        for i,p in enumerate(ks.P):
            if i in (8,9,10,11,12,14,13) or (i==15 and not show15): continue
            draw(cv,ks.KNS[i],p['idx'],[.9,.3,.3] if i==15 else SK,cam)
        for id in ids:
            it=_item(id); draw(cv,headfit(id,it['pos']),it['idx'],it['col']/255.,cam)
    return g
a=r(kh(True,[]),(0,90,180),None); b=r(kh(True,['cap_brown_flat']),(0,90,180),None); c=r(kh(False,['cap_brown_flat']),(0,90,180),None)
s=Image.new('RGB',(a.size[0],a.size[1]*3)); 
for i,im in enumerate((a,b,c)): s.paste(im,(0,i*a.size[1]))
s.save(out+'kh15.png')
