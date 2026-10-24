"""Optional offline C++ acceleration of the exact 32px triangle rasterizer.
Requires a local C++17 compiler; no dependency enters a production JAR.
"""
from pathlib import Path
import ctypes,subprocess,tempfile,hashlib
import numpy as np
from PIL import Image
src=Path(__file__).with_name('sprite_raster.cpp');digest=hashlib.sha256(src.read_bytes()).hexdigest()[:16];libpath=Path(tempfile.gettempdir())/('taremon-sprite-'+digest+'.so')
if not libpath.exists():
 tmp=libpath.with_suffix('.tmp.'+str(__import__('os').getpid()));subprocess.run(['g++','-O2','-shared','-fPIC','-std=c++17',str(src),'-o',str(tmp)],check=True);tmp.replace(libpath)
lib=ctypes.CDLL(str(libpath));P=ctypes.c_void_p
lib.raster_create.restype=P;lib.raster_add.argtypes=[P,ctypes.c_int,P,P,P,P,ctypes.c_int,ctypes.c_int,P,P,P,P,P,ctypes.c_double];lib.raster_finish.argtypes=[P,P,P]
def ptr(a):return a.ctypes.data_as(P)
def render(groups,camera,extent=26,frame=None,eyes=()):
 view=np.array(camera,float);view/=np.linalg.norm(view);right=np.cross(-view,[0,1,0]);right/=np.linalg.norm(right);up=np.cross(right,-view)
 points=np.concatenate([q for faces,_,_ in groups for q,uv,n in faces]);px=points@right;py=points@up;center=np.array([(px.max()+px.min())/2,(py.max()+py.min())/2]);scale=extent/max(np.ptp(px),np.ptp(py),1e-6)
 if frame is not None:center,scale=frame
 ctx=lib.raster_create()
 for faces,image,tint in groups:
  if not faces:continue
  q=np.ascontiguousarray([f[0] for f in faces],dtype='float64');uv=np.ascontiguousarray([f[1] for f in faces],dtype='float64');norm=np.ascontiguousarray([f[2] for f in faces],dtype='float64');pixels=np.ascontiguousarray(np.array(image)/255,dtype='float64');tint=np.ascontiguousarray(tint,dtype='float64');h,w=pixels.shape[:2]
  lib.raster_add(ctx,len(faces),ptr(q),ptr(uv),ptr(norm),ptr(pixels),h,w,ptr(tint),ptr(view),ptr(right),ptr(up),ptr(center),scale)
 out=np.zeros((32,32,4),np.uint8);front=np.zeros((32,32));lib.raster_finish(ctx,ptr(out),ptr(front))
 for point,color in eyes:
  sx=int(round((point@right-center[0])*scale+15));sy=int(round(15-(point@up-center[1])*scale))
  if not (1<=sx<31 and 1<=sy<31):continue
  # Snap a subpixel planar pupil to its nearest occupied body texel. This
  # preserves a native feature without creating disconnected dark specks.
  if out[sy,sx,3]==0:
   neighbours=[(abs(dx)+abs(dy),sy+dy,sx+dx) for dy in range(-2,3) for dx in range(-2,3) if abs(dx)+abs(dy)<=2 and 0<=sy+dy<32 and 0<=sx+dx<32 and out[sy+dy,sx+dx,3]>0]
   if not neighbours:continue
   _,sy,sx=min(neighbours)
  if point@view>=front[sy,sx]-1/scale:out[sy,sx,:3]=color;out[sy,sx,3]=255
 return Image.fromarray(out),(center,scale)
