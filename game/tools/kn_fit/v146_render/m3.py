import sys; sys.path.insert(0,'/home/claude'); sys.path.insert(0,'/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/work')
import numpy as np, kn_space as ks
def dom(p): return p['si'][np.arange(len(p['si'])),p['sw'].argmax(1)]
def sec(pos,mask,y,h=.04):
    m=mask&(pos[:,1]>=y-h)&(pos[:,1]<y+h)
    if m.sum()<8: return None
    q=pos[m]; return (np.percentile(q[:,0],1),np.percentile(q[:,0],99),np.percentile(q[:,2],1),np.percentile(q[:,2],99))
f=lambda r:'    --    ' if r is None else '[%+.3f,%+.3f]z[%+.3f,%+.3f]'%r
sv=ks.SP[6]; svm=(dom(sv)==0)
kp=ks.P[8]; kd=dom(kp); km=np.isin(kd,[0,2,3,4])
kv=ks.P[9]; kvd=dom(kv); kvm=np.isin(kvd,[0,2,3,4])
print('SV own jacket body | KN shirt body | KN vest body   (survivor space)')
for y in np.arange(1.0,1.9,.1):
    print('y=%.2f %s | %s | %s'%(y,f(sec(sv['pos'],svm,y)),f(sec(ks.KNS[8],km,y)),f(sec(ks.KNS[9],kvm,y))))
