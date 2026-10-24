"""Restore the supplied juvenile Chonky silhouette; derive only prawn/crayfish.
Run immediately after shrimp.py, before bounds and carcass authoring.
The approved source is native geometry, never an adult scaled down.
"""
from pathlib import Path
import json,copy
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';REF=R/'art/reference/shrimp/baby-chonky-approved'
reference=json.loads((REF/'chonky_shrimp.geo.json').read_text())
for key in ['chonky_shrimp','prawn','crayfish']:
 d=copy.deepcopy(reference);g=d['minecraft:geometry'][0];g['description']['identifier']='geometry.baby_'+key;by={b['name']:b for b in g['bones']}
 # Shared joints keep the old native positions during feeding/head turns.
 by['head']['parent']='body';by['abdomen']['parent']='body'
 for side in ['left','right']:
  by[side+'_claw']['parent']='head';by[side+'_leg']['parent']='body'
  # The reference ribbon reaches into the head at z=-3; rotate at that root.
  by[side+'_feeler']['pivot'][2]=-3
 for c in by['eyes']['cubes']:
  if c['size'][0]==0:c['origin'][0]=(-1 if c['origin'][0]<0 else 1)*(2+1/32)
 if key=='crayfish':
  for cube,x in zip(by['eyes']['cubes'],[-2,1]):cube.update(origin=[x,4,-4-1/32],size=[1,1,0],uv={'north':{'uv':[84,0],'uv_size':[1,1]}})
  by['eyes']['pivot']=[0,4.5,-4-1/32]
 if key!='chonky_shrimp':
  # Four flat pleopods supply a krill-like juvenile silhouette without an adult
  # head, bulky eyes or solid tail fan. Roots lie on the actual abdomen wall.
  for side,sign in [('left',1),('right',-1)]:
   for i in range(2):
    p=[sign,2,2.5+i];u=90+(i+(0 if sign==1 else 2))*3
    g['bones'].append({'name':side+'_swimmeret_'+str(i),'parent':'abdomen','pivot':p,'rotation':[0,0,sign*22],'cubes':[{'origin':[p[0] if sign>0 else p[0]-1,0,p[2]],'size':[1,2,0],'uv':{'north':{'uv':[u,0],'uv_size':[1,2]}}}]})
 im=Image.open(REF/'chonky_shrimp.png').convert('RGBA')
 if key!='chonky_shrimp':
  base=(207,165,121) if key=='prawn' else (161,75,58)
  for b in g['bones']:
   for c in b.get('cubes',[]):
    for face,uv in c['uv'].items():
     u,v=uv['uv'];w,h=uv['uv_size']
     for y in range(h):
      for x in range(w):
       shade=(12 if face=='up' else -15 if face=='down' else 5-5*y)+(x%2)*3
       color=(15,15,20,255) if b['name']=='eyes' else tuple(max(0,min(255,q+shade)) for q in base)+(255,)
       im.putpixel((u+x,v+y),color)
 closed=im.copy();lid=(218,172,139) if key=='chonky_shrimp' else (207,165,121) if key=='prawn' else (161,75,58)
 for c in by['eyes']['cubes']:
  for uv in c['uv'].values():
   u,v=uv['uv'];closed.putpixel((u,v),(*lid,255))
 for folder in ['geo','geo/carcass']:(A/folder/'baby'/f'{key}.geo.json').write_text(json.dumps(d,indent=2)+'\n')
 if key=='chonky_shrimp':(A/'textures/entity/baby'/f'{key}.png').write_bytes((REF/'chonky_shrimp.png').read_bytes())
 else:im.save(A/'textures/entity/baby'/f'{key}.png')
 closed.save(A/'textures/entity/baby'/f'{key}_closed.png')
 dead=closed.copy();dead.putdata([((r*3+280)//5,(g*3+260)//5,(b*3+250)//5,a) for r,g,b,a in dead.getdata()]);dead.save(A/'textures/entity/carcass/baby'/f'{key}.png')
print('Approved baby Chonky restored; prawn/crayfish derive its 4-pixel body, planar eyes and tail')
