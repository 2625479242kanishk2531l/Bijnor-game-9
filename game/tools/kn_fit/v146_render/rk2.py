import sys; sys.path.insert(0,'/home/claude')
from rk import *
tag=sys.argv[1]; ids=sys.argv[2:]
out='/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/work/'
def f(kn):
    def g(cv,cam):
        (kn_body if kn else sv_body)(cv,cam); cloth(cv,cam,ids,kn)
    return g
render(f(False),(20,90),out+tag+'_sv.png',W=300,H=600)
render(f(True),(20,90),out+tag+'_kn.png',W=300,H=600)
