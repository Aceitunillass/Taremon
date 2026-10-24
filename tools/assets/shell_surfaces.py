"""One-pixel urchin test/spines and a connected oyster hinge, from immutable inputs."""
from pathlib import Path
from io import BytesIO
import json,zipfile,copy,math
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';Z=zipfile.ZipFile(R/'art/reference/shell-surfaces.zip')
old=json.loads(Z.read('shell_growth/sea_urchin.json'));vox=[];texture=Image.new('RGBA',(128,128));palette=[(66,39,79),(81,48,97),(98,61,113),(113,76,127),(129,91,141)]
for y in range(128):
 for x in range(128):texture.putpixel((x,y),palette[(x*7+y*3+(x//5))%len(palette)]+(255,))
def append(o,s,source=0):
 uv={}
 for face,axes in [('north',(0,1)),('south',(0,1)),('west',(2,1)),('east',(2,1)),('down',(0,2)),('up',(0,2))]:
  if not all(s[k]>0 for k in axes):continue
  if 0 in s and face!= {0:'west',1:'up',2:'north'}[s.index(0)]:continue
  u=(int(o[0])*7+int(o[2])*3+source)%110;v=(int(o[1])*7+int(o[2])*5)%110
  uv[face]=[u,v,u+s[axes[0]],v+s[axes[1]]]
 vox.append(dict(**{'from':o,'to':[q+w for q,w in zip(o,s)]},rotation=[0,0,0],pivot=[8,0,8],source=source,upper=False,pearl=False,uv=uv))
# A hollow, octagonal test. One native voxel of material, with a clear body cavity.
occupied=set()
for y in range(1,7):
 for x in range(2,14):
  for z in range(2,14):
   edge=max(abs(x-7.5),abs(z-7.5));diag=abs(x-7.5)+abs(z-7.5)
   inside=edge<=5.5 and diag<=9
   inner=edge<=4.5 and diag<=7
   if inside and (not inner or y==6):occupied.add((x,y,z))
for o in sorted(occupied,key=lambda p:(p[1],abs(p[0]-7.5)+abs(p[2]-7.5),p[2],p[0])):append(list(o),[1,1,1])
# Native flat spines meet the wall; no thick bars and no coincident reverse quads.
for i,(o,s) in enumerate([([7,3,-2],[1,0,4]),([7,3,14],[1,0,4]),([-2,3,7],[4,0,1]),([14,3,7],[4,0,1]),([3,6,4],[1,3,0]),([11,6,10],[1,3,0]),([4,6,11],[1,2,0]),([10,6,3],[1,2,0])]):append(o,s,i+1)
# Migration maps old damage/material states by nearest physical fragment, not by
# arbitrary truncation; retain the old geometry only as an immutable authoring input.
centres=lambda v:[(x+y)/2 for x,y in zip(v['from'],v['to'])]
legacy=[centres(v) for v in old['voxels']]
mapping=[min(range(len(legacy)),key=lambda i:sum((a-b)**2 for a,b in zip(centres(v),legacy[i]))) for v in vox]
d={k:v for k,v in old.items() if k!='voxels'};d.update(count=len(vox),voxels=vox,hinge=[8,4,14],order='native one-voxel hollow test; bottom-up; flat spines',legacy_total=old['count'],legacy_sources=mapping)
d['hermit_fit']=dict(room=False,entry=False,minimum_step=len(vox)+1,body_voxels=[4,2,5],clearance_box=[5,0,5,11,3,11],roof_samples=[],wall_samples=[],flip_x=0,reason='Closed one-voxel urchin test has no abdominal entrance')
(A/'shell_growth/sea_urchin.json').write_text(json.dumps(d,indent=2)+'\n');texture.save(A/'textures/entity/sea_urchin.png')
# Oyster: the previous upper rear edge was one pixel beyond the lower valve,
# with an unbridged two-pixel gap above its hinge.
d=json.loads(Z.read('shell_growth/oyster_shell.json'));d['hinge']=[8,4,18]
points={(tuple(v['from']),v['source']) for v in d['voxels']}
for x in range(6,10):
 for y in range(4,6):
  o=[x,y,17]
  if (tuple(o),1) in points:continue
  v=copy.deepcopy(next(v for v in d['voxels'] if v['source']==1));v.update(**{'from':o,'to':[x+1,y+1,18]},upper=True,source=1);d['voxels'].append(v)
# Align upper and lower valve outlines in the closed pose. Keep the newly
# authored hinge bridges at the back; only reference upper fragments move.
reference_count=len(json.loads(Z.read('shell_growth/oyster_shell.json'))['voxels'])
for v in d['voxels'][:reference_count]:
 if v.get('upper'):
  v['from'][2]-=2;v['to'][2]-=2;v['pivot'][2]-=2
d['voxels']=[v for v in d['voxels'] if not v.get('pearl')]+[v for v in d['voxels'] if v.get('pearl')]
d['count']=sum(not v.get('pearl') for v in d['voxels'])
# Interior samples use a native light/dark mother-of-pearl palette. Exterior
# texels stay on the reference atlas; each interior voxel gets one texel per face.
im=Image.open(BytesIO(Z.read('textures/entity/oyster_shell.png'))).convert('RGBA')
for y in range(108,128):
 for x in range(128):
  shade=(x*3+y*7)%13-6;v=(215,207,213) if (x+y)%7 else (185,175,191)
  im.putpixel((x,y),tuple(max(0,min(255,c+shade)) for c in v)+(255,))
for v in d['voxels']:
 if v.get('pearl'):continue
 for face in (['down'] if v.get('upper') else ['up']):
  x,y,z=v['from'];u=(x*5+z*3)%127;vv=108+(x*2+z)%19;v['uv'][face]=[u,vv,u+1,vv+1]
(A/'shell_growth/oyster_shell.json').write_text(json.dumps(d,indent=2)+'\n');im.save(A/'textures/entity/oyster_shell.png')
print('Urchin native hollow test:',len(vox),'fragments; oyster joined hinge:',d['count'])
