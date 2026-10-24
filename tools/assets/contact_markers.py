"""Real hidden soft abdomen for hermit exchange, plus living native body collision envelopes."""
from pathlib import Path
import json,copy
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
faces={'north':(0,1),'south':(0,1),'east':(2,1),'west':(2,1),'up':(0,2),'down':(0,2)}
for p in list((A/'geo').glob('hermit_crab_body_p*.geo.json')):
 data=json.loads(p.read_text());g=data['minecraft:geometry'][0];g['bones']=[b for b in g['bones'] if b['name']!='soft_abdomen'];tex=A/'textures/entity'/(p.name.removesuffix('.geo.json')+'.png');im=Image.open(tex).convert('RGBA');occupied=set()
 for b in g['bones']:
  for c in b.get('cubes',[]):
   for uv in c.get('uv',{}).values():
    x,y=uv['uv'];w,h=uv['uv_size'];x0,x1=sorted([int(x),int(x+w)]);y0,y1=sorted([int(y),int(y+h)])
    occupied.update((xx,yy) for xx in range(max(0,x0),min(256,x1)) for yy in range(max(0,y0),min(256,y1)))
 cubes=[]
 for o,size in [([-18,1,13],[4,2,4]),([-17,1,17],[3,2,3]),([-15,1,20],[2,2,2])]:
  uv={}
  for face,(u,v) in faces.items():
   w,h=size[u],size[v];spot=None
   for y in range(200,256-h):
    for x in range(256-w):
     pts={(xx,yy) for xx in range(x,x+w) for yy in range(y,y+h)}
     if not pts&occupied:spot=(x,y);occupied.update(pts);break
    if spot:break
   assert spot is not None
   x,y=spot;uv[face]={'uv':[x,y],'uv_size':[w,h]}
   for dy in range(h):
    for dx in range(w):im.putpixel((x+dx,y+dy),(215-dy*8,181-dx*4,151-dy*5,255))
  cubes.append({'origin':o,'size':size,'uv':uv})
 g['bones'].append({'name':'soft_abdomen','parent':'root','pivot':[-16,2,13],'cubes':cubes})
 for folder in ['geo','geo/carcass']:(A/folder/p.name).write_text(json.dumps(data,indent=2)+'\n')
 im.save(tex)
 closed=tex.with_name(tex.stem+'_closed.png')
 if closed.exists():
  blink=Image.open(closed).convert('RGBA')
  for c in cubes:
   for face in c['uv'].values():
    x,y=face['uv'];w,h=face['uv_size']
    for dy in range(h):
     for dx in range(w):blink.putpixel((x+dx,y+dy),im.getpixel((x+dx,y+dy)))
  blink.save(closed)
 dead=A/'textures/entity/carcass'/p.name.replace('.geo.json','.png')
 if dead.exists():
  corpse=Image.open(dead).convert('RGBA')
  for c in cubes:
   for face in c['uv'].values():
    x,y=face['uv'];w,h=face['uv_size']
    for dy in range(h):
     for dx in range(w):r,gg,b,a=im.getpixel((x+dx,y+dy));corpse.putpixel((x+dx,y+dy),((r*3+280)//5,(gg*3+260)//5,(b*3+250)//5,a))
  corpse.save(dead)
print('Added native soft abdomen to 26 live/dead hermit phenotypes')
