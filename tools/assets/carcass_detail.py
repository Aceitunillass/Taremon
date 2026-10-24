"""Native wounds and anatomical hard remains. Run after living anatomy generators.

Corpses have interrupted surfaces and exposed tissue, never only a color filter.
Hard remains retain a connected species-specific structure. Coordinates and atlas
faces share native pixels. Generating from immutable inputs prevents accumulation.
"""
from pathlib import Path
from io import BytesIO
import json,copy,re,zipfile,math
from PIL import Image
import native_anatomy as native
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
REFERENCE=zipfile.ZipFile(R/'art/reference/carcass-surface.zip')
FAMILIES=['gull','forager_fish','hagfish','deep_hagfish','blue_whale','stingray','sea_star','sea_cucumber','deep_sea_cucumber','shore_crab','seahorse','reef_echinoderm','zooid_copepod','zooid_ostracod','zooid_krill','zooid_sea_butterfly','chonky_shrimp','mantis_shrimp','prawn','crayfish']
GENERATED=['gull','forager_fish','hagfish','deep_hagfish','blue_whale','stingray','sea_star','sea_cucumber','deep_sea_cucumber','chonky_shrimp','mantis_shrimp','prawn','crayfish']
def family(key):return next((f for f in FAMILIES if key==f or key.startswith(f+'_')),None)
def geometry_input(path,fam):
 if fam=='deep_sea_cucumber':return json.loads((A/path.replace('/carcass/','/')).read_text())
 if fam=='reef_echinoderm' and '_baby' in path:return json.loads((A/path.replace('/carcass/','/')).read_text())
 return json.loads((A/path).read_text()) if fam in GENERATED else json.loads(REFERENCE.read(path))
def image_input(path,fam):
 if fam=='deep_sea_cucumber':
  im=Image.open(A/path.replace('/carcass/','/')).convert('RGBA');im.putdata([(int(r*.65),int(g*.6),int(b*.6),a)for r,g,b,a in im.getdata()]);return im
 if fam=='reef_echinoderm' and '_baby' in path:return Image.open(A/path.replace('/carcass/','/')).convert('RGBA')
 return Image.open(A/path).convert('RGBA') if fam in GENERATED else Image.open(BytesIO(REFERENCE.read(path))).convert('RGBA')
