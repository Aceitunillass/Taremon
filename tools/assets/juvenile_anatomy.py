"""Native larval mantis and veliger-inspired snail; no adult or renderer scaling.
Run after baby_shrimp_reference and before shrimp_bounds/carcass_detail.
"""
from pathlib import Path
import json,math
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
AX={'north':(0,1),'south':(0,1),'west':(2,1),'east':(2,1),'up':(0,2),'down':(0,2)}
class Native:
 def __init__(self,key):self.key=key;self.bones=[];self.im=Image.new('RGBA',(128,128));self.u=1;self.v=1;self.row=0
 def bone(self,name,parent=None,pivot=(0,0,0),rotation=None):
  b={'name':name,'pivot':list(pivot)}
  if parent:b['parent']=parent
  if rotation:b['rotation']=rotation
  self.bones.append(b);return b
 def box(self,b,o,s,color,style='skin'):
  uv={}
  for f,(i,j) in AX.items():
   w,h=s[i],s[j]
   if not w or not h:continue
   if 0 in s and uv:continue # One physical sheet, never coincident reverse faces.
   if self.u+w>=127:self.u=1;self.v+=self.row+1;self.row=0
   assert self.v+h<128
   uv[f]={'uv':[self.u,self.v],'uv_size':[w,h]}
   for y in range(h):
    for x in range(w):
     shade=(13 if f=='up' else -18 if f=='down' else 5-7*y)+((x+y)%3-1)*5
     rgb=tuple(max(0,min(255,c+shade)) for c in color[:3]);alpha=color[3]
     if style=='velum':
      # A ciliated rim and translucent centre, each texel remains one model pixel.
      alpha=185 if y==h-1 or x==0 else 86;rgb=(211-12*y,224-8*y,230-3*y)
     if style=='larval_eye' and f=='up' and x==0 and y==0:rgb=(151,169,174);alpha=145
     self.im.putpixel((self.u+x,self.v+y),(*rgb,alpha))
   self.row=max(self.row,h);self.u+=w+1
  b.setdefault('cubes',[]).append({'origin':list(o),'size':list(s),'uv':uv})
 def finish(self):
  d={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.baby_'+self.key,'texture_width':128,'texture_height':128,'visible_bounds_width':2,'visible_bounds_height':2,'visible_bounds_offset':[0,.25,0]},'bones':self.bones}]}
  for folder in ['geo/baby','geo/carcass/baby']:(A/folder/f'{self.key}.geo.json').write_text(json.dumps(d,indent=2)+'\n')
  self.im.save(A/'textures/entity/baby'/f'{self.key}.png');closed=self.im.copy()
  for b in self.bones:
   if not (b['name'].startswith('pupil_') or self.key=='mantis_shrimp' and b['name']=='eyes'):continue
   for c in b.get('cubes',[]):
    for uv in c['uv'].values():
     u,v=uv['uv'];w,h=uv['uv_size']
     for y in range(h):
      for x in range(w):closed.putpixel((u+x,v+y),(202,213,214,min(90,self.im.getpixel((u+x,v+y))[3])) if self.key=='mantis_shrimp' else (159,189,192,255))
  closed.save(A/'textures/entity/baby'/f'{self.key}_closed.png')
  dead=closed.copy();dead.putdata([((r*3+280)//5,(g*3+260)//5,(b*3+250)//5,a) for r,g,b,a in dead.getdata()]);dead.save(A/'textures/entity/carcass/baby'/f'{self.key}.png')
_approved=json.loads((R/'art/reference/shrimp/baby-chonky-approved/chonky_shrimp.geo.json').read_text())['minecraft:geometry'][0]
_baby_parts={b['name']:b['cubes'][0] for b in _approved['bones'] if b.get('cubes')}
def baby_chonky_part(name,clearance_z=0):
 c=_baby_parts[name];o=list(c['origin']);o[2]+=clearance_z;return o,list(c['size'])
n=Native('mantis_shrimp');n.bone('root')
# The approved baby Chonky's compact body/head/abdomen sizes, with neutral translucent larval colours.
body=n.bone('body','root',(0,2.5,0));n.box(body,*baby_chonky_part('body'),(191,207,208,78))
head=n.bone('head','body',(0,3.5,-3));n.box(head,*baby_chonky_part('head',-1/32),(201,214,214,85))
abd=n.bone('abdomen','body',(0,2,3));n.box(abd,*baby_chonky_part('abdomen'),(196,210,211,88))
tail=n.bone('tail','abdomen',(0,1,4));n.box(tail,*baby_chonky_part('tail'),(207,217,221,110))
org=n.bone('organs_digestive','body');n.box(org,[-.5,2,-1.5],[1,1,3],(185,157,113,255))
eyes=n.bone('eyes','head',(0,5,-3))
for side,sign in [('left',1),('right',-1)]:
 # Short clear stalks and clear horizontal eye caps; one soft grey upper texel.
 # No black pupil, dark band or separate floating eye overlay.
 n.box(eyes,[1 if sign>0 else -2,5,-3],[1,1,1],(198,214,214,78))
 n.box(eyes,[.5 if sign>0 else -2.5,6,-3.5],[2,1,2],(207,219,220,94),'larval_eye')
 f=n.bone(side+'_feeler','head',(sign,4.5,-3));n.box(f,[sign,4,-7],[0,1,4],(207,220,223,110))
 claw=n.bone(side+'_claw','head',(sign*(2+1/32),2.5,-2.5));n.box(claw,[2+1/32 if sign>0 else -3-1/32,2,-3],[1,1,2],(202,216,220,112))
 leg=n.bone(side+'_leg','body',(sign*2,1,-1));n.box(leg,[1 if sign>0 else -3,0,-1],[2,2,0],(202,216,219,96))
 arm=n.bone(side+'_mouth_arm','head',(sign*.5,2.5,-4-2/32));n.box(arm,[0 if sign>0 else -1,2,-4-2/32],[1,1,0],(208,219,219,100))
n.finish()
n=Native('turban_snail');n.bone('root');b=n.bone('body','root');n.box(b,[-2,0,0],[4,2,4],(189,207,217,82));h=n.bone('head','body',(0,1,0));n.box(h,[-1.5,0,-2],[3,2,2],(187,208,217,100));org=n.bone('organs_viscera','body');n.box(org,[-1,2,1],[2,3,3],(177,146,109,255));n.box(org,[-.5,.5,-1],[1,1,3],(178,122,127,255));eyes=n.bone('eyes','head')
for side,sign in [('left',1),('right',-1)]:
 f=n.bone(side+'_feeler','head',(sign*1.5,1,-2));n.box(f,[sign*1.5-(0 if sign>0 else 1),1,-4],[1,0,2],(190,216,229,180));p=n.bone('pupil_'+side,'eyes');n.box(p,[.5 if sign>0 else -1.5,1,-2-1/32],[1,1,0],(22,33,42,255))
veil=n.bone('veil','head',(0,1,-2))
# Three lobes on each side. All hinge at the head, do not float around it.
for side,sign in [('left',1),('right',-1)]:
 group=n.bone(side+'_velum','veil',(sign*1,1,-2-1/32))
 for i,angle in enumerate([-50,0,50]):
  b=n.bone(side+'_velar_lobe_'+str(i),group['name'],(sign*1,1,-2+(i*2+(1 if sign>0 else 2))/32),[0,0,-sign*(90+angle)]);n.box(b,[sign*1-1,1,-2+(i*2+(1 if sign>0 else 2))/32],[2,4,0],(205,218,230,150),'velum')
n.finish();print('Compact Chonky-derived mantis and unchanged six-lobed snail authored')
