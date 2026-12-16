import sys; sys.path.insert(0,'/home/claude'); sys.path.insert(0,'/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/work')
import numpy as np, kn_space as ks, warp as wp
from load import item
def dom(si,sw): return si[np.arange(len(si)),sw.argmax(1)]
def sec(pos,mask,y,h=.05):
    m=mask&(pos[:,1]>=y-h)&(pos[:,1]<y+h)
    if m.sum()<5: return None
    q=pos[m]; return (q[:,0].min(),q[:,0].max(),q[:,2].min(),q[:,2].max())
f=lambda r:'    --    ' if r is None else '[%+.3f,%+.3f]z[%+.3f,%+.3f]'%r
id=sys.argv[1]; it=item(id)
cat='top'
kpos=wp.apply('top',it['pos'],it['si'],it['sw'])
cb=dom(it['si'],it['sw'])==0
sv=ks.SP[6]; svm=(dom(sv['si'],sv['sw'])==0)&(np.abs(sv['pos'][:,0])<.3)
kshirt=ks.KNS[8]; kp=ks.P[8]; km=(dom(kp['si'],kp['sw'])==2)   # native body bone? print distribution
print('kn shirt dom bones',np.bincount(dom(kp,)) if False else np.bincount(kp['si'][np.arange(len(kp['si'])),kp['sw'].argmax(1)],minlength=18))
for y in np.arange(1.05,1.8,.1):
    print('y=%.2f SV own %s cloth %s | KN shirt %s cloth+warp %s'%(y,f(sec(sv['pos'],svm,y)),f(sec(it['pos'],cb,y)),f(sec(kshirt,np.abs(kshirt[:,0])<.3,y)),f(sec(kpos,cb,y))))
