import sys; sys.path.insert(0,'.')
from fit import *
from PIL import Image, ImageDraw
def cmp(id,posename,variants,out,yaw=0,H=420,W=260):
    Ms,Mk=pose(posename); it=item(id); ims=[]
    cs=(0,1.45,0); sc=H/1.1
    render(lambda cv,cam:sv_scene(cv,cam,Ms,cloths=[(it['pos'],it)]),(yaw,),'/tmp/_s.png',W=W,H=H,center=cs,scale=sc); ims.append(Image.open('/tmp/_s.png'))
    for name,fn in variants:
        pos=fn(it['pos'],it['si'],it['sw'])
        render(lambda cv,cam:kn_scene(cv,cam,Mk,cloths=[(pos,it)]),(yaw,),'/tmp/_k.png',W=W,H=H,center=cs,scale=sc)
        im=Image.open('/tmp/_k.png').copy(); ImageDraw.Draw(im).text((4,4),name,fill=(255,255,0)); ims.append(im)
    s=Image.new('RGB',(W*len(ims),H))
    for i,im in enumerate(ims): s.paste(im,(i*W,0))
    s.save(out)
if __name__=='__main__':
    cmp('t-shirt','down',[('v136',v136_top),('v147a',lambda p,si,sw:top_fit(v136_top(p,si,sw),si,sw,dict(DEF,kz=0)))],'/tmp/c1.png')
