"""Camera and animation regression for all 26 medusa phenotypes, in native EGL."""
from pathlib import Path
import json,math,runpy
import numpy as np
from PIL import Image
from model_mesh import mesh,rotate,render
from depth_evidence import pixel_faces
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/jellyfish-surfaces';O.mkdir(parents=True,exist_ok=True);S=runpy.run_path(str(R/'tools/graphics/native_entity_gl.py'));records=[]
for i in range(26):
 key=f'cnidarian_jellyfish_v{i}';tex=Image.open(A/'textures/entity'/f'{key}_opal.png').convert('RGBA')
 for clip,time in [(None,0),('swim',.37),('rest',.71)]:
  for angle in [0,90,180,270]:
   meta=[];m=rotate([0,math.radians(angle),0])[:3,:3];faces=[((m@q.T).T,uv,m@n) for q,uv,n in mesh(key,clip=clip,time=time,metadata=meta)];pts=np.concatenate([q for q,_,_ in faces]);center=(pts.min(0)+pts.max(0))/2;span=np.ptp(pts,axis=0).max()*1.2
   im=render([(faces,tex)],center,span,'',S);rev=render([(list(reversed(faces)),tex)],center,span,'',S);changed=np.argwhere(np.any(np.array(im)!=np.array(rev),axis=2));evidence=[]
   for pixel in changed:
    hits=pixel_faces(faces,center,span,pixel,meta);proven=any(h[0][2] and h[3]<.1 for h in hits) or any(abs(np.dot(x[2],y[2]))<1-1e-6 for j,x in enumerate(hits) for y in hits[:j]);assert proven,(key,clip,time,angle,pixel.tolist(),'coplanar visible surfaces',hits);evidence.append({'pixel':pixel.tolist(),'surfaces':hits})
   records.append({'model':key,'clip':clip or 'bind','time':time,'angle':angle,'edge_pixels':len(changed),'boundary_evidence':evidence})
   if clip is None and angle==0:im.save(O/f'{key}.png')
(O/'result.json').write_text(json.dumps({'views':len(records),'phenotypes':26,'graphical_minecraft_launched':False,'comparisons':records},indent=2));print('PASS',len(records),'medusa camera/animation views')
