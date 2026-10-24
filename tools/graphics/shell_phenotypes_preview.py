"""Real shell geometry/UV and Java-exported brood meshes, vanilla entity shader.
No graphical Minecraft client. Each panel has its own camera zoom.
"""
from pathlib import Path
import json,math,runpy,os
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from model_mesh import mesh,render,rotate
from urchin_nest_preview import box
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/shell-phenotypes';O.mkdir(parents=True,exist_ok=True)
S=runpy.run_path(str(R/'tools/graphics/native_entity_gl.py'));font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',17)
def shell(kind,opening=0,limit=None):
 d=json.loads((A/'shell_growth'/f'{kind}.json').read_text());out=[]
 for f in d['voxels'][:limit]:
  if f.get('pearl'):continue
  faces=box(f['from'],f['to'],{k:np.array(v)/128 for k,v in f['uv'].items()},None)
  for detail in f.get('details',[]):faces+=box(detail['from'],detail['to'],{detail['face']:np.array(detail['uv'])/128},None)
  m=rotate(np.radians(f['rotation']))[:3,:3];pv=np.array(f['pivot']);h=np.array(d['hinge']);opening_mat=rotate([math.radians(42*opening),0,0])[:3,:3]
  for q,uv,*_ in faces:
   q=(q-pv)@m.T+pv
   if opening and f.get('upper'):q=(q-h)@opening_mat.T+h
   q=(q-[8,0,8])/16;n=np.cross(q[1]-q[0],q[2]-q[0]);L=np.linalg.norm(n)
   if L>1e-9:out.append((q,uv,n/L))
 return out

def picture(groups,title,angle=0):
 m=rotate([0,math.radians(angle),0])[:3,:3];groups=[([((m@q.T).T,uv,m@n)for q,uv,n in faces],im)for faces,im in groups]
 pts=np.concatenate([q for faces,_ in groups for q,_,_ in faces]);center=(pts.min(0)+pts.max(0))/2;span=np.ptp(pts,axis=0).max()*1.35
 return render(groups,center,span,title,S,font)

def texture(key):return Image.open(A/'textures/entity'/f'{key}.png').convert('RGBA')

sheet=Image.new('RGB',(2048,2560),(23,41,50));species=['sea_urchin','clam_shell','mussel_shell','oyster_shell','razor_limpet_shell'];labels=['Urchin','Clam','Mussel','Oyster','Razor'];names=[['Purple','Green / short spines','Red / long spines','Dark / pale tips'],['Original','Cockle / brown ribs','Cream / red patches','Pale / plum rays'],['Original','Blue','Amber brown','Purple'],['Original','Ochre / growth rings','Moss / ridges','Pearl / violet flakes'],['Original','Cream / brown streaks','Grey / olive','Cream / pink']]
for row,(key,label)in enumerate(zip(species,labels)):
 geom=shell(key)
 for col in range(4):sheet.paste(picture([(shell(key+('_p'+str(col)if col else '')),texture(key+('_p'+str(col)if col else '')))],f'{label} / {chr(65+col)} / {names[row][col]}'),(col*512,row*512))
sheet.save(O/'PREVIEW_SHELL_PHENOTYPES.png')
# Both adult routes and the actual baby prefix, closed and filtering-open.
sheet=Image.new('RGB',(1536,1024),(23,41,50))
for col,key in enumerate(['oyster_shell','baby_oyster_shell','matured_baby_oyster_shell']):
 d=json.loads((A/'shell_growth'/f'{key}.json').read_text());limit=d['juvenile_count']if key=='baby_oyster_shell'else None
 for row,opening in enumerate([0,.45]):sheet.paste(picture([(shell(key,opening,limit),texture(key+'_p1'))],f'{key} / {"closed"if not opening else "filtering"}',90),(col*512,row*512))
sheet.save(O/'PREVIEW_OYSTER_CLOSURE.png')
# Physical body + shell in the exact baby carry frame (no adult tilt or scale).
sheet=Image.new('RGB',(1536,1024),(23,41,50));poses=json.loads((R/'modules/taremon-shores/build/validation/d23-wip10-baby-poses.json').read_text())['HERMIT_CRAB']
for col,key in enumerate(['baby_murex_shell','baby_mollusk_shell','baby_turban_snail_shell']):
 for row,state in enumerate(['REST','FLEE']):
  pose=poses[state][5];body=mesh('baby/hermit_crab',pose=pose);skin=texture('baby/hermit_crab_p0');im=texture(key)
  # Snail's translucent shell is shown in its separate material preview script.
  if key=='baby_turban_snail_shell':
   # Diagnostic view of geometry: an opaque material lets contact edges be seen.
   im.putalpha(255)
  carry=[(q+1/256,uv,n)for q,uv,n in shell(key)]
  label={'baby_murex_shell':'Murex','baby_mollusk_shell':'Round shell','baby_turban_snail_shell':'Snail'}[key]
  title=f'Baby hermit / {label} / {state}'
  if key=='baby_turban_snail_shell':title+='\nOpaque geometry check; game keeps transparency'
  sheet.paste(picture([(carry,im),(body,skin)],title,35),(col*512,row*512))
sheet.save(O/'PREVIEW_BABY_HERMIT_CONTACT.png')
# New volumetric eggs: these vertices and UVs come directly from production Java.
fixture=json.loads((R/'modules/taremon-shores/build/validation/shells-brood-mesh.json').read_text());sheet=Image.new('RGB',(1536,1024),(23,41,50))
for i,(name,raw)in enumerate(fixture.items()):
 faces=[]
 for f in raw:
  q=np.array(f['xyz']).reshape(4,3);uv=np.array(f['uv']).reshape(4,2);n=np.cross(q[1]-q[0],q[2]-q[0]);n/=np.linalg.norm(n);faces.append((q,uv,n))
 key='hermit'if name.startswith('hermit')else'chonky'if name.startswith('shrimp')else'hagfish'if name.startswith('hagfish')else'gastropod'
 sheet.paste(picture([(faces,texture('eggs_'+key))],name.replace('_',' ')),(i%3*512,i//3*512))
draw=ImageDraw.Draw(sheet);draw.text((1040,545),'Production geometry / native 1:1 pixels\nVanilla shader / headless render\nEach panel has its own zoom',font=font,fill='white');sheet.save(O/'PREVIEW_VOLUMETRIC_BROOD.png');print('PASS: 20 phenotypes, 6 oyster poses, 6 baby hermit contacts, 5 real brood meshes')
