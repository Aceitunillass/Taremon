"""CPU depth-buffer preview of runtime shell fragments, cushion UVs and brood texels.
No Minecraft client, invented geometry or AI illustrations. Native pixels only.
"""
from pathlib import Path
import json,math
import numpy as np
from PIL import Image,ImageDraw,ImageFont
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/urchin-nest';O.mkdir(parents=True,exist_ok=True)
NAMES=['north','south','west','east','down','up'];NS=[(0,0,-1),(0,0,1),(-1,0,0),(1,0,0),(0,-1,0),(0,1,0)]
def box(a,b,uv,texture,color=(1,1,1)):
 x,y,z=a;X,Y,Z=b
 qs=[[[X,Y,z],[x,Y,z],[x,y,z],[X,y,z]],[[x,Y,Z],[X,Y,Z],[X,y,Z],[x,y,Z]],[[x,Y,z],[x,Y,Z],[x,y,Z],[x,y,z]],[[X,Y,Z],[X,Y,z],[X,y,z],[X,y,Z]],[[x,y,z],[X,y,z],[X,y,Z],[x,y,Z]],[[x,Y,Z],[X,Y,Z],[X,Y,z],[x,Y,z]]]
 result=[]
 for fi,f in enumerate(NAMES):
  if f not in uv:continue
  u,v,U,V=uv[f];tex=[(u,V),(U,V),(U,v),(u,v)]if fi>=4 else[(u,v),(U,v),(U,V),(u,V)]
  result.append((np.array(qs[fi],float),np.array(tex,float),texture,color))
 return result

def shell(key,limit=None):
 d=json.loads((A/'shell_growth'/f'{key}.json').read_text());im=Image.open(A/'textures/entity'/f'{key}.png').convert('RGBA');out=[]
 for f in d['voxels'][:limit]:
  if f.get('pearl'):continue
  faces=box(f['from'],f['to'],{k:[q/128 for q in v]for k,v in f['uv'].items()},im)
  for de in f.get('details',[]):faces+=box(de['from'],de['to'],{de['face']:[q/128 for q in de['uv']]},im)
  # Same Euler order and pivot as ShellRenderer.
  x,y,z=np.radians(f['rotation']);cx,sx=math.cos(x),math.sin(x);cy,sy=math.cos(y),math.sin(y);cz,sz=math.cos(z),math.sin(z)
  mat=np.array([[cz,-sz,0],[sz,cz,0],[0,0,1]])@np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]])@np.array([[1,0,0],[0,cx,-sx],[0,sx,cx]])
  pivot=np.array(f['pivot']);out +=[((mat@(q-pivot).T).T+pivot,uv,im,c)for q,uv,im,c in faces]
 return out

def nest(eggs):
 im=Image.open(A/'textures/entity/gull_nest_straw.png').convert('RGBA');white=Image.new('RGBA',(1,1),'white');uv={f:[0,0,1,.25 if i<4 else 1]for i,f in enumerate(NAMES)};out=box([-7.995,.005,-7.995],[7.995,3.995,7.995],uv,im)
 for i in range(min(2,eggs)):
  cx=0 if eggs==1 else -4 if i==0 else 4
  for x in range(-2,3):
   for z in range(-2,3):
    for y in range(4,10):
     if (y in [4,9]and(abs(x)>1 or abs(z)>1))or(abs(x)==2 and abs(z)==2):continue
     rgb=0x92856F if (x*13+z*7+y*3+i*11)%11<2 else 0xD9CDB0 if (x+y+z)%3==0 else 0xECE2C7
     c=tuple((rgb>>s&255)/255 for s in [16,8,0]);out+=box([cx+x,y,z],[cx+x+1,y+1,z+1],{f:[0,0,1,1]for f in NAMES},white,c)
 return out

