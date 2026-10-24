"""Phenotype-only native UVs and rooted relief; canonical shell A is untouched.
Run after shell_phenotypes.py. No growth indices, shell cavity or saves change.
"""
from pathlib import Path
import json,math,copy,zipfile
from io import BytesIO
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
MUSSEL=zipfile.ZipFile(R/'art/reference/shell-variant-mussel-pigments.zip')
AX={'north':(0,1),'south':(0,1),'west':(2,1),'east':(2,1),'down':(0,2),'up':(0,2)}
def pigment(spec,p,face,v,old,detail):
 x,y,z=p;r=math.hypot(x-8,z-16);angle=math.atan2(x-8,z-16)
 # Carry over the original pigment's local contrast instead of a flat tint.
 lum=.2126*old[0]+.7152*old[1]+.0722*old[2];relief=(lum-115)*.65
 grain=((int(x)*17+int(y)*11+int(z)*7)%11-5)
 if spec=='sea_urchin':
  tone=((int(x)*7+int(y)*3+int(z)*11)%6)
  palettes=[[(39,55,22),(57,76,31),(77,96,43),(99,118,54),(126,140,73),(160,162,103)],[(66,19,26),(96,25,34),(131,35,43),(160,46,50),(189,66,66),(218,102,86)],[(22,17,33),(37,27,54),(54,36,72),(77,48,94),(106,65,118),(140,92,147)]]
  base=palettes[v-1][tone];relief*=.4
  if detail:
   tip=(int(y)+int(x)+int(z))%5
   if tip>=3:base=[(164,123,185),(238,153,124),(224,207,224)][v-1]
 elif spec=='clam_shell':
  if v==1:
   rib=int(angle*8)%3;band=int(r*1.1)%5;base=(225,199,144)if rib else(112,63,31)
   if band==0:base=(154,101,53)if rib else(75,40,23)
   elif band==1:base=(249,222,172)if rib else(183,129,69)
  elif v==2:
   patch=(int(x)//2*13+int(z)//2*7+int(y)*3)%11;base=(164,45,44)if patch<3 else(229,213,180)
   if patch==3:base=(207,131,106)
  else:
   ray=int(angle*11)%7;base=(144,69,97)if ray<2 else(231,218,177)
   if int(r)%4==0:base=tuple(c-21 for c in base)
 elif spec=='oyster_shell':
  ring=int(r+y*.8)%6;pal=[[(208,177,116),(133,102,65),(228,209,168),(174,155,112),(238,226,192),(155,128,85)],[(61,76,64),(107,119,90),(175,180,147),(80,94,83),(210,211,181),(132,141,116)],[(98,69,111),(156,125,151),(221,202,208),(111,90,112),(186,164,139),(227,218,202)]];base=pal[v-1][ring]
 elif spec=='razor_limpet_shell':
  ray=int(angle*(7 if v!=2 else 4))%5;ring=int(r+y*.6)%4
  base=([(214,186,128),(104,71,39),(239,215,163),(162,125,71),(224,204,166)]if v==1 else[(90,104,70),(157,164,119),(211,209,161),(105,112,81),(179,183,140)]if v==2 else[(196,144,133),(116,76,76),(235,198,171),(164,108,108),(220,177,151)])[ray]
  if ring==0:base=tuple(c-24 for c in base)
 else:return old
 if face=='down':relief-=22
 elif face=='up':relief+=13
 if detail:relief+=12
 return tuple(max(0,min(255,round(c+relief+grain)))for c in base)+(old[3],)
for path in sorted((A/'shell_growth').glob('*.json')):
 kind=path.stem
 if '_p'in kind:continue
 spec=kind.replace('matured_','').replace('baby_','')
 if spec not in ['clam_shell','mussel_shell','oyster_shell','razor_limpet_shell','sea_urchin']:continue
 original=json.loads(path.read_text());src=Image.open(A/'textures/entity'/f'{kind}.png').convert('RGBA')
 for v in range(1,4):
  d=copy.deepcopy(original);name=f'{kind}_p{v}';oldvariant=Image.open(BytesIO(MUSSEL.read(name+'.png'))).convert('RGBA')if spec=='mussel_shell'else None
  # Some variants differ in relief, not merely hue. Rooted sheets never resize A.
  for f in d['voxels']:
   if f.get('pearl'):continue
   if spec=='sea_urchin':
    for q in f.get('details',[]):
     dims=[b-a for a,b in zip(q['from'],q['to'])];axis=max(range(3),key=lambda k:dims[k])
     if dims[axis]>1:
      amount=(-1 if v==1 and dims[axis]>2 else 2 if v==2 else 1 if v==3 else 0)
      middle=(f['from'][axis]+f['to'][axis])/2
      if q['from'][axis]<middle:q['from'][axis]-=amount
      else:q['to'][axis]+=amount
   elif spec in ['clam_shell','oyster_shell','razor_limpet_shell','mussel_shell']:
    # A single one-pixel-high plate per selected exterior fragment, no reverse copy.
    a,b=f['from'],f['to'];x,y,z=a
    is_top=f.get('upper',False) and 'up'in f['uv']
    eligible=(spec=='clam_shell'and v in [1,3]and int(x-8)%3==0)or(spec=='oyster_shell'and v in [2,3]and int(z)%4==0)or(spec=='razor_limpet_shell'and v==3 and int(x)%3==0)or(spec=='mussel_shell'and v==3 and int(z)%4==0)
    occupied=any(g['source']==f['source'] and g['from']==[x,y+1,z]for g in original['voxels'])if is_top and eligible else True
    if is_top and eligible and not occupied and b[0]-x==1 and b[2]-z==1:
     q={'from':[x+.5,b[1],z],'to':[x+.5,b[1]+1,z+1],'face':'west','uv':[0,0,1,1]}if spec=='clam_shell'else{'from':[x,b[1],z+.5],'to':[x+1,b[1]+1,z+.5],'face':'north','uv':[0,0,1,1]}
     f.setdefault('details',[]).append(q)
  out=Image.new('RGBA',(128,128));cache={};u=yoff=row=0
  def tile_alloc(w,h,pix):
   global u,yoff,row
   key=(w,h,tuple(pix))
   if key in cache:return cache[key]
   if u+w>128:u=0;yoff+=row;row=0
   assert yoff+h<=128,(name,'atlas overflow')
   for yy in range(h):
    for xx in range(w):out.putpixel((u+xx,yoff+yy),pix[yy*w+xx])
   uv=[u,yoff,u+w,yoff+h];cache[key]=uv;u+=w;row=max(row,h);return uv
  for oldf,f in zip(original['voxels'],d['voxels']):
   for j,q in enumerate([f,*f.get('details',[])]):
    uvmap=q['uv']if j==0 else{q['face']:q['uv']}
    for face,old in list(uvmap.items()):
     i,k=AX[face];dw=abs(q['to'][i]-q['from'][i]);dh=abs(q['to'][k]-q['from'][k]);w=max(1,math.ceil(dw));h=max(1,math.ceil(dh));pix=[]
     for yy in range(h):
      for xx in range(w):
       p=q['from'].copy();p[i]+=xx;p[k]+=yy
       ox=max(0,min(127,int(old[0]+(xx+.5)/w*(old[2]-old[0]))));oy=max(0,min(127,int(old[1]+(yy+.5)/h*(old[3]-old[1]))));base=src.getpixel((ox,oy))
       if j>len(oldf.get('details',[])):
        root=next(iter(oldf['uv'].values()));base=src.getpixel((int(root[0]),int(root[1])));base=base[:3]+(255,)
       if spec=='mussel_shell':c=oldvariant.getpixel((ox,oy))if j==0 or j<=len(oldf.get('details',[]))else(161,137,97,255)
       elif f.get('pearl'):c=base
       elif spec!='sea_urchin'and((f.get('upper')and face=='down')or(not f.get('upper')and face=='up'))and j==0:
        sh=(int(p[0])*3+int(p[2])*7)%15-7;c=tuple(max(0,min(255,k+sh))for k in [225,215,211])+(255,)
       else:c=pigment(spec,p,face,v,base,j>0)
       pix.append(c)
     uv=tile_alloc(w,h,pix);uv=[uv[0],uv[1],uv[0]+dw,uv[1]+dh]
     if j==0:q['uv'][face]=uv
     else:q['uv']=uv
  d['phenotype_visual_revision']='native_distinct_relief_patterns';(A/'shell_growth'/f'{name}.json').write_text(json.dumps(d,indent=2)+'\n');out.save(A/'textures/entity'/f'{name}.png')
  print(name,len(d['voxels']),'stable fragments')
