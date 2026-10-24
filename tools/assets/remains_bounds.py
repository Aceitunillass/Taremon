from pathlib import Path
import json,math,numpy as np
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
def trans(v):
 m=np.eye(4);m[:3,3]=v;return m
def rot(v):
 x,y,z=v;cx,sx=math.cos(x),math.sin(x);cy,sy=math.cos(y),math.sin(y);cz,sz=math.cos(z),math.sin(z)
 return np.array([[cz,-sz,0,0],[sz,cz,0,0],[0,0,1,0],[0,0,0,1]])@np.array([[cy,0,sy,0],[0,1,0,0],[-sy,0,cy,0],[0,0,0,1]])@np.array([[1,0,0,0],[0,cx,-sx,0],[0,sx,cx,0],[0,0,0,1]])
report={}
for folder in ['carcass','remains']:
 for p in (A/'geo'/folder).rglob('*.geo.json'):
  bones=json.loads(p.read_text())['minecraft:geometry'][0]['bones'];by={b['name']:b for b in bones};mats={}
  def matrix(b):
   name=b['name']
   if name in mats:return mats[name]
   pivot=np.array(b.get('pivot',[0,0,0]),float)/16;pivot[0]*=-1;v=np.radians(b.get('rotation',[0,0,0]));v[:2]*=-1
   m=(matrix(by[b['parent']]) if b.get('parent') in by else np.eye(4))@trans(pivot)@rot(v)@trans(-pivot);mats[name]=m;return m
  out={}
  for b in bones:
   pts=[]
   for c in b.get('cubes',[]):
    if not c.get('uv'):continue
    o=np.array(c['origin'],float)/16;s=np.array(c['size'],float)/16;pv=np.array(c.get('pivot',[0,0,0]),float)/16;pv[0]*=-1;v=np.radians(c.get('rotation',[0,0,0]));v[:2]*=-1;m=matrix(b)@trans(pv)@rot(v)@trans(-pv)
    for i in range(8):
     q=o+s*np.array([i&1,(i>>1)&1,(i>>2)&1]);q[0]*=-1;pts.append((m@np.array([*q,1]))[:3])
   if pts:
    pts=np.array(pts);out[b['name']]=np.concatenate([pts.min(0),pts.max(0)]).tolist()
  report[p.relative_to(A).as_posix()]=out
(A/'biology/remains_bounds.json').write_text(json.dumps(report,separators=(',',':')));print('Native descriptors',len(report))