def draw(faces,title,size=(510,400),angle=0):
 seen=set();unique=[]
 for face in faces:
  q,uv,im,c=face;token=tuple(sorted(tuple(np.round(p,6))for p in q))
  if token not in seen:seen.add(token);unique.append(face)
 faces=unique
 w,h=size;pts=np.concatenate([q for q,*_ in faces]);mid=(pts.min(0)+pts.max(0))/2
 ca,sa=math.cos(angle),math.sin(angle);rot=np.array([[ca,0,sa],[0,1,0],[-sa,0,ca]]);right=np.array([.857,0,.514]);up=np.array([-.207,.916,.345]);depth=-np.cross(right,up);view=np.array([right,up,depth])@rot
 allp=(pts-mid)@view.T;scale=min((w-56)/np.ptp(allp[:,0]),(h-90)/np.ptp(allp[:,1]));pixels=np.full((h,w,3),[24,40,47],dtype=np.uint8);zbuf=np.full((h,w),-np.inf)
 for q,uv,im,c in faces:
  normal=np.cross(q[1]-q[0],q[2]-q[0]);l=np.linalg.norm(normal)
  if l<1e-8:continue
  normal/=l;shade=.63+.37*max(0,float(np.dot(normal,[.15,.9,-.35])));p=(q-mid)@view.T;p[:,0]=p[:,0]*scale+w/2;p[:,1]=-p[:,1]*scale+h/2+14
  tex=np.array(im);th,tw=tex.shape[:2]
  for ids in [(0,1,2),(0,2,3)]:
   t=p[list(ids)];T=uv[list(ids)];x0=max(0,math.floor(t[:,0].min()));x1=min(w-1,math.ceil(t[:,0].max()));y0=max(0,math.floor(t[:,1].min()));y1=min(h-1,math.ceil(t[:,1].max()))
   if x1<x0 or y1<y0:continue
   xx,yy=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5);a,b,cc=t;den=(b[1]-cc[1])*(a[0]-cc[0])+(cc[0]-b[0])*(a[1]-cc[1])
   if abs(den)<1e-9:continue
   u=((b[1]-cc[1])*(xx-cc[0])+(cc[0]-b[0])*(yy-cc[1]))/den;v=((cc[1]-a[1])*(xx-cc[0])+(a[0]-cc[0])*(yy-cc[1]))/den;s=1-u-v;z=u*a[2]+v*b[2]+s*cc[2];st=u[...,None]*T[0]+v[...,None]*T[1]+s[...,None]*T[2];sample=tex[np.clip((st[:,:,1]*th).astype(int),0,th-1),np.clip((st[:,:,0]*tw).astype(int),0,tw-1)];mask=(u>=-1e-7)&(v>=-1e-7)&(s>=-1e-7)&(z>zbuf[y0:y1+1,x0:x1+1])&(sample[:,:,3]>=128)
   zbuf[y0:y1+1,x0:x1+1][mask]=z[mask];pixels[y0:y1+1,x0:x1+1][mask]=np.clip(sample[:,:,:3][mask]*np.array(c)*shade,0,255).astype(np.uint8)
 result=Image.fromarray(pixels);ImageDraw.Draw(result).text((14,12),title,fill='white',font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',17));return result

if __name__=='__main__':
 sheet=Image.new('RGB',(1530,800));items=[('sea_urchin',None,'Adult / normal shell'),('baby_sea_urchin',92,'Baby / actual 92-fragment prefix'),('baby_sea_urchin',None,'Adult / grown baby shell')]
 for i,(key,limit,title)in enumerate(items):sheet.paste(draw(shell(key,limit),title),(510*i,0))
 sheet.paste(draw(nest(0),'Nest / own straw atlas'),(0,400));sheet.paste(draw(nest(2),'Nest / two speckled gull eggs'),(510,400))
 panel=Image.new('RGB',(510,400),(24,40,47));dd=ImageDraw.Draw(panel);dd.text((14,12),'Brood atlases / nearest pixel samples',fill='white')
 for i,key in enumerate(['gastropod','hermit','chonky']):
  im=Image.open(A/'textures/entity'/f'eggs_{key}.png').convert('RGB').resize((144,144),Image.Resampling.NEAREST);panel.paste(im,(15+i*165,95));dd.text((15+i*165,260),key,fill='white')
 dd.text((15,310),'CPU geometry preview; not an in-game capture.',fill='white');sheet.paste(panel,(1020,400));sheet.save(O/'PREVIEW_URCHIN_NEST_BROOD.png');print(O/'PREVIEW_URCHIN_NEST_BROOD.png')
