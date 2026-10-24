"""Baby-only native shell ornament; preserve every construction index and cavity.
Atlas texels are authored per physical face. Details belong to the same fragment:
no new construction cost, ID, collision box or save migration.
"""
from pathlib import Path
import json,zipfile,io,math
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
BASE=zipfile.ZipFile(R/'art/reference/juveniles/shells-native-baseline.zip')
keys=['baby_clam_shell','baby_mussel_shell','baby_oyster_shell','baby_razor_limpet_shell','baby_sea_urchin','baby_murex_shell','baby_mollusk_shell','baby_turban_snail_shell']
colors=[(178,143,98),(98,108,76),(173,162,134),(188,161,122),(124,144,124),(193,161,127),(169,142,115),(195,209,218)]
axes={'north':(0,1),'south':(0,1),'west':(2,1),'east':(2,1),'down':(0,2),'up':(0,2)}
for kind,base in zip(keys,colors):
 d=json.loads(BASE.read('shell_growth/'+kind+'.json'));im=Image.open(io.BytesIO(BASE.read('textures/entity/'+kind+'.png'))).convert('RGBA');u=1;v=64;row=0;decorated=0
 limit=d.get('juvenile_count',d['count']);atlas={};used=set()
 if kind=='baby_turban_snail_shell':
  # Move the same eight native mineral fragments from the hidden front hood
  # to the accidental rear port. Keeps every ID, volume and construction cost.
  moved=0
  for f in d['voxels']:
   x,y,z=f['from']
   if z==7 and 6<=x<=9 and 2<=y<=3:
    f['from'][2]=13;f['to'][2]=14;moved+=1
  assert moved==8
  d['juvenile_protoconch_revision']='blocky_single_front_aperture_translucent_spiral'
  d['cavity']='Hollow blocky chamber; sole front aperture aligned to the baby; rear wall sealed'

 for f in d['voxels'][limit:]:
  for uv in f['uv'].values():
   for yy in range(math.floor(uv[1]),math.ceil(uv[3])):
    for xx in range(math.floor(uv[0]),math.ceil(uv[2])):used.add((xx,yy))
 def rectangle(w,h,pigment):
  global u,v,row
  token=(w,h,tuple(pigment))
  if token in atlas:return atlas[token]
  location=next(((xx,yy) for yy in range(1,128-h) for xx in range(1,128-w) if all((xx+i,yy+j) not in used for j in range(h) for i in range(w))),None)
  assert location,(kind,'atlas full')
  u,v=location
  used.update((u+i,v+j) for j in range(h) for i in range(w))
  for yy in range(h):
   for xx in range(w):im.putpixel((u+xx,v+yy),pigment[yy*w+xx])
  uv=[u,v,u+w,v+h];atlas[token]=uv;u+=w+1;row=max(row,h);return uv
 for idx,f in enumerate(d['voxels'][:limit]):
  if f.get('pearl'):continue
  fr,to=f['from'],f['to'];size=[b-a for a,b in zip(fr,to)]
  for face,uv in list(f['uv'].items()):
   i,j=axes[face];w,h=round(size[i]),round(size[j])
   if not w or not h:continue
   # Native ribbing/growth rings follow shell coordinates, including 1px fragments.
   pixels=[]
   for yy in range(h):
    for xx in range(w):
     pos=list(fr);pos[i]+=xx;pos[j]+=yy;x,y,z=pos
     rings=int(math.sqrt((x-8)**2+(z-11)**2)*1.3+y*.7);stripe=(-29 if rings%3==0 else 15 if rings%3==1 else -1)
     # Dark radial flecks, pale growth edges and asymmetric natural markings.
     mark=(round(x)*13+round(y)*7+round(z)*11)%17
     stripe+=-25 if mark in [0,1,9] else 13 if mark==4 else 0
     if kind=='baby_mussel_shell':stripe+=(-19 if int(x+z)%4==0 else 6)
     shade=stripe+(17 if face=='up' else -17 if face=='down' else 3)+(-7 if yy==h-1 else 0)
     rgb=tuple(max(0,min(255,c+shade)) for c in base)
     alpha=(70 if face in ['up','north','south'] else 95) if kind=='baby_turban_snail_shell' else 255
     if kind=='baby_turban_snail_shell' and face in ['east','west']:
      spiral={(3,3),(4,3),(4,4),(4,5),(3,5),(2,5),(1,5),(1,4),(1,3),(1,2),(1,1),(2,1),(3,1),(4,1),(5,1),(6,1),(6,2),(6,3),(6,4),(6,5),(6,6)}
      pos=(round(z)-7,round(y)-1)
      if pos in spiral:rgb=(110+int(y)%3*7,140+int(y)%3*5,156+int(y)%3*4);alpha=170
      else:rgb=tuple(min(255,c+14) for c in rgb);alpha=85
     pixels.append((*rgb,alpha))
   f['uv'][face]=rectangle(w,h,pixels)
  # Sparse one-pixel varices/ribs, on the exterior only, never in the soft-body cavity.
  # A perpendicular sheet grows from an existing surface; no coincident duplicate face.
  if kind=='baby_turban_snail_shell' or decorated>=8:continue
  if size[0]<=0 or size[2]<=0:continue
  # Exterior edge flanges, not arbitrary spikes from the middle of a valve.
  others=d['voxels'][:limit];left=min(q['from'][0] for q in others);right=max(q['to'][0] for q in others)
  if fr[0]!=left and to[0]!=right:continue
  if kind in ['baby_murex_shell','baby_mollusk_shell']:
   # Thin native varices at the outer shoulder, rooted to existing shell voxels.
   a=[fr[0]-1 if fr[0]==left else to[0],fr[1],fr[2]+1/32];b=[a[0]+1,fr[1]+1,a[2]];face='north'
  else:
   a=[fr[0]-1 if fr[0]==left else to[0],to[1]+1/32,fr[2]];b=[a[0]+1,a[1],a[2]+1];face='up'
  detail={'from':a,'to':b,'face':face,'uv':rectangle(1,1,[tuple(min(255,c+23) for c in base)+(255,)])}
  f['details']=[detail];decorated+=1
 d['juvenile_detail_revision']='native_ribs_and_growth_marks_1';(A/'shell_growth'/f'{kind}.json').write_text(json.dumps(d,indent=2)+'\n');im.save(A/'textures/entity'/f'{kind}.png')
 print(kind,limit,'fragments,',decorated,'native relief sheets')
