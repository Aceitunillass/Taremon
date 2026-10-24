"""Append 0.7.6 algae portraits from exported production UV/geometry; preserve approved existing atlas slots."""
from pathlib import Path
import os,sys,json,hashlib
import numpy as np
from PIL import Image,ImageDraw,ImageFont
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=A/'textures/gui/guide'
sys.path.insert(0,str(R/'tools/graphics'))
ns={'__file__':str(R/'tools/graphics/guide_sprites.py')}
exec((R/'tools/graphics/guide_sprites.py').read_text().split('adult_metrics={}',1)[0],ns)
from fast_sprite_raster import render
ns['render']=render
rows=json.loads((A/'guide/sprites.json').read_text());data=json.loads((R/'modules/taremon-shores/build/reports/guide/procedural.json').read_text())
new={'codium','dictyota','corallina','cladophora'}
base=Image.open(O/'sprites.png').convert('RGBA');phen=Image.open(O/'phenotypes.png').convert('RGBA')
oldbase=base.copy();oldphen=phen.copy();proof=[]
def groups(key,v,shift=(0,0,0)):
 by={}
 for f in data[key+'#'+str(v)]:
  c=f['color']&0xffffffff;q=np.array(f['xyz']).reshape(4,3)+shift;uv=np.array(f['uv']).reshape(4,2);normal=np.cross(q[1]-q[0],q[2]-q[0]);by.setdefault((f['texture'],c),[]).append((q,uv,normal))
 return [(faces,ns['texture'](tex),np.array([(c>>16&255)/255,(c>>8&255)/255,(c&255)/255,(c>>24&255)/255])) for (tex,c),faces in by.items()]
def portrait(key,v):
 image=ns['fitted'](groups(key,v),[3,3,-5],18 if key.endswith('/young') else 26,True)
 image=ns['outline'](image)
 if key.endswith('/young'):image=ns['young_badge'](image)
 return image
slot=0
for row in rows:
 key=row['key'];young=key.endswith('/young');count=row['phenotypes']
 if key.split('/')[0] in new:
  image=portrait(key,0);path=O/(key.replace('/','_')+'.png');image.save(path)
  base.paste(image,((row['index']%16)*32,(row['index']//16)*32))
  if not young:
   for v in range(count):
    image=portrait(key,v);n=slot+v;phen.paste(image,((n%32)*32,(n//32)*32))
    proof.append(dict(key=key,phenotype=v,slot=n,sha256=hashlib.sha256(image.tobytes()).hexdigest()))
 if not young:slot+=count
for row in rows[:77]:
 n=row['index'];box=((n%16)*32,(n//16)*32,(n%16+1)*32,(n//16+1)*32)
 assert base.crop(box).tobytes()==oldbase.crop(box).tobytes()
for n in range(688):
 box=((n%32)*32,(n//32)*32,(n%32+1)*32,(n//32+1)*32)
 assert phen.crop(box).tobytes()==oldphen.crop(box).tobytes()
base.save(O/'sprites.png');phen.save(O/'phenotypes.png')
D=R/'docs/validation/0.7.6';D.mkdir(parents=True,exist_ok=True)
(D/'sprite-proof.json').write_text(json.dumps(dict(preserved_base_slots=77,preserved_phenotype_slots=688,new=proof),indent=2))
# Nearest-neighbour contact sheet of all seven actual model morphs, all 26 phenotypes.
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',13)
canvas=Image.new('RGB',(1120,7*174+75),'#14232b');draw=ImageDraw.Draw(canvas)
draw.text((20,15),'TAREMON SHORES 0.7.6  |  MACROALGAE',font=font,fill='#e1eddd')
draw.text((20,38),'Production geometry + native UV  |  7 morphs / 26 phenotypes each  |  1/4-block plots',font=font,fill='#a6c2bc')
for row,m in enumerate(['ulva','fucus','palmaria','codium','dictyota','corallina','cladophora']):
 y=75+row*174;draw.text((18,y),m.upper(),font=font,fill='#e1eddd')
 for v in range(26):
  x=18+(v%13)*84;Y=y+23+(v//13)*73
  im=portrait(m,v).resize((64,64),Image.Resampling.NEAREST)
  canvas.paste(im,(x,Y),im)
canvas.save(D/'macroalgae-phenotypes.png')
print('Appended 8 base portraits + 104 phenotype portraits; existing 77/688 slots unchanged.')
