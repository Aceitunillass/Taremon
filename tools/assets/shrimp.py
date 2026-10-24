"""Reference-guided native shrimp rigs, 0.1.9-r2.
Deterministic input is the bundled pre-r1 rigs, never an already repacked atlas.
One no-cull quad per zero-thickness sheet. Moving volumes retain all six caps.
Chonky eye geometry and its original open/closed texels are restored unchanged.
"""
from pathlib import Path
import copy,json,math
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';REF=R/'art/reference/shrimp'
KEYS=['chonky_shrimp','mantis_shrimp','prawn','crayfish']
AXES={'north':(0,1),'south':(0,1),'west':(2,1),'east':(2,1),'up':(0,2),'down':(0,2)}
def cube(o,s,rotation=None,pivot=None):
 c={'origin':list(o),'size':list(s)}
 if rotation:c.update(rotation=rotation,pivot=list(pivot or o))
 return c

def add(g,name,parent,pivot,cubes,rotation=None):
 b={'name':name,'parent':parent,'pivot':list(pivot),'cubes':cubes}
 if rotation:b['rotation']=rotation
 g['bones'].append(b);return b

def rebuild(g,key,baby):
 by={b['name']:b for b in g['bones']};body=by['body']['cubes'][0];head=by['head']['cubes'][0];
 if baby:
  body['origin'][0]-=1;body['size'][0]+=2
  if key=='prawn':
   head['origin'][1]+=1;by['head']['pivot'][1]+=1;by['tail']['cubes'][0]['origin'][0]=-2;by['tail']['cubes'][0]['size'][0]=4
 hx,hy,hz=head['origin'];hw,hh,hd=head['size'];cx=hx+hw//2;top=hy+hh
 if key=='prawn':
  for b in g['bones']:
   if 'eye' in b['name']:b.pop('cubes',None)
  # Flat compound eyes remain attached to the head, never the antennae. The
  # tiny outward separation prevents coplanar fighting without giving thickness.
  for side,sign in [('left',1),('right',-1)]:
   name=side+'_eye' if not baby else side+'_compound_eye'
   x=hx+hw+1/16 if sign==1 else hx-1/16
   b=by.get(name)
   if b is None:b=add(g,name,'head',[x,top-2,hz+1],[])
   b.update(parent='head',pivot=[x,top-2,hz+1])
   b['cubes']=[cube([x,top-2,hz],[0,2,2])]
 if key=='mantis_shrimp' and not baby:
  head['origin']=[hx,hy,-4];head['size']=[hw,6,8];hx,hy,hz=head['origin'];hw,hh,hd=head['size'];top=hy+hh
  by['head']['cubes']=by['head']['cubes'][:1]+[cube([cx,top-1,hz-2],[0,1,3])]
 # Keep the original Chonky expression. New species have their own face anatomy.
 if key not in ['chonky_shrimp','prawn']:
  for b in g['bones']:
   if 'eye' in b['name']:b.pop('cubes',None)
 if baby:
  # The head and its whiskers remain one assembly as the body bobs and turns.
  by['head']['parent']='body';by['abdomen']['parent']='body'
  for side,sign in [('left',1),('right',-1)]:
   x=hx+hw-1 if sign==1 else hx
   leg=by[side+'_leg'];bx=body['origin'][0]+body['size'][0]-1 if sign==1 else body['origin'][0]+1;y=body['origin'][1]+1
   leg.update(parent='body',pivot=[bx,y,0],rotation=[0,0,-sign*45]);leg['cubes']=[cube([bx if sign==1 else bx-1,y-2,0],[1,2,0])]
   feeler=by[side+'_feeler'];p=[x,top-1,hz+1];length=5 if key=='prawn' else 4
   feeler.update(pivot=p,rotation=[-8,-sign*32,0]);feeler['cubes']=[cube([x,p[1],p[2]-length],[1,0,length])]
   # Paired maxillipeds fill the formerly bare lower face, not a floating plate.
   p=[x,hy+1,hz+1];add(g,side+'_mouth_arm','head',p,[cube([x,p[1]-2,p[2]],[1,2,0],[-30,sign*15,sign*20],p)])
   p=[x,hy+1,hz+1];by[side+'_claw'].update(parent='head',pivot=p,rotation=[-16,-sign*18,0]);by[side+'_claw']['cubes']=[cube([x,p[1]-1,p[2]-2],[1,1,2])]
  if key in ['prawn','crayfish']:
   # Chonky-like juvenile head with a light krill abdomen and flat swimmerets;
   # these are separate native models, never scaled adult geometry.
   abdomen=by['abdomen'];core=abdomen.get('cubes',[])
   if core:
    c=core[0];c['size'][0]=max(2,c['size'][0]-1);c['origin'][0]=-c['size'][0]/2
   for side,sign in [('left',1),('right',-1)]:
    for i in range(2):
     p=[sign,2,2.5+i]
     add(g,side+'_swimmeret_'+str(i),'abdomen',p,[cube([p[0] if sign>0 else p[0]-1,p[1]-2,p[2]],[1,2,0])],[0,0,sign*22])
  if key=='mantis_shrimp':
   # Short stalk with a transverse compound eye; attached inside the top of head.
   by['eyes']['cubes']=[]
   for x in [hx,hx+hw-1]:by['eyes']['cubes'] += [cube([x,top,hz+1],[1,1,1]),cube([x-1 if x==hx else x,top+1,hz],[2,1,2])]
  return
 # Articulated legs distribute along cephalothorax, rather than five overlapping
 # pairs anchored into a short rear rectangle. Front pairs inherit head motion.
 for side,sign in [('left',1),('right',-1)]:
  for i in range(1,6):
   owner=by['head'] if i<=2 else by['body'];c=owner['cubes'][0];o=c['origin'];s=c['size'];x=o[0]+s[0]-1 if sign==1 else o[0]+1;y=o[1]+1
   z=hz+3 if i==1 else hz+hd-3 if i==2 else body['origin'][2]+1+(i-3)*2
   length=3 if key=='prawn' else 4;upper=by[f'{side}_leg_{i}'];lower=by[f'{side}_leg_{i}_lower']
   upper.update(parent=owner['name'],pivot=[x,y,z],rotation=[0,sign*(i-3)*9,-sign*52]);upper['cubes']=[cube([x if sign==1 else x-1,y-length,z],[1,length,0])]
   lower.update(parent=upper['name'],pivot=[x,y-length,z],rotation=[0,0,sign*32]);lower['cubes']=[cube([x if sign==1 else x-1,y-length-3,z],[1,3,0])]
  # Antennae are horizontal one-pixel ribbons; root/tip meet at a shared hinge.
  x=hx+hw-2 if sign==1 else hx+1;p=[x,top-2,hz+1];n=9 if key!='prawn' else 10;tipn=8 if key!='prawn' else 9
  b=by[side+'_antenna'];b.update(pivot=p,rotation=[-7,-sign*32,0]);b['cubes']=[cube([x,p[1],p[2]-n],[1,0,n])]
  t=by[side+'_antenna_tip'];q=[x,p[1],p[2]-n];t.update(pivot=q,rotation=[-7,-sign*12,0]);t['cubes']=[cube([x,q[1],q[2]-tipn],[1,0,tipn])]
  # Short antennules and a visible pair of feeding brushes under the mouth.
  p=[cx+(1 if sign==1 else -2),hy+2,hz+1]
  add(g,side+'_feeler','head',p,[cube([p[0],p[1],p[2]-5],[1,0,5])],[-16,-sign*15,0])
  p=[cx+(2 if sign==1 else -3),hy+1,hz+1];arm=by[side+'_mouth_arm'];arm.update(pivot=p,rotation=[-25,sign*16,sign*15]);arm['cubes']=[cube([p[0],p[1]-3,p[2]],[1,3,0])]
  # Distinct whiskers spread from the same maxilliped hinge, with no duplicate
  # coincident faces. Ribbons stay full one-pixel width even on the small prawn.
  arm['cubes'] += [cube([p[0],p[1]-2,p[2]-length],[1,0,length],[-18,-sign*angle,0],[p[0],p[1]-2,p[2]]) for length,angle in [(3,32),(5,55)]]
 if key=='chonky_shrimp':
  for side,sign in [('left',1),('right',-1)]:
   p=[cx+sign*(hw//2-1),hy+1,hz+4];b=by[side+'_claw'];b.update(parent='head',pivot=p,rotation=[0,sign*12,0])
   b['cubes']=[cube([p[0]-1,p[1]-3,p[2]-4],[2,3,4]),cube([p[0]-2,p[1]-5,p[2]-7],[4,3,4]),cube([p[0],p[1]-4,p[2]-8],[1,1,2])]
 if key=='mantis_shrimp':
  # Restore the diagnostic eye stalks; each stalk is part of its eye bone, so
  # the compound eye never separates from the stalk while scanning.
  for side,sign in [('left',1),('right',-1)]:
   x=hx+hw-3 if sign==1 else hx+1;p=[x,top-1,hz+2];b=by[side+'_eye'];b.update(pivot=p)
   b['cubes']=[cube([x,top-1,hz+1],[1,3,1]),cube([x-1,top+1,hz],[3,2,3])]
   # Remove the old independent stalk; it cannot follow a separately moving eye.
   by[side+'_eye_stalk'].pop('cubes',None)
   # Fan-shaped antennal scale characteristic of stomatopods.
   p=[hx+hw-1 if sign==1 else hx,hy+3,hz+1]
   add(g,side+'_antennal_scale','head',p,[cube([p[0] if sign==1 else p[0]-2,p[1],p[2]-4],[2,0,4])],[-16,-sign*55,sign*10])
   # Folded raptorial forelimb, ending in a blunt striking club, not a lobster claw.
   b=by[side+'_claw'];p=[cx+3*sign,hy+1,hz+3];b.update(parent='head',pivot=p,rotation=[-12,0,sign*8]);b['cubes']=[cube([p[0]-1,p[1]-2,p[2]-4],[2,3,4])]
   club=by[side+'_striker'];club.update(pivot=[p[0],p[1]-1,p[2]-3],parent=b['name']);club['cubes']=[cube([p[0]-2,p[1]-5,p[2]-6],[4,4,3],[-14,0,0],[p[0],p[1]-1,p[2]-3])]
 elif key=='crayfish':
  for side,sign in [('left',1),('right',-1)]:
   b=by[side+'_claw'];p=[cx+sign*(hw//2-1),hy+1,hz+3];b.update(parent='head',pivot=p,rotation=[0,-sign*17,sign*4])
   x=p[0]-1;b['cubes']=[cube([x,p[1]-1,p[2]-5],[2,2,5]),cube([x-1,p[1]-2,p[2]-9],[4,3,5],[-5,0,0],p)]
   # Separated pincer fingers: native one-pixel tips, obvious central opening.
   for offset,yaw in [(-1,-8),(2,8)]:
    q=[x+offset,p[1]-1,p[2]-8];b['cubes'].append(cube([q[0],q[1],q[2]-5],[1,1,5],[0,yaw,0],q))
 elif key=='prawn':
  # A thin rostrum and a tucked feeding hand replace the inherited blocky claws.
  by['head']['cubes']=by['head']['cubes'][:1]+[cube([cx,top-1,hz-5],[0,2,7])]
  for side,sign in [('left',1),('right',-1)]:
   p=[hx+hw-1 if sign==1 else hx,hy+1,hz+2];b=by[side+'_claw'];b.update(parent='head',pivot=p,rotation=[-20,-sign*18,sign*12]);b['cubes']=[cube([p[0],p[1]-3,p[2]],[1,3,0])]
  # Three pleopod pairs follow their actual abdomen segments while swimming.
  for i in range(1,4):
   owner=by['abdomen_'+str(i)];c=owner['cubes'][0];o=c['origin'];s=c['size']
   for side,sign in [('left',1),('right',-1)]:
    x=o[0]+s[0]-1 if sign==1 else o[0];p=[x,o[1]+1,o[2]+1]
    add(g,f'{side}_swimmeret_{i}',owner['name'],p,[cube([x,p[1]-2,p[2]],[1,2,0])],[0,sign*18,sign*20])


 # Reuse the proven articulated three-lobed fan topology, with distinct collars.
 # The old derived fan narrowed into a spike; widening only its cap caused
 # coincident side planes during tail yaw. Each cap now has a different envelope.
 if key in ['mantis_shrimp','crayfish']:
  reference=json.loads((REF/'geo/chonky_shrimp.geo.json').read_text())['minecraft:geometry'][0]
  for original in reference['bones']:
   if original['name'] not in ['tail','left_tail','right_tail']:continue
   target=by[original['name']];replacement=copy.deepcopy(original)
   replacement['pivot'][2]+=1
   for c in replacement.get('cubes',[]):
    c['origin'][2]+=1
    if 'pivot' in c:c['pivot'][2]+=1
   if original['name']=='tail':
    c=replacement['cubes'][0]
    if key=='mantis_shrimp':c['origin'][0]=-9;c['size'][0]=2;c['rotation']=[0,7,0];c['pivot']=[-8,6,20]
    else:c['origin'][1]=5
   target.clear();target.update(replacement)

# Small designed palettes use shell seams, dorsal highlights, speckles, eyes and
# appendage bands. All texels are native opaque pixels; no blurred upscaled art.
def color(key,bone,face,ci,x,y,w,h):
 if key=='prawn' and 'eye' in bone:
  return (235,223,192,255) if x==0 and y==0 else (29,27,25,255)
 tail=('abdomen' in bone or 'tail' in bone);claw=('claw' in bone or 'striker' in bone);feel=any(s in bone for s in ['antenna','feeler','mouth','leg','swimmeret'])
 edge=x==0 or x==w-1 or y==h-1;v=(x*7+y*11+ci*3)%17
 if key=='mantis_shrimp':
  base=(50,156,92) if tail else (86,186,64);base=(213,81,51) if claw else base
  if face=='up' and not feel and not claw:
   if (x//2+2*(y//2)+ci)%4==0:base=(123,184,58)
   elif x in [0,w-1]:base=(29,115,113)
   elif x in [w//2,w//2-1]:base=(113,198,77)
  if face=='down' and not feel:base=(81,129,118)
  if feel:base=(189,65,42) if 'leg' in bone or 'mouth' in bone else (220,125,46)
  if 'antennal_scale' in bone:base=(32,160,161) if x==0 else (203,93,48)
  if tail and ((face in ['east','west'] and y==h-1) or (face in ['up','down'] and x in [0,w-1])):base=(24,84,122)
  if tail and ((face in ['east','west'] and x==w-1) or (face in ['up','down'] and y==0)):base=(132,180,47)
  if bone=='head' and face in ['east','west'] and v<3:base=(204,216,102)
  if 'striker' in bone and face in ['north','east','west'] and x in [0,w-1]:base=(237,162,111)
  if 'eye' in bone:
   if ci==0:return (53,151,175,255)
   return (*((31,38,54) if y==1 else (242,158,195) if x%3!=1 else (246,193,210)),255)
 elif key=='crayfish':
  base=(128,55,43) if not feel else (171,85,53)
  if claw:base=(166,58,43)
  if v in [0,1]:base=(211,132,86) if face!='down' else (99,56,40)
  if tail and ((face in ['east','west'] and x==w-1) or (face in ['up','down'] and y==0)):base=(68,39,39)
  if bone=='head' and face=='up' and x==w//2:base=(196,111,67)
 else:
  base=(191,149,107) if not tail else (205,158,119)
  if face=='down' or feel:base=(229,193,145)
  if (tail and ((face in ['east','west'] and x==w-1) or (face in ['up','down'] and y==0))) or (bone=='head' and face in ['east','west'] and y==h-2):base=(119,87,69)
  if v==0:base=(234,207,161)
  if face=='up' and x==w//2:base=(232,198,150)
 # Native one-pixel rim, curved shell shading and shaded segment seams.
 # UVs are unique per face; this follows the surface rather than random blocks.
 delta=(9 if face=='up' else -15 if face=='down' else 0)+(6 if y==0 else 0)-(9 if edge and not feel else 0)
 if key=='mantis_shrimp' and not feel:
  if face in ['east','west','north','south']:
   delta += 13 if y==0 else 4 if y<h/2 else -13 if y<h-1 else -25
   if x in [0,w-1]:delta-=8
  elif face=='up':
   rim=min(x,w-1-x);delta += -14 if rim==0 else 13 if rim==1 else 6
   if y in [0,h-1]:delta-=9
  else:delta-=8
 if key in ['prawn','crayfish'] and not feel:
  if face in ['east','west','north','south']:
   delta += 12 if y==0 else 3 if y<h/2 else -12 if y<h-1 else -24
   if x in [0,w-1]:delta-=8
  elif face=='up':
   distance=min(x,w-1-x)
   delta += -16 if distance==0 else 13 if distance==1 else 7
   if y in [0,h-1]:delta-=10
  else:delta-=7
  # Fine warm flecks with low contrast, never cream rectangles on dark carapace.
  if key=='crayfish' and v in [0,1]:base=(155,78,57)
  if key=='prawn' and v==0:base=(209,172,126)
 return (*tuple(max(0,min(255,c+delta)) for c in base),255)

def atlas(g,original,key,baby,prefix):
 n=128 if baby else 256;dst=[Image.new('RGBA',(n,n)) for _ in range(2)];src=[]
 for suffix in ['','_closed']:
  p=REF/'textures/entity'/f'{prefix}{key}{suffix}.png';src.append(Image.open(p if p.exists() else REF/'textures/entity'/f'{prefix}{key}.png').convert('RGBA'))
 by={b['name']:b for b in original['bones']};x=y=1;row=0
 for b in g['bones']:
  for ci,c in enumerate(b.get('cubes',[])):
   s=c['size'];zero=[i for i,v in enumerate(s) if v==0];faces={0:['west'],1:['up'],2:['north']}[zero[0]] if zero else list(AXES)
   uv={}
   for face in faces:
    u,v=AXES[face];w,h=s[u],s[v]
    if x+w+1>=n:x=1;y+=row+1;row=0
    assert y+h+1<n,(key,b['name'],y,h)
    uv[face]={'uv':[x,y],'uv_size':[w,h]};patches=[]
    prior=by.get(b['name'],{}).get('cubes',[]);prior=prior[min(ci,len(prior)-1)] if prior else None
    if key=='chonky_shrimp' and prior:
     f=prior['uv'].get(face) or next(iter(prior['uv'].values()));U,V=f['uv'];W,H=f['uv_size']
     for im in src:
      patch=im.crop((U,V,U+abs(W),V+abs(H))).resize((w,h),Image.Resampling.NEAREST)
      opaque=[p for p in patch.getdata() if p[3]];fill=opaque[0] if opaque else (193,153,127,255)
      patch.putdata([(*p[:3],255) if p[3] else (*fill[:3],255) for p in patch.getdata()]);patches.append(patch)
    else:
     patch=Image.new('RGBA',(w,h));patch.putdata([color(key,b['name'],face,ci,dx,dy,w,h) for dy in range(h) for dx in range(w)]);patches=[patch,patch.copy()]
     if 'eye' in b['name'] and (key=='mantis_shrimp'):
      patches[1]=Image.new('RGBA',(w,h),(94,89,102,255))
     if 'eye' in b['name'] and key=='prawn':
      patches[1]=Image.new('RGBA',(w,h),(148,105,76,255))
      for ex in range(w):patches[1].putpixel((ex,h-1),(40,29,25,255))
    if key=='chonky_shrimp' and 'eye' in b['name']:
     patches[1]=Image.new('RGBA',(w,h),(174,126,103,255))
     if face in ['north','south']:
      for ex in range(w):patches[1].putpixel((ex,h-1),(62,42,38,255))
    for im,patch in zip(dst,patches):im.paste(patch,(x,y))
    x+=w+1;row=max(row,h)
   c['uv']=uv
 # The mouth sits between the paired maxillipeds, with a small dark labrum.
 head=next(b for b in g['bones'] if b['name']=='head')['cubes'][0]
 U,V=head['uv']['north']['uv'];w,h=head['uv']['north']['uv_size']
 for im in dst:
  for dx in range(min(2,w)):im.putpixel((U+(w-1)//2+dx,V+h-1),(76,48,40,255))
 # Prawn eyes belong exclusively on the sides; crayfish eyes on the front.
 # Paint into the carapace without any additional coplanar eye overlay.
 if key=='crayfish':
  c=next(b for b in g['bones'] if b['name']=='head')['cubes'][0]
  for face in (['east','west'] if key=='prawn' else ['north']):
   U,V=c['uv'][face]['uv'];w,h=c['uv'][face]['uv_size'];points=[(0,0),(w-2,0)] if face=='north' else [(max(0,w-2) if face=='west' else 0,0)]
   for closed,im in enumerate(dst):
    for ex,ey in points:
     for dy in range(min(2,h)):
      for dx in range(min(2,w-ex)):
       im.putpixel((U+ex+dx,V+ey+dy), (117,83,62,255) if closed else (28,27,26,255) if dx or dy else (225,216,189,255))
 g['description']['texture_width']=g['description']['texture_height']=n
 return dst

for key in KEYS:
 for baby in [False,True]:
  pre='baby/' if baby else '';p=f'{pre}{key}';reference='baby/chonky_shrimp' if baby and key in ['prawn','crayfish'] else p;d=json.loads((REF/'geo'/f'{reference}.geo.json').read_text());g=d['minecraft:geometry'][0];g['description']['identifier']='geometry.'+key;old=copy.deepcopy(g);rebuild(g,key,baby);images=atlas(g,old,key,baby,pre)
  for folder in ['geo','geo/carcass']:(A/folder/f'{p}.geo.json').write_text(json.dumps(d,indent=2)+'\n')
  for suffix,im in zip(['','_closed'],images):im.save(A/'textures/entity'/f'{p}{suffix}.png')
  dead=images[1].copy();dead.putdata([((r*3+280)//5,(gg*3+260)//5,(bb*3+250)//5,a) for r,gg,bb,a in dead.getdata()]);dead.save(A/'textures/entity/carcass'/f'{p}.png')
print('8 rigs rebuilt: restored Chonky eyes, attached face details, one quad per native planar appendage, species-specific atlases')

# Pose additions share each clip's clock and only rotate attached appendages.
for key in ['mantis_shrimp','prawn']:
 p=A/'animations'/f'{key}.animation.json';d=json.loads(p.read_text())
 for name,c in d['animations'].items():
  duration=c['animation_length']
  if key=='mantis_shrimp' and name in ['idle','forage','sensory_orient','court_observe']:
   for side,sign in [('left',1),('right',-1)]:
    c['bones'][side+'_eye']={'rotation':{str(round(duration*i/4,6)):[0,sign*a,0] for i,a in enumerate([0,14,0,-10,0])}}
  if key=='prawn' and name in ['walk','patrol','flee','bonded_follow']:
   for i in range(1,4):
    for side,sign in [('left',1),('right',-1)]:
     c['bones'][f'{side}_swimmeret_{i}']={'rotation':{str(round(duration*j/4,6)):[sign*a,0,0] for j,a in enumerate([0,14,0,-14,0])}}
 p.write_text(json.dumps(d,indent=2)+'\n')
