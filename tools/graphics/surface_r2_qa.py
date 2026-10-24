"""Native thin-surface regressions: neutral meshes plus representative live animation phases.
Run with OPENBLAS_NUM_THREADS=1. No Minecraft client and no alternate artwork.
"""
from pathlib import Path
import ast,json
import numpy as np
from model_mesh import mesh
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
ns={'np':np};s=(R/'tools/graphics/shrimp_geometry_qa.py').read_text()
for node in ast.parse(s).body:
 if isinstance(node,ast.FunctionDef) and node.name in ['cross2','polyarea','intersection']:exec(ast.get_source_segment(s,node),ns)
def overlaps(key,clip=None,time=0,animation=None,closed=False):
 meta=[];faces=mesh(key,clip=clip,time=time,animation_key=animation,metadata=meta)
 if closed:
  pairs=[(f,m) for f,m in zip(faces,meta) if not m[0].startswith('cirrus_')];faces=[f for f,m in pairs];meta=[m for f,m in pairs]
 quads=np.array([f[0] for f in faces]);normals=np.array([f[2] for f in faces]);same=normals@normals.T>1-1e-8;issues=[]
 for i,(q,uv,n) in enumerate(faces):
  candidate=np.flatnonzero(same[i,:i]);planar=np.max(np.abs((quads[candidate]-q[0])@n),axis=1)<1e-7 if len(candidate) else []
  axis=int(np.argmax(abs(n)));x=np.delete(q,axis,axis=1)
  for j in candidate[planar]:
   y=np.delete(quads[j],axis,axis=1)
   if np.any(x.max(0)<=y.min(0)+1e-8) or np.any(y.max(0)<=x.min(0)+1e-8):continue
   area=ns['intersection'](x,y)
   if area>1e-7:issues.append([meta[i],meta[j],float(area)])
 return issues
if __name__=='__main__':
 neutral=sorted({*A.glob('geo/cnidarian*.geo.json'),*A.glob('geo/barnacle_colony*.geo.json'),*A.glob('geo/barnacle_baby*.geo.json')});issues=[];samples=0
 for p in neutral:
  key=p.name[:-9];found=overlaps(key);samples+=1
  if found:issues.append([key,'neutral',found])
 for clip,length in [('idle',3),('feed',1.4),('retract',.5),('emerge',.82),('rest',3)]:
  for t in np.linspace(0,length,33):
   found=overlaps('cnidarian_shell_attached_polyp',clip,float(t));samples+=1
   if found:issues.append(['cnidarian_shell_attached_polyp',clip,float(t),found])
 animation=json.loads((A/'animations/barnacle_colony.animation.json').read_text())['animations']
 for p in sorted({*A.glob('geo/barnacle_colony*.geo.json'),*A.glob('geo/barnacle_baby*.geo.json')}):
  for clip in ['closed_idle','open_filtering','feeding_active']:
   for phase in [0,.25,.75]:
    t=animation[clip]['animation_length']*phase;found=overlaps(p.name[:-9],clip,t,'barnacle_colony',clip=='closed_idle');samples+=1
    if found:issues.append([p.stem,clip,t,found])
 out=R/'build/reports/graphics/surface-r2.json';out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps({'neutral_models':len(neutral),'total_pose_samples':samples,'same_facing_coplanar_overlaps':issues,'limits':'Representative poses, not every continuous pose or a full gameplay run. Opposite planula UV faces are covered by native GL culling tests.'},indent=2)+'\n');print('Native surface QA:',samples,'samples;',len(issues),'coplanar overlap cases');assert not issues
