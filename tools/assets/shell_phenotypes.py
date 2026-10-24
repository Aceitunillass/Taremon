"""Native shell pigments, alternate oyster closure and juvenile hermit clearance.
Run last, after urchin_nest_brood. All growth fragment indices and save fields
are preserved. Variant A retains the previous palette at native texel pitch.
"""
from pathlib import Path
from io import BytesIO
import json,zipfile,math,copy
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';Z=zipfile.ZipFile(R/'art/reference/shell-phenotypes-native.zip')
AX={'north':(0,1),'south':(0,1),'west':(2,1),'east':(2,1),'down':(0,2),'up':(0,2)}
COLORS={
 'clam_shell':[(204,185,139),(157,142,123),(176,147,157)],
 'mussel_shell':[(45,67,102),(114,81,46),(76,52,101)],
 'oyster_shell':[(210,204,175),(179,153,125),(138,151,120)],
 'razor_limpet_shell':[(214,196,157),(158,155,124),(210,182,171)],
 'sea_urchin':[(104,130,70),(133,67,65),(58,43,74)]}

def species(kind):return kind.replace('matured_','').replace('baby_','')
def rgb(kind,p,face,variant,tip=False):
 base=COLORS[species(kind)][variant-1];x,y,z=p
 if species(kind)=='sea_urchin':
  shade=((int(x)*7+int(y)*3+int(z)*11)%9-4)+(16 if face=='up'else-12 if face=='down'else 0)
  if tip:
   base=(157,105,175)if variant==1 else(213,161,145)if variant==2 else(207,190,215)
 else:
  radius=math.hypot(x-8,z-14);ring=int(radius+y*.55)%4
  shade=(-26 if ring==0 else 15 if ring==1 else 0)+((int(x)*7+int(z)*3)%7-3)
  if species(kind)=='clam_shell':
   ray=int(math.atan2(x-8,z-16)*(4 if variant==1 else 11))%5
   shade+=(-32 if ray in [0,1]else 8) if variant!=2 else (-27 if (int(x+z)%3==0 or int(z-x)%4==0) else 9)
  if species(kind)=='mussel_shell':shade+=(-18 if int(x*(.4 if variant==1 else 1.1)+z*(.7 if variant==2 else .25))%(4+variant)==0 else 4)
  if species(kind)=='oyster_shell':shade+=((int(x+variant)//2+int(z)//(2+variant))%3-1)*10
  if species(kind)=='razor_limpet_shell':shade+=(-25 if int(z+variant*x*.2)%4==0 else 9)
  shade+=12 if face=='up'else-13 if face=='down'else 0
 return tuple(max(0,min(255,c+shade))for c in base)+(255,)

for path in [n for n in Z.namelist()if n.startswith('shell_growth/')]:
 d=json.loads(Z.read(path));kind=Path(path).stem;source=Image.open(BytesIO(Z.read('textures/entity/'+kind+'.png'))).convert('RGBA')
 if kind=='matured_baby_oyster_shell':
  # This historical growth path missed the adult oyster's hinge correction.
  # Bring the rear edge to the same hinge; retain every fragment and its ID.
  upper=[f for f in d['voxels']if f.get('upper')];shift=18-max(f['to'][2]for f in upper)
  for f in upper:
   for k in ['from','to','pivot']:f[k][2]+=shift
  d['hinge']=[8,4,18];d['closure_revision']='native_hinge_aligned_to_adult'
 if species(kind)=='clam_shell':
  # Preserve the original geometry AND exact atlas/UV mapping for appearance A.
  (A/path).write_bytes(Z.read(path))
  source.save(A/'textures/entity'/f'{kind}.png')
  for variant in range(1,4):
   im=source.copy()
   for y in range(im.height):
    for x in range(im.width):
     old=source.getpixel((x,y))
     if not old[3]:continue
     c=rgb(kind,[x%24,y%12,y%24],'north',variant)
     # Retain the source's local relief and highlights in each alternate pigment.
     relief=(max(old[:3])+min(old[:3]))/2-150
     im.putpixel((x,y),tuple(max(0,min(255,round(q+relief*.55)))for q in c[:3])+(old[3],))
   im.save(A/'textures/entity'/f'{kind}_p{variant}.png')
  continue
 images=[Image.new('RGBA',(128,128))for _ in range(4)];cache={};u=v=row=0
 def alloc(w,h,tiles):
  global u,v,row
  token=(w,h,tuple(tuple(t)for t in tiles))
  if token in cache:return cache[token]
  if u+w>128:u=0;v+=row;row=0
  assert v+h<=128,(kind,'atlas overflow',v,h)
  for out,tile in zip(images,tiles):
   for yy in range(h):
    for xx in range(w):out.putpixel((u+xx,v+yy),tile[yy*w+xx])
  result=(u,v);cache[token]=result;u+=w;row=max(row,h);return result
 for f in d['voxels']:
  for item in [f,*f.get('details',[])]:
   uvmap=item['uv']if item is f else{item['face']:item['uv']};sz=[b-a for a,b in zip(item['from'],item['to'])]
   for face,old in list(uvmap.items()):
    i,j=AX[face];dw,dh=abs(sz[i]),abs(sz[j]);w,h=max(1,math.ceil(dw)),max(1,math.ceil(dh));tiles=[[]for _ in range(4)]
    for yy in range(h):
     for xx in range(w):
      pos=item['from'].copy();pos[i]+=xx;pos[j]+=yy
      # Preserve source texels at native pitch, sample the original face locally.
      ox=min(source.width-1,max(0,int(old[0]+(xx+.5)/w*(old[2]-old[0]))));oy=min(source.height-1,max(0,int(old[1]+(yy+.5)/h*(old[3]-old[1]))));base=source.getpixel((ox,oy));tiles[0].append(base)
      for variant in range(1,4):
       tip=item is not f and (xx==(0 if item['from'][i]<f['from'][i] else w-1) if w>h else yy==h-1)
       c=rgb(kind,pos,face,variant,tip)
       if species(kind)in ['clam_shell','mussel_shell','oyster_shell'] and ((f.get('upper')and face=='down')or(not f.get('upper')and face=='up')):
        shade=(int(pos[0])*3+int(pos[2])*7+variant*5)%13-6
        nacre=(218,210,215)if species(kind)=='oyster_shell'else(206,211,220)if species(kind)=='mussel_shell'else(223,211,201)
        c=tuple(max(0,min(255,v+shade))for v in nacre)+(255,)
       if f.get('pearl'):c=base
       tiles[variant].append(c)
    U,V=alloc(w,h,tiles);uv=[U,V,U+dw,V+dh]
    if item is f:item['uv'][face]=uv
    else:item['uv']=uv
 d['pigment_revision']='native_inherited_shell_patterns_4';(A/path).write_text(json.dumps(d,indent=2)+'\n')
 for idx,im in enumerate(images):im.save(A/'textures/entity'/f'{kind}{"_p"+str(idx)if idx else ""}.png')
 print(kind,d['count'],'saved fragments;',len(cache),'native atlas tiles; 4 palettes')
# Native baby carry has no adult tilt. A half-pixel placement clearance changes
# no dimensions: the zero-thickness legs stay rooted inside the body, ahead of
# the shell mouth, instead of sharing its front wall plane at rest.
d=json.loads(Z.read('geo/baby/hermit_crab.geo.json'))
for b in d['minecraft:geometry'][0]['bones']:
 if b['name']in ['left_claw','right_claw']:
  for c in b.get('cubes',[]):
   c['origin'][0]+=1/32 if b['name']=='left_claw'else-1/32
   c['origin'][1]+=1/32;c['origin'][2]+=1/32
 if b['name']in ['left_leg','right_leg']:
  for c in b.get('cubes',[]):c['origin'][2]=-1.5
for folder in ['geo/baby','geo/carcass/baby']:(A/folder/'hermit_crab.geo.json').write_text(json.dumps(d,indent=2)+'\n')

# The renderer samples roles, not random atlas positions: membrane/yolk/embryo.
for kind,yolk in [('gastropod',(216,163,55)),('hermit',(226,135,49)),('chonky',(224,157,63)),('hagfish',(233,217,184))]:
 im=Image.new('RGBA',(16,16),(239,227,187,255))
 for y in range(16):
  phase=y//4;variation=[-30,-9,12,31][y%4]
  colors=[(49,64,25),(123,145,58),yolk,(255,218,113),(51+phase*9,79+phase*5,26),(51,39,22)]
  if kind=='hagfish':colors=[(164,143,107),(197,179,148),yolk,(252,242,217),(151,130,103),(114,94,65)]
  for x,c in enumerate(colors):im.putpixel((x,y),tuple(max(0,min(255,q+variation))for q in c)+(255,))
 im.save(A/'textures/entity'/f'eggs_{kind}.png')
