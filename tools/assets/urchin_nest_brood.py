"""Final native-pixel urchin, dedicated nest and brood surfaces.
Run after juvenile_shells.py. Immutable CLEAR inputs retain every shell index,
material cost, growth limit and historical save mapping. No renderer scaling.
"""
from pathlib import Path
from copy import deepcopy
import json, zipfile, math
from PIL import Image
R=Path(__file__).resolve().parents[2]
A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
BASE=zipfile.ZipFile(R/'art/reference/urchin-nest/clear-shells.zip')
AX={'north':(0,1),'south':(0,1),'west':(2,1),'east':(2,1),'down':(0,2),'up':(0,2)}
PALETTE=[(55,29,72),(72,36,94),(90,46,115),(107,58,132),(126,76,150),(147,97,168)]
def pigment(x,y,spine=False):
 # Longitudinal spine bands and gently mottled violet test, not a checkerboard.
 k=(x//3+y//5+(x*17+y*11)%7)%len(PALETTE)
 c=PALETTE[k];return (*c,255)
def atlas():
 im=Image.new('RGBA',(128,128))
 for y in range(128):
  for x in range(128):im.putpixel((x,y),pigment(x,y))
 for i in range(5):
  c=(75+i*18,37+i*15,96+i*19,255)
  im.putpixel((120,i),c);im.putpixel((115+i,10),c)
 return im

def surface_uv(f):
 s=[b-a for a,b in zip(f['from'],f['to'])];uv={}
 for face,(i,j)in AX.items():
  if s[i]<=0 or s[j]<=0:continue
  if 0 in s and face!={0:'west',1:'up',2:'north'}[s.index(0)]:continue
  u=(round(f['from'][0])*7+round(f['from'][2])*3)%96;v=(round(f['from'][1])*7)%96
  uv[face]=[u,v,u+s[i],v+s[j]]
 f['uv']=uv

def add_spines(d,limit):
 vs=d['voxels'][:limit];solid={tuple(f['from']):f for f in vs if all(b>a for a,b in zip(f['from'],f['to']))}
 count=0
 bounds=[(min(p[i]for p in solid),max(p[i]for p in solid))for i in range(3)]
 for pos,f in solid.items():
  x,y,z=pos;sz=[b-a for a,b in zip(f['from'],f['to'])]
  if sz!=[1,1,1]:continue
  f.pop('details',None);details=[]
  def plane(a,b,face):
   nonlocal count
   w,h=(b[i]-a[i] for i in AX[face]);u=(int(x)*9+int(z)*5)%100;v=(int(y)*9)%100
   uv=[120,0,121,h] if h>1 else [115,10,115+w,11] if w>1 else [120,0,121,1]
   details.append({'from':a,'to':b,'face':face,'uv':uv});count+=1
  # A single sheet per spine, rooted perpendicular to the test, no reverse copy.
  if (x,y+1,z)not in solid and (int(x)+int(z))%2==0:
   h=2+(int(x)*3+int(z))%3;plane([x,y+1,z+.5],[x+1,y+1+h,z+.5],'north')
  if y>=2 and int(y)%2==0:
   for dx in [-1,1]:
    if x==bounds[0][0 if dx<0 else 1] and int(z)%2==0:
     h=2+(int(y)+int(z))%3;edge=x+(1 if dx>0 else 0);plane([edge if dx>0 else edge-h,y,z+.5],[edge+h if dx>0 else edge,y+1,z+.5],'north')
   for dz in [-1,1]:
    if z==bounds[2][0 if dz<0 else 1] and int(x)%2==1:
     h=2+(int(y)+int(x))%3;edge=z+(1 if dz>0 else 0);plane([x+.5,y,edge if dz>0 else edge-h],[x+.5,y+1,edge+h if dz>0 else edge],'west')
  if details:f['details']=details
 return count

for key in ['sea_urchin','baby_sea_urchin']:
 d=json.loads(BASE.read(key+'.json'));im=atlas();limit=d.get('juvenile_count',d['count'])
 if key.startswith('baby_'):
  # 92 native construction fragments: fuller square test, still hollow below.
  coords=[(x,y,z)for y in range(1,4)for x in range(5,11)for z in range(5,11)if x in [5,10]or z in [5,10]]
  coords += [(x,4,z)for x in range(5,11)for z in range(5,11)if not(x in [5,10]and z in [5,10])]
  assert len(coords)==limit==92
  for f,o in zip(d['voxels'][:limit],coords):
   f.update(**{'from':list(o),'to':[v+1 for v in o]},rotation=[0,0,0],upper=False,source=0);f.pop('details',None);surface_uv(f)
  # Historical grown continuation: remove thickness from the projecting bars.
  # Preserve each fragment and its position on the spine; no count migration.
  for f in d['voxels'][limit:]:
   x,y,z=f['from']
   if f['source']!=0:
    # Separate old broad bars into native one-pixel strips at distinct heights.
    # The diagonal sets use integer heights; cardinal sets half-pixel planes.
    # Their projected roots remain inside the test, never a coplanar crossing.
    height=4+2*(z-6)+(f['source']%2) if f['source']>=1000 else 6.5+2*min(abs(x-7),abs(z-7))
    f['from'][1]=height;f['to'][1]=height
   surface_uv(f)
  count=add_spines(d,limit)
  # Full-grown juvenile shells retain their own IDs; also decorate exposed test.
  grown={'voxels':d['voxels'][limit:]};count+=add_spines(grown,len(grown['voxels']))
 else:count=add_spines(d,limit)
 d['surface_revision']='blocky_violet_native_flat_spines';
 (A/'shell_growth'/f'{key}.json').write_text(json.dumps(d,indent=2)+'\n');im.save(A/'textures/entity'/f'{key}.png')
 print(key,d['count'],'unchanged construction fragments;',count,'rooted flat spines')

# Nest uses GullGeometry.cushion UVs (full 16x16 top, first four rows on sides).
# It must never be repacked with the bird's anatomical texture.
nest=Image.new('RGBA',(16,16))
for y in range(16):
 for x in range(16):
  edge=min(x,y,15-x,15-y);h=(x*13+y*7+x*y)%19
  base=(112,82,46) if edge<3 else (79,59,36)
  if (x+y//2)%5==0:base=(162,129,76)
  if (y*2-x)%7==0:base=(137,105,60)
  shade=h-9 if edge<4 else h-20
  nest.putpixel((x,y),tuple(max(0,min(255,q+shade))for q in base)+(255,))
for suffix in ['', '_closed']:nest.save(A/'textures/entity'/f'gull_nest_straw{suffix}.png')
# Native 1px clutch texels: dark membranes, warm yolks, pale highlights and
# green/olive developing embryos. UV sampling remains exactly 1px per voxel.
for kind,center in [('gastropod',(192,164,64)),('hermit',(205,117,45)),('chonky',(201,140,63))]:
 im=Image.new('RGBA',(16,16))
 for y in range(16):
  for x in range(16):
   xx,yy=x%4,y%4;variant=(x//4+y//4)%3
   if xx in [0,3] or yy in [0,3]:c=(95,113,53)if variant!=1 else (124,101,49)
   elif (xx,yy)==(1,1):c=(230,213,132)if variant!=2 else (166,181,91)
   elif variant==2:c=(118,145,59)
   else:c=center
   im.putpixel((x,y),(*c,255))
 im.save(A/'textures/entity'/f'eggs_{kind}.png')
