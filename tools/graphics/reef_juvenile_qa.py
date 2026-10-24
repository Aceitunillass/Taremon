"""Camera/animation checks for opaque juvenile organs and translucent skin."""
from pathlib import Path
import json,math,runpy,inspect
import numpy as np
from PIL import Image,ImageFont
from model_mesh import mesh,rotate,render
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/reef-juvenile';O.mkdir(parents=True,exist_ok=True)
S=runpy.run_path(str(R/'tools/graphics/native_entity_gl.py'));font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',15)
source=inspect.getsource(render).replace('for faces,texture in groups:',"for pass_index,(faces,texture) in enumerate(groups):\n  ns['gl']('glEnable' if pass_index else 'glDisable',None,[ns['U']])(0x0BE2)\n  ns['gl']('glBlendFunc',None,[ns['U'],ns['U']])(0x0302,0x0303)")
scope=dict(render.__globals__);exec(source,scope);draw=scope['render'];images=[];records=[]
for angle in range(0,360,30):
 for t in [0,.25,.5]:
  meta=[];m=rotate([0,math.radians(angle),0])[:3,:3];key='reef_echinoderm_baby_p0'
  faces=[((m@q.T).T,uv,m@n) for q,uv,n in mesh(key,clip='current_orientation',time=t,metadata=meta)]
  solid=[f for f,b in zip(faces,meta) if b[0].startswith('organs_')];skin=[f for f,b in zip(faces,meta) if not b[0].startswith('organs_')]
  points=np.concatenate([q for q,_,_ in faces]);center=(points.min(0)+points.max(0))/2;span=np.ptp(points,axis=0).max()*1.3;eye=center+[3,2,-5];skin.sort(key=lambda f:np.sum((f[0].mean(0)-eye)**2),reverse=True);tex=Image.open(A/'textures/entity'/f'{key}.png').convert('RGBA')
  im=draw([(solid,tex),(skin,tex)],center,span,'',S,font);reverse=draw([(solid[::-1],tex),(skin,tex)],center,span,'',S,font)
  instability=int(np.any(np.array(im)!=np.array(reverse),axis=2).sum());assert instability<=2,(angle,t,instability)
  blank=draw([([],tex),(skin,tex)],center,span,'',S,font);visible=int(np.any(np.array(im)!=np.array(blank),axis=2).sum());assert visible>100,(angle,t,'hidden internal organs',visible)
  images.append(im);records.append({'angle':angle,'stroke_time':t,'unstable_organ_pixels':instability,'visible_organ_pixels':visible})
sheet=Image.new('RGB',(1536,1536))
for i,im in enumerate(images):sheet.paste(im.resize((256,256)),(i%6*256,i//6*256))
sheet.save(O/'REEF_JUVENILE_CAMERA_SWEEP.png');(O/'result.json').write_text(json.dumps({'camera_animation_views':records,'graphical_minecraft_launched':False},indent=2)+'\n');print('PASS: 36 organ camera/stroke views')