def cube(o,s):return {'origin':list(o),'size':list(s)}
def pack(bones,tiles=None,palette=(224,215,180,255)):
 records=[]
 for b in bones:
  for c in b.get('cubes',[]):
   old=copy.deepcopy(c);uv=native.face_uv(old) if 'uv' in old else None;zeros=[i for i,v in enumerate(c['size']) if v==0]
   names=[['west'],['up'],['north']][zeros[0]] if zeros else list(native.AXES)
   c['uv']={}
   for f in names:
    i,j=native.AXES[f];w,h=int(c['size'][i]),int(c['size'][j]);assert w>0 and h>0
    records.append((b['name'],c,f,w,h,uv))
 n=64
 while True:
  x=y=1;row=0;layout=[]
  for _,_,_,w,h,_ in records:
   if x+w+1>=n:x=1;y+=row+1;row=0
   layout.append((x,y));x+=w+1;row=max(row,h)
  if y+row+1<n:break
  n*=2
 im=Image.new('RGBA',(n,n))
 for (name,c,f,w,h,uv),(x,y) in zip(records,layout):
  c['uv'][f]={'uv':[x,y],'uv_size':[w,h]}
  if tiles is not None and uv:
   prior=uv.get(f,next(iter(uv.values())));tile=native.patch(tiles,prior,(w,h))
  else:tile=Image.new('RGBA',(w,h),palette)
  for yy in range(h):
   for xx in range(w):
    color=tile.getpixel((xx,yy));tone=7 if f=='up' else -17 if f=='down' else -5
    if tiles is None:
     v=tone+((xx*3+yy*7)%9)-4;color=tuple(max(0,min(255,q+v)) for q in palette[:3])+(255,)
    elif name=='exposed_tissue':
     # Pale muscle fibres, dark ragged rim and a few missing skin pixels.
     edge=min(xx,w-1-xx,yy,h-1-yy);color=(102,86,77,255) if edge==0 else [(171,149,127,255),(201,181,145,255),(153,128,108,255)][(xx+yy)%3]
    elif 'eye' in name or name in ['mouth','closed_lips']:
     color=(44,39,36,color[3])
    elif color[3] and ((xx+3*yy+len(name))%17==0 or xx==w//3 and yy%3==0):
     # Uneven postmortem skin patches, not a global tint.
     color=[(105,90,78,color[3]),(136,117,98,color[3]),(169,137,113,color[3])][(xx+yy)%3]
    if name=='skin' and tiles is not None:color=(*color[:3],max(110,color[3]))
    tile.putpixel((xx,yy),color)
  im.paste(tile,(x,y))
 return im,n

def corpse(path):
 key=path.name.removesuffix('.geo.json');fam=family(key)
 if fam is None:return
 rel=path.relative_to(A).as_posix();d=geometry_input(rel,fam);g=d['minecraft:geometry'][0];original=copy.deepcopy(g['bones'])
 wound=[]
 # Interrupt a solid dorsal surface while retaining the body's physical outline.
 # The lifted skin is absent; pale tissue occupies the newly exposed recess.
 candidates=[(c['size'][0]*c['size'][1]*c['size'][2],b,c) for b in g['bones'] if b['name'] in ['body','skin','segment_1','cephalothorax'] for c in b.get('cubes',[]) if all(v>0 and int(v)==v for v in c['size']) and c['size'][1]>=2 and c['size'][2]>=(3 if fam=='reef_echinoderm' and '_baby' in key else 4)]
 if not candidates:
  candidates=[(c['size'][0]*c['size'][1]*c['size'][2],b,c) for b in g['bones'] if b['name']=='head' for c in b.get('cubes',[]) if c['size'][0]>=2 and c['size'][1]>=2 and c['size'][2]>=2]
 if candidates:
  _,b,c=max(candidates,key=lambda v:v[0]);cs=b['cubes'];i=cs.index(c);o=c['origin'];size=c['size'];length=size[2];before=max(1,length//3);cut=max(1,min(length-before-1,length//3));after=length-before-cut
  width=min(max(1,size[0]//3),5);length=min(max(1,length//4),5)
  x=o[0]+max(0,(size[0]-width)//2);z=o[2]+before;z=min(z,o[2]+size[2]-length)
  replacements=[]
  for X,Z,W,L,H in [(o[0],o[2],x-o[0],size[2],size[1]),(x+width,o[2],o[0]+size[0]-x-width,size[2],size[1]),(x,o[2],width,z-o[2],size[1]),(x,z+length,width,o[2]+size[2]-z-length,size[1]),(x,z,width,length,size[1]-1)]:
   if W<=0 or L<=0 or H<=0:continue
   part=copy.deepcopy(c);part.update(origin=[X,o[1],Z],size=[W,H,L]);replacements.append(part)
  cs[i:i+1]=replacements
  wound.append(cube([x,o[1]+size[1]-1+1/32,z],[width,0,length]))
  g['bones'].append({'name':'exposed_tissue','parent':b['name'],'pivot':b.get('pivot',[0,0,0]),'cubes':wound})
 if not wound:
  for b in g['bones']:
   if b['name']!='body':continue
   for c in list(b.get('cubes',[])):
    o=c['origin'];sz=c['size']
    if sz[1]!=1 or sz[0]<3 or sz[2]<2:continue
    left=copy.deepcopy(c);left['size']=[sz[0]-1,1,sz[2]]
    right=copy.deepcopy(c);right['origin']=[o[0]+sz[0]-1,o[1],o[2]+1];right['size']=[1,1,sz[2]-1]
    b['cubes'].remove(c);b['cubes']+=[left,right]
    wound.append(cube([o[0]+sz[0]-2,o[1],o[2]],[1,1,1]))
    # Replace the innermost native voxel with exposed tissue, leaving a missing corner.
    left['size'][0]-=1
    if left['size'][0]<=0:b['cubes'].remove(left)
    fill=copy.deepcopy(c);fill['origin']=[o[0]+sz[0]-2,o[1],o[2]+1];fill['size']=[1,1,sz[2]-1];b['cubes'].append(fill)
    g['bones'].append({'name':'exposed_tissue','parent':b['name'],'pivot':b.get('pivot',[0,0,0]),'cubes':wound});break
   if wound:break
 for b in g['bones']:
  if any(v in b['name'] for v in ['leg','feeler','tentacle']):
   rot=list(b.get('rotation',[0,0,0]));rot[0]+=12 if len(b['name'])%2 else -12;b['rotation']=rot
 # Corresponding source skin and the original per-face layout are used once per
 # phenotype; all new faces are packed at exactly one texel per model pixel.
 folder='textures/entity/carcass/'
 textures=[]
 for texture in (A/folder).rglob('*.png'):
  stem=texture.stem
  exact=stem==key or (key.endswith('_baby') and re.fullmatch(re.escape(key)+r'_p\d+',stem))
  if rel.startswith('geo/carcass/baby/'):exact=texture.parent.name=='baby' and stem==key
  if key.startswith('seahorse_form_'):exact=re.fullmatch(r'seahorse_p\d+_s'+key[-1],stem) is not None
  if exact and (texture.parent.name=='baby')==rel.startswith('geo/carcass/baby/'):textures.append(texture)
 # Most adult phenotype meshes have an exact filename; an unphenotyped mesh is
 # a separate fallback and never overwrites the phenotype's UV-specific atlas.
 if not textures:return
 layout_bones=copy.deepcopy(g['bones'])
 for texture in textures:
  trel=texture.relative_to(A).as_posix()
  try:source=image_input(trel,fam)
  except KeyError:continue
  bones=copy.deepcopy(layout_bones);im,n=pack(bones,source)
  im.save(texture)
  g['bones']=bones;g['description'].update(texture_width=n,texture_height=n)
 path.write_text(json.dumps(d,indent=2)+'\n')

def hard_remains(key,fam,baby):
 parts=[[]]
 def add(o,s,main=False):
  if main:parts[0].append(cube(o,s))
  else:parts.append([cube(o,s)])
 if fam=='gull':
  L=5 if baby else 9;W=2 if baby else 4;wing=6 if baby else 13
  add([0,2,-L],[1,1,L*2],True)
  # Pelvis, articulated shoulder, neck and hollow cranium.
  add([-W,1,L-2],[W*2+1,1,1],True)
  add([0,3,-L-1],[1,2,2],True)
  for x in [-2,2]:add([x,4,-L-5],[1,3,4],True)
  add([-2,6,-L-5],[5,1,1],True);add([-2,4,-L-5],[5,1,1],True)
  add([-1,4,-L-8],[3,1,3])
  for z in range(-L+1,L-2,2):
   for sign in [-1,1]:add([(-W if sign<0 else 1),2,z],[W,1,1]);add([sign*W,1,z],[1,2,1])
  for sign in [-1,1]:
   add([(-wing if sign<0 else 1),1,-L+2],[wing,1,1]);add([sign*wing,0,-L+2],[1,1,5])
   add([sign*2,0,L-1],[1,1,6]);add([sign*2-1,0,L+4],[3,1,1])
 elif fam in ['blue_whale','forager_fish','seahorse','hagfish','deep_hagfish','stingray']:
  if fam=='blue_whale':L=64 if baby else 112;head=14 if baby else 24;span=10 if baby else 18;rib=7 if baby else 13
  elif fam=='forager_fish':L=14 if baby else 30;head=3 if baby else 6;span=2 if baby else 3;rib=2 if baby else 4
  elif fam=='deep_hagfish':L=22 if baby else 82;head=3 if baby else 5;span=1;rib=0
  elif fam=='hagfish':L=18 if baby else 50;head=3 if baby else 5;span=1;rib=0
  elif fam=='stingray':L=20 if baby else 40;head=3 if baby else 5;span=8 if baby else 15;rib=2
  else:L=10 if baby else 22;head=2 if baby else 4;span=2 if baby else 3;rib=2
  front=-L//2;rear=L//2
  add([0,2,front+head],[1,1,L-head],True)
  # Skull and jaws are open frames, not a solid rectangular slab.
  if rib:
   for x in [-span,span]:add([x,0,front],[1,2,head],True)
   add([-span,1,front+head-2],[span*2+1,1,2],True)
   add([-span,0,front],[span*2+1,1,1],True)
   for z in range(front+head+1,rear-max(2,L//5),3 if baby else 5):
    for sign in [-1,1]:
     add([(-rib if sign<0 else 1),2,z],[rib,1,1]);add([sign*rib,0,z],[1,2,1])
  else:add([-1,1,front],[3,1,head],True)
  if fam in ['blue_whale','stingray']:
   for sign in [-1,1]:
    add([(-span if sign<0 else 1),0,front+head+2],[span,1,1])
    for n in range(3):add([sign*(span-1),0,front+head+2+n],[1,1,3])
  if fam in ['blue_whale','forager_fish','stingray']:
   for sign in [-1,1]:add([(-span if sign<0 else 1),0,rear-2],[span,1,1])
 elif fam in ['chonky_shrimp','mantis_shrimp','prawn','crayfish','shore_crab'] or fam.startswith('zooid_'):
  L=8 if baby else 18;w=3 if baby else 6
  if fam=='prawn':L=10 if baby else 24;w=2 if baby else 4
  for z in range(-L//2,L//2,2):
   add([-w/2,0,z],[w,1,1],True);add([-w/2,1,z],[1,1,2],True);add([w/2-1,1,z],[1,1,2],True)
  for sign in [-1,1]:
   for i in range(4):add([(-w/2-3 if sign<0 else w/2),0,-L//2+2+i*2],[3,0,1])
   if fam in ['mantis_shrimp','crayfish','shore_crab']:add([sign*(w/2+1)-1,0,-L//2-3],[2,1,4])
 else:
  # Echinoderm ossicles/plates, without a fictitious vertebrate skull or ribs.
  L=8 if baby else 18;w=3 if baby else 6
  if fam=='sea_star':
   add([-1,0,-1],[2,1,2],True)
   for n in range(5):
    angle=n*math.tau/5
    for d in range(2,5 if baby else 9,2):add([round(math.cos(angle)*d),0,round(math.sin(angle)*d)],[1,1,1])
  else:
   for z in range(-L//2,L//2,2):
    for x in [-w//2,0,w//2]:add([x,0,z],[1,0,1],z==-L//2)
 occupied=set();disjoint=[]
 for part in parts:
  voxels=[]
  for c in part:
   o=[round(v) for v in c['origin']];size=c['size']
   if 0 in size:
    c['origin']=o
    if fam in ['chonky_shrimp','mantis_shrimp','prawn','crayfish','shore_crab'] or fam.startswith('zooid_'):c['origin'][1]-=1/16
    # Zero-thickness fragments may touch a volume only at an edge.
    voxels.append(c);continue
   for x in range(o[0],o[0]+int(size[0])):
    for y in range(o[1],o[1]+int(size[1])):
     for z in range(o[2],o[2]+int(size[2])):
      v=(x,y,z)
      if v not in occupied:occupied.add(v);voxels.append(cube(v,[1,1,1]))
  # Merge only disjoint native voxels of the same persistent part. This keeps
  # cavities and silhouette while avoiding hundreds of internal pixel cubes.
  cells={tuple(c['origin']) for c in voxels if 0 not in c['size']};merged=[c for c in voxels if 0 in c['size']]
  while cells:
   x,y,z=min(cells);X=Y=Z=1
   while (x+X,y,z) in cells:X+=1
   while all((xx,y+Y,z) in cells for xx in range(x,x+X)):Y+=1
   while all((xx,yy,z+Z) in cells for xx in range(x,x+X) for yy in range(y,y+Y)):Z+=1
   for xx in range(x,x+X):
    for yy in range(y,y+Y):
     for zz in range(z,z+Z):cells.remove((xx,yy,zz))
   merged.append(cube([x,y,z],[X,Y,Z]))
  disjoint.append(merged)
 parts=disjoint
 bones=[{'name':'root','pivot':[0,0,0]}]+[{'name':'part_'+str(i),'parent':'root','pivot':[0,0,0],'cubes':cs} for i,cs in enumerate(parts) if cs]
 palette=(186,160,126,255) if fam in ['chonky_shrimp','mantis_shrimp','prawn','crayfish','shore_crab'] or fam.startswith('zooid_') else (184,191,179,255) if 'hagfish' in fam or fam=='stingray' else (227,218,185,255)
 im,n=pack(bones,palette=palette)
 d={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.remains.'+key.replace('/','_'),'texture_width':n,'texture_height':n,'visible_bounds_width':10,'visible_bounds_height':4,'visible_bounds_offset':[0,1,0]},'bones':bones}]}
 out=A/'geo/remains'/f'{key}.geo.json';out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps(d,indent=2)+'\n');out=A/'textures/entity/remains'/f'{key}.png';out.parent.mkdir(parents=True,exist_ok=True);im.save(out)
 return len(parts)

def main():
 count=0
 for p in sorted((A/'geo/carcass').rglob('*.geo.json')):
  if family(p.stem.removesuffix('.geo')):corpse(p);count+=1
 manifest=json.loads((A/'biology/remains_manifest.json').read_text());poses=json.loads((A/'biology/carcass_pose.json').read_text());keys=[]
 for fam in FAMILIES:
  for baby in [False,True]:
   key=('baby/'+fam if baby and fam in ['chonky_shrimp','mantis_shrimp','prawn','crayfish'] else fam+('_baby' if baby else ''))
   if fam=='seahorse' and not baby:
    for form in range(4):
     k='seahorse_form_'+str(form);manifest[k]=hard_remains(k,fam,False);poses['remains/'+k]=[0,.01,0,0];keys.append(k)
   else:manifest[key]=hard_remains(key,fam,baby);poses['remains/'+key]=[0,.01,0,0];keys.append(key)
 (A/'biology/remains_manifest.json').write_text(json.dumps(manifest,indent=2)+'\n');(A/'biology/carcass_pose.json').write_text(json.dumps(poses,indent=2)+'\n')
 (A/'biology/anatomical_remains.json').write_text(json.dumps(keys,indent=2)+'\n')
 print('Dedicated wounded carcasses',count,'anatomical remains',len(keys))
if __name__=='__main__':main()
