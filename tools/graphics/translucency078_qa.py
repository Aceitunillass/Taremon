"""EGL regression using Minecraft's actual entity translucent shader, no synthetic screenshots.
Opaque obstacle -> rear skin -> front skin -> later water. Reverse collection order is identical.
"""
import os
os.environ['TAREMON_ENTITY_SHADER']='rendertype_entity_translucent'
from native_entity_gl import *
from pathlib import Path
import json
out=PROJECT/'build/reports/graphics/translucency078';out.mkdir(parents=True,exist_ok=True)
def quad(z,color,alpha,depth):
 a=np.zeros(6,dtype=DT)
 a['pos']=[[-.8,-.8,z],[.8,-.8,z],[.8,.8,z],[-.8,-.8,z],[.8,.8,z],[-.8,.8,z]]
 a['color']=[255,255,255,255];a['uv']=[[0,0],[1,0],[1,1],[0,0],[1,1],[0,1]];a['light']=[240,240];a['normal']=[0,0,127]
 texture(0,Image.new('RGBA',(1,1),(*color,alpha)));upload(a);gl('glDepthMask',None,[U])(depth);enable(0x0BE2) if alpha<255 else disable(0x0BE2);draw(4,0,6)
def snapshot():
 b=np.empty((512,512,4),np.uint8);finish();read(0,0,512,512,0x1908,0x1401,b.ctypes.data);return b

def run(order,write=True,water=True):
 gl('glDepthMask',None,[U])(1);clearcolor(.05,.1,.2,1);clear(0x4000|0x100)
 quad(.5,(180,25,25),255,True) # opaque anemone behind skin
 for z,color,alpha in sorted(order,key=lambda q:q[0],reverse=True):quad(z,color,alpha,write)
 if water:quad(.3,(15,70,190),180,True) # water is behind foreground skins, in front of obstacle
 return snapshot()
order=[(-.4,(80,220,180),150),(.0,(180,120,220),110)]
a=run(order);b=run(list(reversed(order)));assert np.array_equal(a,b)
without=run(order,water=False);assert np.array_equal(a,without),'Later water overwrote foreground fauna'
broken=run(order,write=False);assert not np.array_equal(broken,a),'Regression scenario must detect color-only depth failure'
# Opaque anatomy written before skin remains visible through the skin itself.
gl('glDepthMask',None,[U])(1);clear(0x4000|0x100);quad(.1,(235,90,60),255,True);quad(-.4,(80,220,180),125,True);anatomy=snapshot();assert anatomy[256,256,0]>35
for name,pixels in [('correct',a),('color_only_regression',broken),('anatomy',anatomy)]:Image.fromarray(pixels[::-1]).save(out/(name+'.png'))
report={'shader':shader,'renderer':getstring(0x1F01).decode(),'submission_order_independent':True,'later_water_cannot_overwrite_front_skin':True,'opaque_anatomy_retained':True,'regression_detected':True,'limitations':'Depth-sorted translucent surfaces cannot exactly resolve every intersecting translucent volume; no order-independent transparency claim.'};(out/'proof.json').write_text(json.dumps(report,indent=2)+'\n');print(json.dumps(report))
