"""Native abyssal anatomy and UV atlases. No runtime model scaling or dynamic lights.
Fantasy morphs: luminous dorsal ribbon/barbels; translucent defensive cucumber.
Uses the committed base anatomy in the runtime resources; run after restoring the base resources if rebuilding the full atlas.
"""
from pathlib import Path
from PIL import Image
import json,copy,colorsys,math
R=Path(__file__).resolve().parents[2]; A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
AXES={'north':(0,1),'south':(0,1),'west':(2,1),'east':(2,1),'up':(0,2),'down':(0,2)}
def cube(o,s):return {'origin':list(o),'size':list(s)}
def bone(name,parent,pivot,cubes,rotation=None):
 b={'name':name,'parent':parent,'pivot':list(pivot),'cubes':cubes}
 if rotation:b['rotation']=rotation
 return b

def hag(baby=False):
 n=2 if baby else 4;length=5 if baby else 7;start=-4 if baby else -12;w=2 if baby else 4;h=2 if baby else 3
 bs=[bone('root','', [0,0,0],[]),bone('body','root',[0,0,0],[])];bs[0].pop('parent')
 for i in range(n):
  z=start+i*length;width=w if i<n-1 else max(2,w-1)
  bs.append(bone('segment_'+str(i),'body' if i==0 else 'segment_'+str(i-1),[0,1,z],[cube([-width//2,0,z],[width,h,length])]))
  bs.append(bone('glow_dorsal_'+str(i),'segment_'+str(i),[0,h,z],[cube([0,h,z],[0,2 if baby else 4,length])]))
 front=start-(3 if baby else 4);bs.append(bone('head','body',[0,1,start],[cube([-w//2,0,front],[w,h,start-front])]))
 bs.append(bone('glow_crown','head',[0,h,front+1],[cube([0,h,front+1],[0,3 if baby else 7,2])]))
 # Distinct front mouth planes are separated; the animated mouth never shares depth with lips.
 bs.append(bone('closed_lips','head',[0,1,front],[cube([-1,0,front-.025],[2,h,0])]))
 bs.append(bone('mouth','head',[0,1,front],[cube([-2,-1,front-.16],[4,4,0])]))
 for sign in [-1,1]:
  bs.append(bone('tooth_'+str(sign),'mouth',[sign*1.5,1,front-.23],[cube([-2 if sign<0 else 1,-1,front-.23],[1,4,0])]))
  for i in range(3):
   x=sign*(w//2-1);y=1+i%2;z=front+1+i
   bs.append(bone(f'feeler_{sign}_{i}','head',[x,y,z],[cube([x,y,z-(4+i)],[1,0,4+i])],[(-12+i*14),sign*(30+i*18),0]))
 z=start+n*length;bs.append(bone('tail','segment_'+str(n-1),[0,1,z],[cube([0,0,z],[0,3 if baby else 5,3 if baby else 5])]))
 return bs

def cucumber(baby=False):
 w,h,L=(4,3,10) if baby else (6,5,18);front=-L//2;top=h
 bs=[bone('root','',[0,0,0],[]),bone('body','root',[0,2,0],[])];bs[0].pop('parent')
 # Organs use a separate opaque material pass; the skin blends over them.
 organs=[cube([-1,1,front+2],[2,1,2])]
 for i in range(3 if baby else 5):
  z=front+4+i*2;organs.append(cube([-1 if i%2==0 else 0,1,z],[1,1,2]))
 bs.append(bone('organs_gut','body',[0,2,0],organs))
 bs.append(bone('organs_gonad','body',[0,2,0],[cube([1,2,front+3],[1,1,3 if baby else 5])]))
 bs.append(bone('skin','body',[0,2,0],[cube([-w//2,0,front],[w,h,L])]))
 bs.append(bone('oral','body',[0,2,front],[cube([-1,1,front-1],[2,2,2])]))
 for i in range(6):
  theta=math.radians(i*60);p=[round(math.cos(theta)*1.3,4),round(2+math.sin(theta)*1.3,4),front-1]
  bs.append(bone('oral_tentacle_'+str(i),'oral',p,[cube([p[0]-.5,p[1],p[2]-1/32],[1,3 if baby else 5,0])],[18+(i%3)*9,0,i*60-90]))
 # Individual flat papillae and tube feet: one quad each, no duplicate opposing face.
 for sign in [-1,1]:
  for i in range(3 if baby else 6):
   z=front+1+i*(2 if baby else 3);x=sign*(w//2);p=[x,top-1,z]
   bs.append(bone(f'papilla_{sign}_{i}','body',p,[cube([x,top-1,z],[1,3 if i%2 else 2,0])],[0,0,-sign*32]))
   x=sign*(w//2-1);p=[x,1,z];bs.append(bone(f'podium_{sign}_{i}','body',p,[cube([x,0,z],[1,1,0])],[0,0,sign*24]))
 return bs

def atlas(bs,key,baby,variant):
 n=128 if baby else 256;im=Image.new('RGBA',(n,n));masks=[Image.new('RGBA',(n,n)) for _ in range(6)];x=y=1;row=0;hue=(variant%6)*.018
 for bi,b in enumerate(bs):
  for ci,c in enumerate(b.get('cubes',[])):
   s=c['size'];zero=[i for i,v in enumerate(s) if v==0];faces={0:['east'],1:['up'],2:['north']}[zero[0]] if zero else list(AXES);c['uv']={}
   for f in faces:
    u,v=AXES[f];W,H=int(s[u]),int(s[v]);assert W>0 and H>0
    if x+W+1>=n:x=1;y+=row+1;row=0
    assert y+H+1<n
    c['uv'][f]={'uv':[x,y],'uv_size':[W,H]}
    name=b['name'];luminous=name.startswith(('glow_','feeler_')) or name=='tail' if key=='deep_hagfish' else name.startswith(('papilla_','oral_tentacle_','podium_'))
    for dy in range(H):
     for dx in range(W):
      edge=min(dx,W-1-dx,dy,H-1-dy);tone=(18 if f=='up' else -15 if f=='down' else 0)+(9 if dy==0 else -8 if dy==H-1 else 0)
      if key=='deep_hagfish':
       rgb=(46+tone,38+tone,67+tone);alpha=255
       if name.startswith('segment_') and (dx+2*dy+bi)%11==0:rgb=(74+tone,59+tone,91+tone)
       if name.startswith('tooth'):rgb=(221,217,190)
       if name in ['mouth','closed_lips']:rgb=(25,16,37)
       if luminous:rgb=[(38,120,164),(38,136,178),(48,158,194),(78,184,210)][(dx+dy)%4]
      else:
       rgb=(118+tone,113+tone,153+tone);alpha=66 if name=='skin' else 190
       if name=='skin':
        # Pale edges and sparse surface chromatophores; centre remains glassy.
        alpha=88 if edge==0 else 58
        if (dx*7+dy*3+variant)%31==0:rgb=(164,138,186);alpha=108
       if name=='organs_gut':rgb=(185+tone,91+tone,121+tone);alpha=255
       if name=='organs_gonad':rgb=(222+tone,156+tone,106+tone);alpha=255
       if luminous:rgb=(101+tone,150+tone,178+tone);alpha=184
      im.putpixel((x+dx,y+dy),(*[max(0,min(255,int(c))) for c in rgb],alpha))
      if luminous:
       for frame,m in enumerate(masks):
        # Spatially phased groups move along the crest/body instead of flashing
        # the entire animal white. One small cached mask, one pass per creature.
        wave=(frame+bi+dx//2+dy)%6
        value=1 if wave in [0,1] else .38 if key=='deep_hagfish' else .06
        rr,gg,bb=colorsys.hsv_to_rgb((.49+hue+.035*frame+(0 if key=='deep_hagfish' else (bi%3)*.018))%1,.65,1)
        m.putpixel((x+dx,y+dy),(int(rr*255*value),int(gg*255*value),int(bb*255*value),255))
    x+=W+1;row=max(row,H)
 return im,masks,n

def write(key,baby=False,variant=0):
 bs=hag(baby) if key=='deep_hagfish' else cucumber(baby);im,masks,n=atlas(bs,key,baby,variant)
 model=key+('_baby' if baby else '')+('_p'+str(variant) if key=='deep_hagfish' and not baby else '')
 tex=key+('_baby' if baby else '')+('_p'+str(variant) if key=='deep_hagfish' else '')
 d={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.'+model,'texture_width':n,'texture_height':n,'visible_bounds_width':7,'visible_bounds_height':4,'visible_bounds_offset':[0,1,0]},'bones':bs}]}
 for folder in ['geo','geo/carcass']:(A/folder/(model+'.geo.json')).write_text(json.dumps(d,indent=2)+'\n')
 for suffix in ['', '_closed']:im.save(A/'textures/entity'/(tex+suffix+'.png'))
 for i,m in enumerate(masks):m.save(A/'textures/entity'/(tex+'_glow_'+str(i)+'.png'))
 dead=im.copy();dead.putdata([(int(r*.65),int(g*.6),int(b*.6),a) for r,g,b,a in dead.getdata()]);dead.save(A/'textures/entity/carcass'/(tex+'.png'))
 # Existing carcass selection sometimes uses the unphenotyped path.
 if variant==0:
  for folder in ['geo','geo/carcass']:(A/folder/(key+('_baby' if baby else '')+'.geo.json')).write_text(json.dumps(d,indent=2)+'\n')
  dead.save(A/'textures/entity/carcass'/(key+('_baby' if baby else '')+'.png'))
  im.save(A/'textures/entity'/(key+('_baby' if baby else '')+'.png'))
for baby in [False,True]:
 for v in range(26):write('deep_hagfish',baby,v)
 write('deep_sea_cucumber',baby)
# All same-named lifecycle bones survive the animation transition. New appendages
# animate procedurally around their attached hinges, never through scale.
for key,source in [('deep_hagfish','hagfish'),('deep_sea_cucumber','sea_cucumber')]:
 for baby in [False,True]:
  name=source+('_baby' if baby else '')+'.animation.json';d=json.loads((A/'animations'/name).read_text())
  (A/'animations'/(key+('_baby' if baby else '')+'.animation.json')).write_text(json.dumps(d,indent=2)+'\n')
print('Abyssal adult/baby anatomy, lifecycle atlases, six spatial emission masks generated')

# Corpses share the new meshes; refresh authoritative collision descriptors too.
import runpy
runpy.run_path(str(R/"tools/assets/remains_bounds.py"))
