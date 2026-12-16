import sys; sys.path.insert(0,'/home/claude')
from kn_space import *
def win(p,y,h,side=1):
    m=(p[:,1]>=y-h)&(p[:,1]<y+h)&(p[:,0]*side>0)
    return p[m] if m.sum()>8 else None
def meas(q): return ((q[:,2].min()+q[:,2].max())/2, q[:,2].max()-q[:,2].min(), (q[:,0].min()+q[:,0].max())/2, q[:,0].max()-q[:,0].min())
# average the two Kanishk paths (they agree within ~5 mm)
ys=[0.05,0.15,0.25,0.35,0.45,0.55,0.65,0.75,0.85,0.95,1.05,1.15,1.25]
rows=[]
for y in ys:
    s=meas(win(SVS[7],y,.07)); a=meas(win(KNS[11],y,.07)); g=meas(win(KGS[11],y,.07))
    k=[(a[i]+g[i])/2 for i in range(4)]
    sx=np.clip(k[3]/s[3],0.95,1.30); sz=np.clip(k[1]/s[1],0.95,1.30)
    rows.append((y,s[2],k[2],s[0],k[0],sx,sz))
    print('%.2f  xcS %.3f xcK %.3f  zcS %.3f zcK %.3f  sx %.2f sz %.2f'%rows[-1])
np.save('/home/claude/legtab.npy',np.array(rows))
