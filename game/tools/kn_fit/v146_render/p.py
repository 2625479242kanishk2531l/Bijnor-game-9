import sys,os,zlib,json
sys.path.insert(0,'/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/proj/game/tools/kn_fit')
from prot import descramble
ROOT='/tmp/claude-0/-home-claude/e3c4653f-6df5-5e3b-9de6-f2b20beb7315/scratchpad/proj/game/app/src/main/assets'
def opn(path):
    raw=open(os.path.join(ROOT,path),'rb').read()
    p=descramble(path,raw)
    if path.endswith('.bin'): p=zlib.decompress(p)
    return p
