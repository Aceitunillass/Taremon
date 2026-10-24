"""Static review of production colony geometry in a mixed quarter-site seabed; no Minecraft screenshot."""
from pathlib import Path
import os,sys,json,ctypes,subprocess,tempfile,hashlib
import numpy as np
from PIL import Image,ImageDraw,ImageFont
R=Path(__file__).resolve().parents[2];sys.path.insert(0,str(R/'tools/graphics'))
ns={'__file__':str(R/'tools/graphics/guide_sprites.py')};exec((R/'tools/graphics/guide_sprites.py').read_text().split('adult_metrics={}',1)[0],ns)
S=768;src=(R/'tools/graphics/sprite_raster.cpp').read_text().replace('1024',str(S*S)).replace('y*32+x',f'y*{S}+x').replace('std::min(31,',f'std::min({S-1},').replace('15.5',str((S-1)/2))
tmp=Path(tempfile.gettempdir());cpp=tmp/'taremon-seabed076.cpp';so=tmp/'taremon-seabed076.so';cpp.write_text(src);subprocess.run(['g++','-O2','-shared','-fPIC','-std=c++17',str(cpp),'-o',str(so)],check=True)
lib=ctypes.CDLL(str(so));P=ctypes.c_void_p;lib.raster_create.restype=P;lib.raster_add.argtypes=[P,ctypes.c_int,P,P,P,P,ctypes.c_int,ctypes.c_int,P,P,P,P,P,ctypes.c_double];lib.raster_finish.argtypes=[P,P,P]
def ptr(a):return a.ctypes.data_as(P)
data=ns['procedural'];morphs=['ulva','fucus','palmaria','codium','dictyota','corallina','cladophora'];by={}
for x in range(3):
 for z in range(3):
  for site in range(16):
   h=int.from_bytes(hashlib.sha256(f'{x},{z},{site}'.encode()).digest()[:4],'little');m=morphs[h%7];v=h//7%26
   faces=data[m+'#'+str(v)+'@'+str(site)]
   for f in faces:
    c=f['color']&0xffffffff;q=np.array(f['xyz']).reshape(4,3)+[x,0,z];uv=np.array(f['uv']).reshape(4,2);n=np.cross(q[1]-q[0],q[2]-q[0]);by.setdefault((f['texture'],c),[]).append((q,uv,n))
  q=np.array([[x-.5,0,z-.5],[x+.5,0,z-.5],[x+.5,0,z+.5],[x-.5,0,z+.5]])
  by.setdefault(('minecraft:block/stone',0xffffffff),[]).append((q,np.array([[0,0],[1,0],[1,1],[0,1]]),np.array([0,1,0])))
groups=[(f,ns['texture'](t),np.array([(c>>16&255)/255,(c>>8&255)/255,(c&255)/255,(c>>24&255)/255])) for (t,c),f in by.items()]
view=np.array([3.,4.,-5.]);view/=np.linalg.norm(view);right=np.cross(-view,[0,1,0]);right/=np.linalg.norm(right);up=np.cross(right,-view)
points=np.concatenate([q for faces,_,_ in groups for q,u,n in faces]);px=points@right;py=points@up;center=np.array([(px.max()+px.min())/2,(py.max()+py.min())/2]);scale=(S-60)/max(np.ptp(px),np.ptp(py));ctx=lib.raster_create()
for faces,image,tint in groups:
 q=np.ascontiguousarray([f[0] for f in faces],dtype='float64');uv=np.ascontiguousarray([f[1] for f in faces],dtype='float64');norm=np.ascontiguousarray([f[2] for f in faces],dtype='float64');pixels=np.ascontiguousarray(np.array(image)/255,dtype='float64');tint=np.ascontiguousarray(tint,dtype='float64');h,w=pixels.shape[:2]
 lib.raster_add(ctx,len(faces),ptr(q),ptr(uv),ptr(norm),ptr(pixels),h,w,ptr(tint),ptr(view),ptr(right),ptr(up),ptr(center),scale)
out=np.zeros((S,S,4),np.uint8);front=np.zeros((S,S));lib.raster_finish(ctx,ptr(out),ptr(front))
canvas=Image.new('RGB',(S,S+80),'#182a31');im=Image.fromarray(out);canvas.paste(im,(0,65),im);d=ImageDraw.Draw(canvas);font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',15)
d.text((22,15),'TAREMON SHORES 0.7.6 | Mixed seabed',font=font,fill='#e0eadc');d.text((22,39),'Production quads + UV | 3 x 3 blocks | static asset review, no in-game fog',font=font,fill='#a8c1b8')
p=R/'docs/validation/0.7.6/seabed-mosaic.png';p.parent.mkdir(parents=True,exist_ok=True);canvas.save(p);print('Saved production-mesh seabed preview',len(groups),'materials')
