"""v147 offline fit tools. Self-contained: reads the encrypted assets straight from the project (no hard-coded /tmp paths)."""
import os, sys, json, importlib, tempfile, numpy as np
HERE=os.path.dirname(os.path.abspath(__file__))
PROJ=os.path.abspath(os.path.join(HERE,'..','..','..'))
ASSETS=os.path.join(PROJ,'app','src','main','assets')
sys.path.insert(0,os.path.join(HERE,'..')); sys.path.insert(0,os.path.join(PROJ,'tools','tops_v15'))
from prot import opn as _opn
import rp
def opn(path): return _opn(ASSETS,path)
def _prims(j,b):
    P=[]
    for p in j['prims']:
        n=p['n']
        P.append(dict(pos=np.frombuffer(b,'<f4',n*3,p['pos']).reshape(n,3).astype(float),
          si=np.frombuffer(b,'u1',n*4,p['si']).reshape(n,4),sw=np.frombuffer(b,'u1',n*4,p['sw']).reshape(n,4),
          idx=np.frombuffer(b,'<u2',p['i'],p['idx']).astype(int)))
    return P
SVJ=json.loads(opn('models/character/survivor.json')); SVP=_prims(SVJ,opn('models/character/bin_05.bin'))
KNJ=json.loads(opn('models/character/kn_native.json')); KNP=_prims(KNJ,opn('models/character/kn_native.bin'))
# kn_tmap.py reads dec/*.json relative to cwd
_t=tempfile.mkdtemp(); os.makedirs(_t+'/dec')
json.dump(SVJ,open(_t+'/dec/survivor.json','w')); json.dump(KNJ,open(_t+'/dec/kn_native.json','w'))
_cwd=os.getcwd(); os.chdir(_t)
try:
    sys.path.insert(0,os.path.join(PROJ,'tools')); tm=importlib.import_module('kn_tmap')
finally: os.chdir(_cwd)
S=tm.S; K=tm.K; T=tm.T; SB2N=tm.SB2N
TINV=[]
for n in SB2N:
    A,t=T[n]; Ai=np.linalg.inv(A); TINV.append((Ai,-Ai@t))
_sj=json.load(open(os.path.join(ASSETS,'store','store.json'))); _sb=open(os.path.join(ASSETS,'store','store.bin'),'rb').read()
ITEMS={i['id']:i for i in _sj['items']}
def item(id):
    it=ITEMS[id]; n=it['n']; b=_sb
    return dict(pos=np.frombuffer(b,'<f4',n*3,it['fit']['survivor']).reshape(n,3).astype(float),
      si=np.frombuffer(b,'u1',n*4,it['si']).reshape(n,4),sw=np.frombuffer(b,'u1',n*4,it['sw']).reshape(n,4),
      col=np.frombuffer(b,'u1',n*3,it['col']).reshape(n,3)/255.,idx=np.frombuffer(b,'<u2',it['i'],it['idx']).astype(int),it=it)

# ---------------- posing + rendering (offline, numpy) ----------------
F3=np.diag([-1.,1.,-1.])
PV=np.array(KNJ['pv']); PAR=KNJ['parents']
def rot_ax(axis,ang):
    return rp.rotm(np.asarray(axis,float)/np.linalg.norm(axis),ang)
def rot_from_to(a,b):
    return tm.rot_from_to(a,b)
def kn_native_mats(rots):
    """rots: {native bone: 3x3 world-space rotation (native frame) applied about that bone's pivot, inherited by children}. -> 18 4x4 matrices (native space)."""
    M=[None]*18
    for i in range(18):
        loc=np.eye(4)
        if i in rots:
            R=rots[i]; loc[:3,:3]=R; loc[:3,3]=PV[i]-R@PV[i]
        M[i]=loc if PAR[i]<0 else M[PAR[i]]@loc
    return M
def kn_world(p):   # native -> Survivor-scale display space
    return (p@(S*F3).T)
def kn_body_pos(prim_i,M):
    p=KNP[prim_i]; pos,_=rp.skin(p['pos'],p['si'],p['sw'],M); return kn_world(pos)
def kn_cloth_pos(pos,si,sw,M):
    """cloth bone matrix = nativeBone[SB2N[b]] * TINV[b]  (same as KnShowcase)."""
    mats=[]
    for b in range(12):
        A,t=TINV[b]; T4=np.eye(4); T4[:3,:3]=A; T4[:3,3]=t; mats.append(M[SB2N[b]]@T4)
    out,_=rp.skin(pos,si,sw,mats); return kn_world(out)
