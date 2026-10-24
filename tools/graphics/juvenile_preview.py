"""Contact sheet of actual newborn resources and repaired native surface assemblies."""
from pathlib import Path
import json,math,runpy,inspect
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from model_mesh import mesh,render,rotate,trans
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/juveniles';O.mkdir(parents=True,exist_ok=True)
import juvenile_shell_preview as larvae
S=larvae.S;font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',17)
entries=[]
coastal=['clam','mussel','oyster','urchin','razor_limpet','turban_snail','murex','hermit_crab','chonky_shrimp','sea_slug','mantis_shrimp','prawn','crayfish']
for k in coastal:entries.append((k,'baby/'+k,'baby/'+k))
fauna=['sea_star','sea_cucumber','shore_crab','seahorse','forager_fish','hagfish','zooid_copepod','zooid_ostracod','zooid_krill','zooid_sea_butterfly','blue_whale','stingray','reef_echinoderm','deep_hagfish','deep_sea_cucumber']
for k in fauna:
 key=k+'_baby';model=key+('_p0' if k.startswith('zooid_') else '');tex=key+('_p0' if k.startswith('zooid_') or k in ['shore_crab','forager_fish','hagfish','deep_hagfish','blue_whale','stingray'] else '')
 entries.append((k,model,tex))
entries += [('gull','gull_baby','gull_baby'),('anemone planula','cnidarian_planula','cnidarian_planula_p0_s0'),('jellyfish planula','cnidarian_planula','cnidarian_planula_opal'),('barnacle planula','barnacle_larva','barnacle_larva_p0')]
# Matches the procedural sponge propagule, not a fabricated model.
def sponge_mesh():
 lo=[-.125,0,-.125];hi=[.125,.25,.125];faces=[]
 for axis in range(3):
  others=[i for i in range(3) if i!=axis]
  for sign in [-1,1]:
   q=[]
   for a,b in [(0,0),(1,0),(1,1),(0,1)]:
    v=lo.copy();v[axis]=lo[axis] if sign<0 else hi[axis];v[others[0]]=[lo,hi][a][others[0]];v[others[1]]=[lo,hi][b][others[1]];q.append(v)
   n=np.zeros(3);n[axis]=sign;faces.append((np.array(q),[(0,0),(.25,0),(.25,.25),(0,.25)],n))
 return faces
images=[];evidence=[]
for label,key,skin in entries+[('boring sponge propagule',None,None)]:
 meta=[];faces=mesh(key,metadata=meta) if key else sponge_mesh();tex=Image.open(A/'textures/entity'/f'{skin}.png').convert('RGBA') if skin else Image.open(__import__('io').BytesIO(S['assets'].read('assets/minecraft/textures/block/sponge.png'))).convert('RGBA')
 pts=np.concatenate([q for q,_,_ in faces]);center=(pts.max(0)+pts.min(0))/2;span=max(np.ptp(pts,axis=0))*1.25
 S['gl']('glDisable',None,[S['U']])(0x0BE2)
 if key in ('baby/mantis_shrimp','baby/turban_snail'):
  groups=larvae.separate(larvae.body(label))
  if label=='turban_snail':groups.append((larvae.shell('baby_turban_snail_shell'),Image.open(A/'textures/entity/baby_turban_snail_shell.png').convert('RGBA')))
  im=larvae.draw(groups,'')
 elif key in ('deep_sea_cucumber_baby','reef_echinoderm_baby'):
  solid=[f for f,b in zip(faces,meta) if b[0].startswith('organs_')];skinfaces=[f for f,b in zip(faces,meta) if not b[0].startswith('organs_')];eye=center+[3,2,-5];skinfaces.sort(key=lambda f:np.sum((f[0].mean(0)-eye)**2),reverse=True)
  source=inspect.getsource(render).replace('for faces,texture in groups:',"for index,(faces,texture) in enumerate(groups):\n  ns['gl']('glEnable' if index else 'glDisable',None,[ns['U']])(0x0BE2)\n  ns['gl']('glBlendFunc',None,[ns['U'],ns['U']])(0x0302,0x0303)");scope=dict(render.__globals__);exec(source,scope);im=scope['render']([(solid,tex),(skinfaces,tex)],center,span,'',S,font)
 else:
  if key=='reef_echinoderm_baby':
   eye=center+[3,2,-5];faces.sort(key=lambda f:np.sum((f[0].mean(0)-eye)**2),reverse=True)
   S['gl']('glEnable',None,[S['U']])(0x0BE2);S['gl']('glBlendFunc',None,[S['U'],S['U']])(0x0302,0x0303)
  im=render([(faces,tex)],center,span,'',S,font)
 cell=im.resize((256,256),Image.Resampling.LANCZOS);ImageDraw.Draw(cell).rectangle((0,230,256,256),fill=(13,29,38));ImageDraw.Draw(cell).text((7,233),label.replace('_',' ').title(),font=font,fill='white');images.append(cell);evidence.append({'morph':label,'model':key or 'procedural sponge propagule','texture':skin,'faces':len(faces)})
sheet=Image.new('RGB',(1536,6*256),(18,34,43))
for i,im in enumerate(images):sheet.paste(im,((i%6)*256,(i//6)*256))
draw=ImageDraw.Draw(sheet)
for j,line in enumerate(['33 newborn morphs','Each view uses its own zoom.','Native model sizes are unchanged.','Planulae and propagules follow','the existing animal life cycles.']):draw.text((800,1320+j*28),line,font=font,fill=(196,216,224))
sheet.save(O/'ALL_BABIES.png')
shrimp_sheet=Image.new('RGB',(768,256),(18,34,43))
for column,index in enumerate([8,11,12]):shrimp_sheet.paste(images[index],(column*256,0))
shrimp_sheet.save(O/'APPROVED_SHRIMP_BABIES.png')
# A deliberate opacity check on the gull's actual leg UVs, including closed skin.
g=json.loads((A/'geo/gull.geo.json').read_text())['minecraft:geometry'][0]
for suffix in ['', '_closed']:
 im=Image.open(A/'textures/entity'/('gull'+suffix+'.png')).convert('RGBA')
 for b in g['bones']:
  if not b['name'].endswith('_leg'):continue
  for c in b.get('cubes',[]):
   for f,v in c['uv'].items():
    u,y=v['uv'];w,h=v['uv_size'];tile=im.crop((u,y,u+w,y+h));assert max(tile.getchannel('A').getdata())==255,(b['name'],'transparent leg')
    if c['size'][1]>0:assert min(tile.getchannel('A').getdata())==255,(b['name'],'transparent stem')
(O/'result.json').write_text(json.dumps({'newborn_morphs':len(images),'actual_resource_meshes':evidence,'gull_leg_opacity_checked':True,'graphical_minecraft_launched':False},indent=2)+'\n');print('PASS:',len(images),'newborn previews; gull leg opacity')
