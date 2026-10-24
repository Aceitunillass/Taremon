"""Cosmetic A-Z barnacle phenotypes, native texels; no changes to ecology or genetics.
Real genera inspire appearances only. These are not implementations of their life cycles.
"""
from pathlib import Path
from PIL import Image
import json,math
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
NAMES=['Ivory acorn','Crimson fan','Golden fan','Rose fan','Violet fan','Intertidal chalk','Intertidal sandstone','Intertidal ribbed','Intertidal slate','Intertidal weathered','Stalked ivory','Stalked ochre','Stalked rose plates','Stalked dark plates','Stalked banded','Crown ivory','Crown ridged','Crown sandstone','Crown slate','Crown weathered','Drifting white plates','Drifting pearl','Drifting copper stalk','Drifting banded','Drifting slate plates','Drifting rose plates']
CIRRI=[(174,127,91),(190,62,65),(219,177,64),(211,116,150),(145,103,170)]
SHELLS=[(203,199,180),(190,175,143),(213,211,197),(143,151,155),(175,164,147)]
FACES=['north','south','west','east','up','down']
def build(variant):
 family=0 if variant<5 else 1 if variant<10 else 2 if variant<15 else 3 if variant<20 else 4
 n=variant%5; tissue=CIRRI[n];shell=SHELLS[n];im=Image.new('RGBA',(256,256));px=im.load();cursor=[0,0,0]
 def uv(width,height,color,salt=0):
  width=max(1,round(width));height=max(1,round(height));x,y,row=cursor
  if x+width+1>=256:x=0;y+=row+1;row=0
  assert y+height<256
  for dy in range(height):
   for dx in range(width):
    # Native one-pixel growth marks, face-edge shadows and restrained highlights.
    noise=((dx*17+dy*7+salt*11+variant*3)%7)-3
    light=(12 if dy==0 else -12 if dy==height-1 else 0)+(5 if dx==0 else -5 if dx==width-1 else 0)
    band=-9 if (dy+salt)%3==2 else 0
    px[x+dx,y+dy]=tuple(max(0,min(255,c+noise+light+band)) for c in color)+(255,)
  cursor[:]=[x+width+1,y,max(row,height)]
  return {'uv':[x,y],'uv_size':[width,height]}
 def cube(origin,size,color,salt=0,flat=None):
  dx,dy,dz=size;dims={'north':(dx,dy),'south':(dx,dy),'west':(dz,dy),'east':(dz,dy),'up':(dx,dz),'down':(dx,dz)}
  maps={f:uv(*dims[f],color,salt+i) for i,f in enumerate(FACES) if dims[f][0]>0 and dims[f][1]>0 and (flat is None or f==flat)}
  return {'origin':origin,'size':size,'uv':maps}
 cells=set();stalk=set()
 def box(x,y,z,w,h,d,material=False):
  for a in range(x,x+w):
   for b in range(y,y+h):
    for c in range(z,z+d):(stalk if material else cells).add((a,b,c))
 if family==0:
  box(-2,0,-2,4,1,4)
  for x in range(-2,2):
   for z in range(-2,2):
    if x in [-2,1] or z in [-2,1]:box(x,1,z,1,2,1)
  top=3
 elif family==1:
  box(-3,0,-3,6,1,6)
  for y,width in [(1,5),(2,4),(3,4)]:
   lo=-width//2
   for x in range(lo,lo+width):
    for z in range(lo,lo+width):
     if x in [lo,lo+width-1] or z in [lo,lo+width-1]:box(x,y,z,1,1,1)
  top=4
 elif family==2:
  height=4;box(-2,0,-2,4,height,4,True)
  box(-2,height,-1,4,1,2)
  for y,width in [(height+1,4),(height+2,4),(height+3,2)]:
   lo=-width//2
   for x in range(lo,lo+width):
    for z in [-1,0]:
     box(x,y,z,1,1,1)
  top=height+4
 elif family==3:
  box(-3,0,-3,6,1,6)
  for y in [1,2,3]:
   for x in range(-3,3):
    for z in range(-3,3):
     if (abs(x+.5)>1.5 or abs(z+.5)>1.5) and not(abs(x+.5)>1.5 and abs(z+.5)>1.5 and y>1):box(x,y,z,1,1,1)
  top=4
 else:
  height=4;box(-2,0,-2,4,height,4,True)
  for y,width in [(height,2),(height+1,4),(height+2,4),(height+3,2)]:
   lo=-width//2
   for x in range(lo,lo+width):
    for z in [-1,0]:
     box(x,y,z,1,1,1)
  top=height+4
 body=[];allcells=cells|stalk
 # Unit cubes expose only their outer faces: no duplicated internal/coplanar polygons.
 normals={'north':(0,0,-1),'south':(0,0,1),'west':(-1,0,0),'east':(1,0,0),'up':(0,1,0),'down':(0,-1,0)}
 remaining=set(allcells);i=0
 while remaining:
  x,y,z=min(remaining);material=(x,y,z) in stalk;available=stalk if material else cells
  w=1
  while (x+w,y,z) in remaining and (x+w,y,z) in available:w+=1
  d=1
  while all((a,y,z+d) in remaining and (a,y,z+d) in available for a in range(x,x+w)):d+=1
  h=1
  while all((a,y+h,c) in remaining and (a,y+h,c) in available for a in range(x,x+w) for c in range(z,z+d)):h+=1
  occupied={(a,b,c) for a in range(x,x+w) for b in range(y,y+h) for c in range(z,z+d)};remaining-=occupied
  color=(102+5*n,72+3*n,59+4*n) if material else shell
  c=cube([x,y,z],[w,h,d],color,i);i+=1
  # GeckoLib mirrors Bedrock X faces: west is x+w, east is x.
  # Clip partially covered faces too, retaining the original native UV orientation.
  for f,entry in list(c['uv'].items()):
   fw,fh=entry['uv_size']; exposed=set()
   for u in range(fw):
    for v in range(fh):
     neighbor={'north':(x+u,y+v,z-1),'south':(x+u,y+v,z+d),
      'west':(x+w,y+v,z+u),'east':(x-1,y+v,z+u),
      'up':(x+u,y+h,z+v),'down':(x+u,y-1,z+v)}[f]
     if neighbor not in allcells:exposed.add((u,v))
   if len(exposed)==fw*fh:continue
   c['uv'].pop(f)
   while exposed:
    u,v=min(exposed);rw=1
    while (u+rw,v) in exposed:rw+=1
    rh=1
    while all((a,v+rh) in exposed for a in range(u,u+rw)):rh+=1
    exposed-={(a,b) for a in range(u,u+rw) for b in range(v,v+rh)}
    origin,size={
     'north':([x+u,y+v,z],[rw,rh,0]),'south':([x+u,y+v,z+d],[rw,rh,0]),
     'west':([x+w,y+v,z+u],[0,rh,rw]),'east':([x,y+v,z+u],[0,rh,rw]),
     'up':([x+u,y+h,z+v],[rw,0,rh]),'down':([x+u,y,z+v],[rw,0,rh])}[f]
    tu=fw-u-rw if f in ['north','west','up','down'] else u
    tv=v if f=='down' else fh-v-rh
    body.append({'origin':origin,'size':size,'uv':{f:{
     'uv':[entry['uv'][0]+tu,entry['uv'][1]+tv],'uv_size':[rw,rh]}}})
  if c['uv']:body.append(c)
 bones=[{'name':'root','pivot':[0,0,0]},{'name':'body','parent':'root','pivot':[0,0,0],'cubes':body}]
 for side in [-1,1]:
  # A calcified plate has a native one-pixel edge: visible from below and at grazing angles.
  half=2 if family==3 else 1
  x=-half if side<0 else 0
  c=cube([x,top+.03125,-half],[half,1,2*half],tuple(max(0,v-20) for v in shell))
  bones.append({'name':'plate_'+str(side),'parent':'body','pivot':[side*half,top,0],'cubes':[c]})
 for i in range(4):
  x=(i-1.5)*.5;z=.0 if i%2==0 else .5;length=3 if family in [2,4] else 4
  cubes=[cube([x,top,z],[0,length,1],tissue,i,flat='east')]
  # Distinct comb/feather spacing, kept connected to the native central strip.
  levels=[1,length-1] if n%2==0 else list(range(1,length))
  for level in levels:
   for branch in [-1,1]:cubes.append(cube([x,top+level,z+branch],[0,1,1],tissue,i+level,flat='east'))
  for c in cubes:c.update(rotation=[0,-35+70*i/3,0],pivot=[x,top,z+.5])
  bones.append({'name':f'cirrus_{i}','parent':'body','pivot':[x,top,z],'cubes':cubes})
 geo={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':f'geometry.barnacle_colony_p{variant}','texture_width':256,'texture_height':256,'visible_bounds_width':2,'visible_bounds_height':2,'visible_bounds_offset':[0,.5,0]},'bones':bones}]}
 return geo,im,family
if __name__=='__main__':
 manifest=[]
 for v in range(26):
  geo,im,family=build(v);(A/'geo'/f'barnacle_colony_p{v}.geo.json').write_text(json.dumps(geo,separators=(',',':'))+'\n');im.save(A/'textures/entity'/f'barnacle_colony_p{v}.png')
  manifest.append({'phenotype':v,'allele':chr(65+v),'name':NAMES[v],'appearance_family':family,'cosmetic_only':True})
 (A/'guide/barnacle_phenotypes.json').write_text(json.dumps(manifest,indent=2)+'\n')
 print('26 cosmetic barnacle phenotypes; native-pixel geometry and texture atlases')
