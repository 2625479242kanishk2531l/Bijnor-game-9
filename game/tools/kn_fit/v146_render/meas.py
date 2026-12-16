from ld import *
import sys
j,P=surv()
def dom(si,sw):
    return si[np.arange(len(si)),sw.argmax(1)]
def sect(pos,mask,y0,y1,step=.1):
    rows=[]
    for y in np.arange(y0,y1,step):
        m=mask&(pos[:,1]>=y)&(pos[:,1]<y+step)
        if m.sum()<5: rows.append((y+step/2,None)); continue
        q=pos[m]; rows.append((y+step/2,(q[:,0].min(),q[:,0].max(),q[:,2].min(),q[:,2].max(),m.sum())))
    return rows
print('TORSO body-bone: survivor prim6 (own jacket) | prim0 skin(body) | cloth')
ids=sys.argv[1:]
b6=dom(P[6]['si'],P[6]['sw'])==0
b0=dom(P[0]['si'],P[0]['sw'])==0
cl=[item(i) for i in ids]
cb=[dom(c['si'],c['sw'])==0 for c in cl]
R6=sect(P[6]['pos'],b6&(np.abs(P[6]['pos'][:,0])<.3),1.0,1.9)
R0=sect(P[0]['pos'],b0,1.0,1.9)
Rc=[sect(c['pos'],m,1.0,1.9) for c,m in zip(cl,cb)]
f=lambda r:'  --  ' if r is None else f'x[{r[0]:+.3f},{r[1]:+.3f}] z[{r[2]:+.3f},{r[3]:+.3f}]'
for k in range(len(R6)):
    print(f'y={R6[k][0]:.2f} jacket {f(R6[k][1])} | skin {f(R0[k][1])} |'+' | '.join(f(r[k][1]) for r in Rc))
