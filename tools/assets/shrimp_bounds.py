"""Bake collision envelopes from actual closed native rigs and their rest rotations."""
from pathlib import Path
import json,ast,math
import numpy as np
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';ns={'np':np,'math':math,'json':json,'A':A}
s=(R/'tools/graphics/model_mesh.py').read_text()
for node in ast.parse(s).body:
 if isinstance(node,ast.FunctionDef) and node.name in ['trans','rotate','sample','mesh']:
  source=ast.get_source_segment(s,node)
  if node.name=='mesh':source=source.replace("  for cube in b.get('cubes',[]):", "  if name not in {'body','head','abdomen','abdomen_1','abdomen_2','abdomen_3','tail','left_tail','right_tail','left_claw','right_claw','left_striker','right_striker'}:continue\n  for cube in b.get('cubes',[]):")
  exec(compile(source,'rig-body-bounds','exec'),ns)
out={}
for m in ['chonky_shrimp','mantis_shrimp','prawn','crayfish']:
 for prefix in ['','baby/']:
  name=prefix+m;points=np.concatenate([q for q,uv,n in ns['mesh'](name)])
  if not prefix:points+=np.array([-.5,0,-.5])
  out[name]=[*points.min(0).tolist(),*points.max(0).tolist()]
(A/'biology/shrimp_body_bounds.json').write_text(json.dumps(out,indent=2)+'\n')
print('8 native body envelopes regenerated from model coordinates')
