"""Render actual living/corpse/remains assets with the vanilla shader; prove
quantized edge ties geometrically. Never starts the Minecraft client."""
from pathlib import Path
import sys,ast,runpy,json,math
import numpy as np
from PIL import Image,ImageFont,ImageDraw
r=Path(__file__).resolve().parents[2];A=r/'modules/taremon-shores/src/main/resources/assets/taremon_shores';sys.path.insert(0,str(r/'tools/graphics'));S=runpy.run_path(str(r/'tools/graphics/native_entity_gl.py'))
ns={'np':np,'math':math,'json':json,'A':A,'Image':Image,'ImageDraw':ImageDraw,'ns':S,'font':ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',14)}
src=(r/'tools/graphics/model_mesh.py').read_text()
for n in ast.parse(src).body:
 if isinstance(n,ast.FunctionDef) and n.name in ['trans','rotate','sample','mesh','render']:
  c=ast.get_source_segment(src,n).replace('mats={};faces=[];',"mats={};faces=[];globals()['face_meta']=[];").replace('faces.append((q,',"globals()['face_meta'].append((name,n,all(v>0 for v in cube['size'])));faces.append((q,")
  exec(compile(c,'mesh','exec'),ns)
src=(r/'tools/graphics/shrimp_egl_qa.py').read_text()
for n in ast.parse(src).body:
 if isinstance(n,ast.FunctionDef) and n.name=='pixel_faces':exec(compile(ast.get_source_segment(src,n),'rays','exec'),ns)

O=r/'build/reports/graphics/carcass-anatomy';O.mkdir(parents=True,exist_ok=True)
entries=[('gull','gull'),('blue_whale_p0','blue_whale'),('forager_fish_p0','forager_fish'),('hagfish_p0','hagfish'),('deep_hagfish_p0','deep_hagfish'),('prawn','prawn'),('crayfish','crayfish'),('deep_sea_cucumber','deep_sea_cucumber')]
sheet=Image.new('RGB',(1152,len(entries)*404),(23,41,50));draw=ImageDraw.Draw(sheet);records=[]
for row,(key,remains) in enumerate(entries):
 for col,(model,texture) in enumerate([(key,key),('carcass/'+key,'carcass/'+key),('remains/'+remains,'remains/'+remains)]):
  m=ns['rotate']([0,math.radians(30),0])[:3,:3];faces=[((m@q.T).T,uv,m@n) for q,uv,n in ns['mesh'](model)]
  S['face_meta']=ns['face_meta'];pts=np.concatenate([q for q,_,_ in faces]);center=(pts.min(0)+pts.max(0))/2;span=np.ptp(pts,axis=0).max()*1.2
  tex=Image.open(A/'textures/entity'/f'{texture}.png').convert('RGBA');im=ns['render']([(faces,tex)],center,span,'',S,ns['font']);rev=ns['render']([(list(reversed(faces)),tex)],center,span,'',S,ns['font']);changed=np.any(np.array(im)!=np.array(rev),axis=2)
  evidence=[]
  for pixel in np.argwhere(changed):
   hits=ns['pixel_faces'](faces,center,span,pixel)
   proven=any(h[0][2] and h[3]<.1 for h in hits) or any(abs(np.dot(x[2],y[2]))<1-1e-6 for i,x in enumerate(hits) for y in hits[:i])
   assert proven,(model,pixel.tolist(),'Unproven depth-order conflict',hits)
   evidence.append({'pixel':pixel.tolist(),'solid_edge_or_nonparallel_intersection':True,'surfaces':hits})
  records.append({'model':model,'draw_order_pixels':int(changed.sum()),'boundary_evidence':evidence})
  im.save(O/(model.replace('/','_')+'.png'));sheet.paste(im.resize((384,384)),(col*384,row*404));draw.text((col*384+6,row*404+386),model,fill='white',font=ns['font'])
sheet.save(O/'ANATOMIA_Y_RESTOS.png');result={'views':len(records),'graphical_minecraft_launched':False,'comparisons':records};(O/'result.json').write_text(json.dumps(result,indent=2));print(json.dumps(result))
