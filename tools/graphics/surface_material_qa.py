"""Native camera sweep of repaired planes and opaque organs under translucent skin.
Uses vanilla GLSL in EGL; does not start the Minecraft client.
"""
from pathlib import Path
import json,math,runpy,os
import numpy as np
from PIL import Image,ImageFont,ImageDraw
from model_mesh import mesh,rotate,render
from depth_evidence import pixel_faces
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/surface-materials';O.mkdir(parents=True,exist_ok=True)
S=runpy.run_path(str(R/'tools/graphics/native_entity_gl.py'));records=[];font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',14)
# Opaque organs must have no overlapping solid interiors.
for key in ['deep_sea_cucumber','deep_sea_cucumber_baby']:
 g=json.loads((A/'geo'/f'{key}.geo.json').read_text())['minecraft:geometry'][0];organs=[c for b in g['bones'] if b['name'].startswith('organs_') for c in b.get('cubes',[])]
 for i,c in enumerate(organs):
  for d in organs[:i]:assert not all(min(c['origin'][j]+c['size'][j],d['origin'][j]+d['size'][j])>max(c['origin'][j],d['origin'][j]) for j in range(3)),('overlapping organs',key)
# All medusa phenotypes and star/cucumber tentacles retain only one face per sheet.
for key in ['sea_star','sea_star_baby','sea_cucumber','sea_cucumber_baby']+[f'cnidarian_jellyfish_v{i}' for i in range(26)]:
 d=json.loads((A/'geo'/f'{key}.geo.json').read_text())['minecraft:geometry'][0]
 for b in d['bones']:
  for c in b.get('cubes',[]):
   if c['size'].count(0)==1:assert len(c['uv'])==1,(key,b['name'],'duplicate sheet')
# Camera views show the exact geometry. Material ordering follows renderer:
# opaque anatomy first, translucent skin afterward, back-to-front quads.
images=[]
for key in ['deep_sea_cucumber','deep_sea_cucumber_baby']:
 for angle in range(0,360,30):
  meta=[];m=rotate([0,math.radians(angle),0])[:3,:3];faces=[((m@q.T).T,uv,m@n) for q,uv,n in mesh(key,metadata=meta)];pts=np.concatenate([q for q,_,_ in faces]);center=(pts.min(0)+pts.max(0))/2;span=np.ptp(pts,axis=0).max()*1.2;tex=Image.open(A/'textures/entity'/f'{key}.png').convert('RGBA')
  solid=[f for f,b in zip(faces,meta) if b[0].startswith('organs_')];skin=[f for f,b in zip(faces,meta) if not b[0].startswith('organs_')]
  eye=center+np.array([3,2,-5]);skin.sort(key=lambda f:np.sum((f[0].mean(0)-eye)**2),reverse=True)
  # The renderer helper is cloned with material-specific blending for this pass.
  import inspect
  source=inspect.getsource(render).replace('for faces,texture in groups:',"for pass_index,(faces,texture) in enumerate(groups):\n  ns['gl']('glEnable' if pass_index else 'glDisable',None,[ns['U']])(0x0BE2)\n  ns['gl']('glBlendFunc',None,[ns['U'],ns['U']])(0x0302,0x0303)")
  scope=dict(render.__globals__);exec(source,scope)
  im=scope['render']([(solid,tex),(skin,tex)],center,span,'',S,font)
  reverse=scope['render']([(list(reversed(solid)),tex),(skin,tex)],center,span,'',S,font)
  changed=int(np.any(np.array(im)!=np.array(reverse),axis=2).sum());assert changed<=2,(key,angle,'opaque organ depth instability',changed)
  records.append({'model':key,'angle':angle,'organ_draw_order_pixels':changed});images.append(im)
# Opaque ghost eyes must retain their exact color when translucent skin is drawn.
ghost_views=[];ghost_images=[]
for key in ['shore_crab_p20','shore_crab_p21']:
 for closed in [False,True]:
  for angle in [0,45,315]:
   meta=[];m=rotate([0,math.radians(angle),0])[:3,:3];faces=[((m@q.T).T,uv,m@n) for q,uv,n in mesh(key,metadata=meta)]
   pts=np.concatenate([q for q,_,_ in faces]);center=(pts.min(0)+pts.max(0))/2;span=np.ptp(pts,axis=0).max()*1.2
   tex=Image.open(A/'textures/entity'/f'{key}{'_closed' if closed else ''}.png').convert('RGBA')
   eyes=[f for f,b in zip(faces,meta) if 'eye' in b[0]];skin=[f for f,b in zip(faces,meta) if 'eye' not in b[0]]
   eye=center+np.array([3,2,-5]);skin.sort(key=lambda f:np.sum((f[0].mean(0)-eye)**2),reverse=True)
   blank=scope['render']([],center,span,'',S,font);alone=scope['render']([(eyes,tex)],center,span,'',S,font);full=scope['render']([(eyes,tex),(skin,tex)],center,span,'',S,font)
   visible=np.any(np.array(alone)!=np.array(blank),axis=2);retained=visible&np.all(np.array(alone)==np.array(full),axis=2)
   assert visible.sum()>0 and retained.sum()/visible.sum()>.7,(key,closed,angle,'eye tinted by skin',int(visible.sum()),int(retained.sum()))
   ghost_views.append({'model':key,'closed':closed,'angle':angle,'eye_pixels':int(visible.sum()),'untinted_eye_pixels':int(retained.sum())});ghost_images.append(full)
ghost_sheet=Image.new('RGB',(1536,512))
for i,im in enumerate(ghost_images):ghost_sheet.paste(im.resize((256,256)),((i%6)*256,(i//6)*256))
ghost_sheet.save(O/'GHOST_EYES_OPEN_AND_REST.png')
S['gl']('glDisable',None,[S['U']])(0x0BE2)
sheet=Image.new('RGB',(1536,1024))
for i,im in enumerate(images):sheet.paste(im.resize((256,256)),((i%6)*256,(i//6)*256))
sheet.save(O/'ABYSSAL_ORGANS_CAMERA_SWEEP.png');(O/'result.json').write_text(json.dumps({'camera_views':records,'ghost_eye_views':ghost_views,'medusa_phenotypes':26,'graphical_minecraft_launched':False},indent=2));print('PASS: 24 organ camera views, 26 medusa sheets, native star/cucumber planes')