def sv_mats(rots):
    """rots: {survivor bone name: 3x3 rotation about its joint (children inherit)}"""
    angles={}
    M=[np.eye(4) for _ in range(11)]
    par={'thighL':'body','thighR':'body','shinL':'thighL','shinR':'thighR','upperL':'body','upperR':'body','foreL':'upperL','foreR':'upperR','handL':'foreL','handR':'foreR'}
    J=dict(rp.JOINT); J['handL']=J['foreL']; J['handR']=J['foreR']; J['body']=(0,0,0)
    loc={}
    for b in rp.BONES:
        L=np.eye(4)
        if b in rots:
            R=rots[b]; p=np.array(J[b]); L[:3,:3]=R; L[:3,3]=p-R@p
        loc[b]=L
    done={}
    def get(b):
        if b in done: return done[b]
        r=loc[b] if b not in par else get(par[b])@loc[b]; done[b]=r; return r
    return [get(b) for b in rp.BONES]
SK=np.array([.77,.56,.42])
def _draw(cv,pos,idx,col,cam):
    nor=rp.normals(pos,idx.reshape(-1,3)); c=np.tile(np.array(col,float),(len(pos),1)) if np.ndim(col)==1 else col
    cv.draw(pos,nor,idx.reshape(-1,3),c,cam)
def kn_scene(cv,cam,M,hide=(8,9,10,11,12,15),cloths=()):
    for i in range(16):
        if i in hide: continue
        _draw(cv,kn_body_pos(i,M),KNP[i]['idx'],SK if i in(0,13,14) else [.25,.2,.18],cam)
    for pos,it in cloths:
        _draw(cv,kn_cloth_pos(pos,it['si'],it['sw'],M),it['idx'],it['col'],cam)
def sv_scene(cv,cam,M,hide=(6,7,9),cloths=()):
    for i,p in enumerate(SVP):
        if i in hide: continue
        pos,_=rp.skin(p['pos'],p['si'],p['sw'],M)
        _draw(cv,pos,p['idx'],SK if i in(0,8) else [.25,.25,.25],cam)
    for pos,it in cloths:
        out,_=rp.skin(pos,it['si'],it['sw'],M); _draw(cv,out,it['idx'],it['col'],cam)
def render(fn,yaws,out,W=300,H=600,center=(0,1.05,0),scale=None):
    from PIL import Image
    ims=[]
    for y in yaws:
        cv=rp.Canvas(W,H,ss=1); cam=dict(yaw=np.radians(y),pitch=0,dist=6,center=list(center),scale=scale or H/2.3)
        fn(cv,cam); ims.append(Image.fromarray((np.clip(cv.img,0,1)*255).astype(np.uint8)))
    w,h=ims[0].size; s=Image.new('RGB',(w*len(ims),h))
    for i,im in enumerate(ims): s.paste(im,(i*w,0))
    s.save(out); return s

# ---------------- poses (same world-space arm directions for both characters) ----------------
_dir=lambda v:np.asarray(v,float)/np.linalg.norm(v)
def _sv_arm_dir(side):  # bind direction shoulder->elbow, display space
    a=SVJ['bind']['upper'+side][12:15]; b=SVJ['bind']['fore'+side][12:15]; return _dir(np.array(b)-np.array(a))
def _kn_arm_dir(nb):    # native bone nb (7/10) shoulder->elbow, display space
    return _dir(F3@(PV[nb+1]-PV[nb]))
def pose(name):
    """returns (Msurvivor, Mkanishk). name: bind | down | up | fwd"""
    tg={'bind':None,'down':{'L':(-.12,-1,0),'R':(.12,-1,0)},'up':{'L':(-.35,.9,.25),'R':(.35,.9,.25)},
        'fwd':{'L':(-.15,-.35,-1),'R':(.15,-.35,-1)}}[name]
    if tg is None: return sv_mats({}),kn_native_mats({})
    rs={};rk={}
    for side,nb in (('L',7),('R',10)):
        t=_dir(tg[side])
        Rs=rot_from_to(_sv_arm_dir(side),t); rs['upper'+side]=Rs
        Rd=rot_from_to(_kn_arm_dir(nb),t); rk[nb]=F3@Rd@F3
    return sv_mats(rs),kn_native_mats(rk)
