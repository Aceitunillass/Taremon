"""Native larval plane separation through exported real feeding/rest/flee poses."""
from pathlib import Path
import ast,json,math
import numpy as np
from model_mesh import mesh
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';ns={'np':np}
s=(R/'tools/graphics/shrimp_geometry_qa.py').read_text()
for node in ast.parse(s).body:
 if isinstance(node,ast.FunctionDef) and node.name in ['cross2','polyarea','intersection']:exec(ast.get_source_segment(s,node),ns)
poses=json.loads((R/'modules/taremon-shores/build/validation/d23-wip10-baby-poses.json').read_text());issues=[];samples=0
for key in ['mantis_shrimp','turban_snail']:
 geo=json.loads((A/'geo/baby'/f'{key}.geo.json').read_text())['minecraft:geometry'][0];by={b['name']:b for b in geo['bones']}
 for state,frames in poses[key.upper()].items():
  for frame,p in enumerate(frames):
   meta=[];faces=mesh('baby/'+key,pose=p,metadata=meta);samples+=1
   # The live renderer explicitly hides children of resting/retracted bones.
   def hidden(name):
    while name:
     if p.get(name,{}).get('hidden'):return True
     name=by[name].get('parent')
    return False
   visible=[(f,m) for f,m in zip(faces,meta) if not hidden(m[0])];faces=[f for f,m in visible];meta=[m for f,m in visible]
   quads=np.array([f[0] for f in faces]);normals=np.array([f[2] for f in faces]);same=normals@normals.T>1-1e-8
   for i,(q,uv,n) in enumerate(faces):
    candidate=np.flatnonzero(same[i,:i]);planar=np.max(np.abs((quads[candidate]-q[0])@n),axis=1)<1e-7 if len(candidate) else []
    axis=int(np.argmax(abs(n)));a=np.delete(q,axis,axis=1)
    for j in candidate[planar]:
     b=np.delete(quads[j],axis,axis=1)
     if np.any(a.max(0)<=b.min(0)+1e-8) or np.any(b.max(0)<=a.min(0)+1e-8):continue
     area=ns['intersection'](a,b)
     if area>1e-7:issues.append([key,state,frame,meta[i],meta[j],float(area)])
report={'samples':samples,'same_facing_coplanar_overlaps':issues,'graphical_client_launched':False};out=R/'build/reports/graphics/juveniles/larval-surfaces.json';out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps(report,indent=2));print(json.dumps(report));assert not issues
