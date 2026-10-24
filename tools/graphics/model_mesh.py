"""Native Bedrock geometry, UV, keyframe and orthographic draw helpers. No GL setup."""
import numpy as np
import math,json
from pathlib import Path
from PIL import Image,ImageDraw
A=Path(__file__).resolve().parents[2]/"modules/taremon-shores/src/main/resources/assets/taremon_shores"

def trans(v):
 m=np.eye(4);m[:3,3]=v;return m

def rotate(v):
 x,y,z=v;cx,sx=math.cos(x),math.sin(x);cy,sy=math.cos(y),math.sin(y);cz,sz=math.cos(z),math.sin(z)
 return np.array([[cz,-sz,0,0],[sz,cz,0,0],[0,0,1,0],[0,0,0,1]])@np.array([[cy,0,sy,0],[0,1,0,0],[-sy,0,cy,0],[0,0,0,1]])@np.array([[1,0,0,0],[0,cx,-sx,0],[0,sx,cx,0],[0,0,0,1]])

def sample(track,t):
 if not isinstance(track,dict):return track
 keys=sorted((float(k),v) for k,v in track.items());low=keys[0];high=keys[-1]
 for k,v in keys:
  if k<=t:low=(k,v)
  if k>=t:high=(k,v);break
 blend=0 if low[0]==high[0] else (t-low[0])/(high[0]-low[0]);return np.array(low[1])*(1-blend)+np.array(high[1])*blend

def mesh(model,pose=None,clip=None,time=0,animation_key=None,metadata=None):
 if model in ['seahorse','carcass/seahorse']:model=model.replace('seahorse','seahorse_form_0');animation_key='seahorse'
 geo=json.loads((A/'geo'/f'{model}.geo.json').read_text())['minecraft:geometry'][0];mats={};faces=[];tw=geo['description']['texture_width'];th=geo['description']['texture_height'];animated={}
 if clip:
  c=json.loads((A/'animations'/f'{animation_key or model}.animation.json').read_text())['animations'][clip];time=time%c['animation_length'] if c.get('loop',False) is True else min(time,c['animation_length']);animated=c['bones']
 for b in geo['bones']:
  name=b['name'];pv=np.array(b.get('pivot',[0,0,0]),float)/16;pv[0]*=-1;part=(pose or {}).get(name,{});anim=animated.get(name,{})
  rot=np.radians(sample(anim.get('rotation',[0,0,0]),time))+np.radians(b.get('rotation',[0,0,0]));rot[:2]*=-1;pos=np.array(sample(anim.get('position',[0,0,0]),time))/16;pos[0]*=-1;scale=np.array(sample(anim.get('scale',[1,1,1]),time));sc=np.diag([*scale,1])
  if pose:rot+=np.array([part.get('x',0),part.get('y',0),part.get('z',0)]);pos[1]+=part.get('offsetY',0)/16
  if name=='cirri' and clip and (clip.startswith('filter') or clip in ['courtship','lay_brood']):
   pos[1]=(-.65 if clip.startswith('filter') else 0)/16
   if model!='razor_limpet_body':rot[0]=-math.pi/2;pos[2]=-3/16
  mat=mats.get(b.get('parent'),np.eye(4))@trans(pos)@trans(pv)@rotate(rot)@sc@trans(-pv);mats[name]=mat
  if part.get('hidden',False) or name in ['pouch','brood'] and clip not in ['male_gestate_idle','brood_idle','give_birth']:continue
  for cube in b.get('cubes',[]):
   ox,oy,oz=cube['origin'];dx,dy,dz=cube['size'];x=-(ox+dx)/16;y=oy/16;z=oz/16;X=x+dx/16;Y=y+dy/16;Z=z+dz/16
   qs=[[[x,Y,z],[X,Y,z],[X,y,z],[x,y,z]],[[X,Y,Z],[x,Y,Z],[x,y,Z],[X,y,Z]],[[x,Y,Z],[x,Y,z],[x,y,z],[x,y,Z]],[[X,Y,z],[X,Y,Z],[X,y,Z],[X,y,z]],[[x,Y,Z],[X,Y,Z],[X,Y,z],[x,Y,z]],[[x,y,z],[X,y,z],[X,y,Z],[x,y,Z]]]
   raw=cube['uv']
   if isinstance(raw,list):
    u,v=raw;uvs={'north':(u+dz,v+dz,dx,dy),'south':(u+2*dz+dx,v+dz,dx,dy),'west':(u,v+dz,dz,dy),'east':(u+dz+dx,v+dz,dz,dy),'up':(u+dz,v,dx,dz),'down':(u+dz+dx,v,dx,dz)}
   else:uvs={n:tuple(v['uv']+v['uv_size']) for n,v in raw.items()}
   cp=np.array(cube.get('pivot',[0,0,0]),float)/16;cp[0]*=-1;cr=np.radians(cube.get('rotation',[0,0,0]));cr[:2]*=-1;cm=mat@trans(cp)@rotate(cr)@trans(-cp)
   for n,q in zip(['north','south','west','east','up','down'],qs):
    if n not in uvs:continue
    q=np.array(q);normal=np.cross(q[1]-q[0],q[2]-q[0]);L=np.linalg.norm(normal)
    if L<1e-9:continue
    normal=cm[:3,:3]@(normal/L);q=(cm@np.column_stack([q,np.ones(4)]).T).T[:,:3];u,v,w,h=uvs[n];
    if metadata is not None:metadata.append((name,n,all(v>0 for v in cube['size'])))
    faces.append((q,[(u/tw,v/th),((u+w)/tw,v/th),((u+w)/tw,(v+h)/th),(u/tw,(v+h)/th)],normal))
 return faces


def render(groups,center,span,title,context,font=None):
 ns=context
 target=np.array(center,float);eye=target+[3,2,-5];f=target-eye;f/=np.linalg.norm(f);side=np.cross(f,[0,1,0]);side/=np.linalg.norm(side);up=np.cross(side,f);view=np.eye(4);view[0,:3]=side;view[1,:3]=up;view[2,:3]=-f;view[:3,3]=-view[:3,:3]@eye;h=span/2
 ns['uniform'](b'ProjMat',np.array([[1/h,0,0,0],[0,1/h,0,0],[0,0,-2/30,-1],[0,0,0,1]]));ns['uniform'](b'ModelViewMat',view);ns['clearcolor'](.09,.16,.20,1);ns['clear'](0x4000|0x0100)
 for faces,texture in groups:
  tex=ns['texture'](0,texture);data=np.zeros(len(faces)*6,ns['DT']);idx=0
  for xyz,uv,n in faces:
   n=n/max(1e-9,np.linalg.norm(n))
   for i in [0,1,2,2,3,0]:r=data[idx];idx+=1;r['pos']=xyz[i];r['color']=[255]*4;r['uv']=uv[i];r['light']=[240,240];r['normal']=np.round(n*127).astype(np.int8)
  ns['upload'](data);ns['draw'](4,0,len(data));ns['gl']('glDeleteTextures',None,[ns['I'],ns['P']])(1,__import__('ctypes').byref(tex))
 pix=np.empty((512,512,4),np.uint8);ns['read'](0,0,512,512,0x1908,0x1401,pix.ctypes.data);im=Image.fromarray(pix[::-1,:,:3].copy());ImageDraw.Draw(im).text((10,10),title,font=font,fill='white');return im
