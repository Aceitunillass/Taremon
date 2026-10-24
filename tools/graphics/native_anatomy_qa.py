"""Actual native geometry/UV and vanilla entity shader previews, without a client.

Check body dimensions against atlas dimensions and cover every new eye/face in
open and resting textures. Images show native resource meshes, not mockups.
"""
from pathlib import Path
import json, math, runpy
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from model_mesh import mesh, render, rotate
from depth_evidence import pixel_faces

R = Path(__file__).resolve().parents[2]
A = R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
O = R/'build/reports/graphics/native-anatomy'; O.mkdir(parents=True, exist_ok=True)
AXES = {'north': (0,1), 'south': (0,1), 'east': (2,1), 'west': (2,1), 'up': (0,2), 'down': (0,2)}
families = ['gull','forager_fish','hagfish','deep_hagfish','blue_whale','stingray','bivalve_body','razor_limpet_body','soft_gastropod_body']
count = faces = 0
for root in ['geo','geo/carcass','geo/remains']:
 for p in (A/root).glob('*.geo.json'):
  if not any(p.name.startswith(k+'.') or p.name.startswith(k+'_') for k in families): continue
  count += 1; g = json.loads(p.read_text())['minecraft:geometry'][0]
  W=g['description']['texture_width']; H=g['description']['texture_height']
  for b in g['bones']:
   for c in b.get('cubes',[]):
    size=c['size']; assert all(x>=0 and int(x)==x for x in size), (p,b['name'],'subpixel size')
    if 0 in size: assert len(c['uv'])<=1,(p,b['name'],'coincident reverse sheet')
    for f,v in c['uv'].items():
     i,j=AXES[f];w,h=v['uv_size'];u,y=v['uv'];faces+=1
     assert [abs(w),abs(h)] == [size[i],size[j]],(p,b['name'],f,'native texel ratio')
     assert 0<=u and 0<=y and u+w<=W and y+h<=H,(p,b['name'],'atlas overflow')

S=runpy.run_path(str(Path(__file__).with_name('native_entity_gl.py')))
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',14)
entries=[('bivalve_body','bivalve_body_cirri'),('oyster_body','bivalve_body_cirri'),('urchin_body','bivalve_orange_cirri'),('razor_limpet_body','razor_limpet_body_cirri'),
         ('prawn','prawn'),('baby/prawn','baby/prawn'),('stingray_p0','stingray_p0'),
         ('stingray_baby_p0','stingray_baby_p0'),('gull','gull'),('blue_whale_p0','blue_whale_p0'),
         ('forager_fish_p0','forager_fish_p0'),('hagfish_p0','hagfish_p0'),('deep_hagfish_p0','deep_hagfish_p0')]
sheet=Image.new('RGB',(1536,len(entries)*2*404),(23,41,50));draw=ImageDraw.Draw(sheet)
comparisons=[]
for row,(key,texture) in enumerate(entries):
 for closed in [False,True]:
  path=A/'textures/entity'/f'{texture}{"_closed" if closed else ""}.png'
  image=Image.open(path).convert('RGBA')
  for col,angle in enumerate([0,90,180,270]):
   m=rotate([0,math.radians(angle),0])[:3,:3]
   metadata=[]
   geom=[((m@q.T).T,uv,m@n) for q,uv,n in mesh(key,metadata=metadata)]
   pts=np.concatenate([q for q,_,_ in geom]);center=(pts.min(0)+pts.max(0))/2;span=np.ptp(pts,axis=0).max()*1.2
   im=render([(geom,image)],center,span,'',S,font)
   rev=render([(list(reversed(geom)),image)],center,span,'',S,font)
   different=int(np.any(np.array(im)!=np.array(rev),axis=2).sum())
   evidence=[]
   assert different<=2,(key,closed,angle,'large depth-order conflict')
   for pixel in np.argwhere(np.any(np.array(im)!=np.array(rev),axis=2)):
    hits=pixel_faces(geom,center,span,pixel,metadata)
    proven=any(h[0][2] and h[3]<.1 for h in hits) or any(abs(np.dot(x[2],y[2]))<1-1e-6 for i,x in enumerate(hits) for y in hits[:i])
    assert proven,(key,closed,angle,'unproven coplanar conflict',hits)
    evidence.append({'pixel':pixel.tolist(),'surfaces':hits})
   comparisons.append({'model':key,'closed':closed,'angle':angle,'draw_order_pixels':different,'boundary_evidence':evidence})
   y=(row*2+int(closed))*404;sheet.paste(im.resize((384,384)),(col*384,y))
   draw.text((col*384+6,y+386),f'{key} / {"rest" if closed else "open"} / {angle}',fill='white',font=font)
sheet.save(O/'NATIVE_ANATOMY_ALL_SIDES.png')
result={'models':count,'native_uv_faces':faces,'shader_views':len(comparisons),
        'graphical_minecraft_launched':False,'draw_order_evidence':comparisons}
(O/'result.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
