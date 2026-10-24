"""Native shell+body assemblies; includes the real oyster hinge transform."""
from pathlib import Path
import json,runpy,math
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from model_mesh import mesh,render,rotate
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/juveniles';O.mkdir(parents=True,exist_ok=True)
S=runpy.run_path(str(R/'tools/graphics/native_entity_gl.py'));font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',18)
def shell(kind,opening):
 d=json.loads((A/'shell_growth'/f'{kind}.json').read_text());out=[];hinge=np.array(d['hinge'])/16
 normals=[(0,0,-1),(0,0,1),(-1,0,0),(1,0,0),(0,-1,0),(0,1,0)];names=['north','south','west','east','down','up'];by={(tuple(v['from']),v['source']) for v in d['voxels'] if not v.get('pearl')}
 for v in d['voxels']:
  if v.get('pearl'):continue
  x,y,z=np.array(v['from'])/16;X,Y,Z=np.array(v['to'])/16
  corners=[[[X,Y,z],[x,Y,z],[x,y,z],[X,y,z]],[[x,Y,Z],[X,Y,Z],[X,y,Z],[x,y,Z]],[[x,Y,z],[x,Y,Z],[x,y,Z],[x,y,z]],[[X,Y,Z],[X,Y,z],[X,y,z],[X,y,Z]],[[x,y,z],[X,y,z],[X,y,Z],[x,y,Z]],[[x,Y,Z],[X,Y,Z],[X,Y,z],[x,Y,z]]]
  for f,n,q in zip(names,normals,corners):
   if f not in v['uv']:continue
   if (tuple(a+b for a,b in zip(v['from'],n)),v['source']) in by and all(b>a for a,b in zip(v['from'],v['to'])):continue
   q=np.array(q);n=np.array(n,dtype=float)
   if np.linalg.norm(np.cross(q[1]-q[0],q[2]-q[0]))<1e-10:continue
   if kind=='oyster_shell' and v.get('upper'):
    mat=rotate([math.radians(42*opening),0,0])[:3,:3];q=(mat@(q-hinge).T).T+hinge;n=mat@n
   u,V,U,vv=np.array(v['uv'][f])/128;out.append((q-[.5,0,.5],[(u,V),(U,V),(U,vv),(u,vv)],n))
 return out
sheet=Image.new('RGB',(1536,1024),(23,41,50))
for row,(kind,body,skin) in enumerate([('oyster_shell','oyster_body','bivalve_body_cirri'),('sea_urchin','urchin_body','bivalve_orange_cirri')]):
 for col,angle in enumerate([0,90,180]):
  m=rotate([0,math.radians(angle),0])[:3,:3];bodyfaces=[(q+[-.75,0,-7.5/16],uv,n) for q,uv,n in mesh(body)];groups=[]
  for faces,key in [(shell(kind,.12 if col==1 else 0),kind),(bodyfaces,skin)]:groups.append(([((m@q.T).T,uv,m@n) for q,uv,n in faces],Image.open(A/'textures/entity'/f'{key}.png').convert('RGBA')))
  pts=np.concatenate([q for faces,_ in groups for q,_,_ in faces]);center=(pts.max(0)+pts.min(0))/2;span=np.ptp(pts,axis=0).max()*1.25;im=render(groups,center,span,f'{kind} / {angle} degrees',S,font);sheet.paste(im,(col*512,row*512))
sheet.save(O/'SHELL_SURFACES.png');print('PASS: 6 native shell/body assembly views')
