from ld import *
import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
import sys
j,P=surv()
def run(ids,out):
    fig,ax=plt.subplots(len(ids),3,figsize=(15,7*len(ids)))
    ax=np.atleast_2d(ax)
    for r,id in enumerate(ids):
        c=item(id)
        for k,(a,b,t) in enumerate([(0,1,'front x-y'),(2,1,'side z-y')]):
            A=ax[r,k]
            for pi,col in [(0,'#bbb'),(6,'#8cf'),(7,'#8f8'),(9,'#fa8')]:
                p=P[pi]['pos']; A.scatter(p[::3,a],p[::3,b],s=.3,c=col)
            A.scatter(c['pos'][::2,a],c['pos'][::2,b],s=.4,c='r'); A.set_aspect('equal'); A.set_title(id+' '+t)
            if k==1: A.set_xlim(-.4,.4)
        # zoomed pelvis/torso front
        A=ax[r,2]
        for pi,col in [(0,'#bbb'),(6,'#8cf'),(7,'#8f8')]:
            p=P[pi]['pos']; A.scatter(p[::2,2],p[::2,1],s=.5,c=col)
        A.scatter(c['pos'][::1,2],c['pos'][::1,1],s=.6,c='r'); A.set_xlim(-.3,.3); A.set_ylim(.9,2.0); A.set_aspect('equal')
    plt.tight_layout(); plt.savefig(out,dpi=55)
run(sys.argv[2:],sys.argv[1])
