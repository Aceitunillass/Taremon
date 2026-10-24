"""Preview the actual repaired models and pastel ray textures; no Minecraft client."""
from pathlib import Path
import json,runpy,math,inspect
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from model_mesh import mesh,render,rotate
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/surface-feedback';O.mkdir(parents=True,exist_ok=True)
S=runpy.run_path(str(R/'tools/graphics/native_entity_gl.py'));font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',18)
entries=[('Manta / blue-grey','stingray_p0','stingray_p0',False),('Manta / charcoal','stingray_p1','stingray_p1',False),('Manta / slate','stingray_p2','stingray_p2',False),('Manta / mouth and gills','stingray_p0','stingray_p0',True),('Gull / adult bill raised 2 pixels','gull','gull',False),('Baby whale / continuous head','blue_whale_baby','blue_whale_baby_p0',False),('Baby mantis / separated eyes','baby/mantis_shrimp','baby/mantis_shrimp',False),('Reef juvenile / opalescent','reef_echinoderm_baby_p0','reef_echinoderm_baby_p0',False),('Razor limpet / beige tissue','razor_limpet_body','razor_limpet_body_cirri',False)]
sheet=Image.new('RGB',(1536,1536));checks=[]
for i,(title,key,skin,underside) in enumerate(entries):
 meta=[];faces=mesh(key,metadata=meta);tex=Image.open(A/'textures/entity'/f'{skin}.png').convert('RGBA')
 if underside:
  m=rotate([math.pi,0,0])[:3,:3];faces=[((m@q.T).T,uv,m@n) for q,uv,n in faces]
 pts=np.concatenate([q for q,_,_ in faces]);center=(pts.max(0)+pts.min(0))/2;span=max(np.ptp(pts,axis=0))*1.25
 S['gl']('glDisable',None,[S['U']])(0x0BE2)
 if key.startswith('reef_'):
  solid=[f for f,tag in zip(faces,meta) if tag[0].startswith('organs_')];skinfaces=[f for f,tag in zip(faces,meta) if not tag[0].startswith('organs_')];eye=center+[3,2,-5];skinfaces.sort(key=lambda f:np.sum((f[0].mean(0)-eye)**2),reverse=True)
  src=inspect.getsource(render).replace('for faces,texture in groups:',"for index,(faces,texture) in enumerate(groups):\n  ns['gl']('glEnable' if index else 'glDisable',None,[ns['U']])(0x0BE2)\n  ns['gl']('glBlendFunc',None,[ns['U'],ns['U']])(0x0302,0x0303)")
  scope=dict(render.__globals__);exec(src,scope);im=scope['render']([(solid,tex),(skinfaces,tex)],center,span,title,S,font)
 else:
  im=render([(faces,tex)],center,span,title,S,font)
 sheet.paste(im,(i%3*512,i//3*512));checks.append({'model':key,'texture':skin,'faces':len(faces)})
sheet.save(O/'SURFACE_CORRECTIONS.png');(O/'result.json').write_text(json.dumps({'actual_mesh_views':checks,'graphical_minecraft_launched':False},indent=2)+'\n');print('PASS: 9 actual resource previews')
