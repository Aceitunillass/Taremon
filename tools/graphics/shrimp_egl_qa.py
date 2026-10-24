"""Vanilla 1.21.1 entity cutout shader, real final rig/UV/keyframes, software EGL.
Checks both sides of all planar parts and reverses draw order to expose depth ties.
No Minecraft client, no timings, no FPS or benchmark claims.
"""
from pathlib import Path
import os,json,math
import numpy as np
from PIL import Image,ImageDraw
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/shrimp/previews';O.mkdir(parents=True,exist_ok=True)
import ast,runpy
from PIL import ImageFont
glstate=runpy.run_path(str(Path(__file__).with_name('native_entity_gl.py')))
ns={'np':np,'math':math,'json':json,'A':A,'O':O,'Image':Image,'ImageDraw':ImageDraw,'ns':glstate,'font':ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',15)}
source=(R/'tools/graphics/model_mesh.py').read_text()
for node in ast.parse(source).body:
 if isinstance(node,ast.FunctionDef) and node.name in ['trans','rotate','sample','mesh','render']:
  code=ast.get_source_segment(source,node).replace('mats={};faces=[];',"mats={};faces=[];globals()['face_meta']=[];").replace('faces.append((q,',"globals()['face_meta'].append((name,n,all(v>0 for v in cube['size'])));faces.append((q,")
  exec(compile(code,'native-entity-function','exec'),ns)
def pixel_faces(faces,center,span,pixel):
 eye=center+np.array([3,2,-5]);forward=center-eye;forward/=np.linalg.norm(forward);right=np.cross(forward,[0,1,0]);right/=np.linalg.norm(right);up=np.cross(right,forward);hits=[];px=np.array([pixel[1]+.5,pixel[0]+.5]);h=span/2
 for index,(q,uv,n) in enumerate(faces):
  screen=np.column_stack([256+256*((q-center)@right)/h,256-256*((q-center)@up)/h]);z=(q-eye)@forward
  for ids in [[0,1,2],[0,2,3]]:
   v=screen[ids];t=z[ids];matrix=np.column_stack([v[0]-v[2],v[1]-v[2]])
   if abs(np.linalg.det(matrix))<1e-10:continue
   a,b=np.linalg.solve(matrix,px-v[2]);c=1-a-b
   if min(a,b,c)<-.002:continue
   distance=min(float(np.linalg.norm(px-(screen[k]+np.clip(np.dot(px-screen[k],screen[(k+1)%4]-screen[k])/max(1e-15,np.dot(screen[(k+1)%4]-screen[k],screen[(k+1)%4]-screen[k])),0,1)*(screen[(k+1)%4]-screen[k])))) for k in range(4))
   hits.append((float(a*t[0]+b*t[1]+c*t[2]),index,distance));break
 if not hits:return []
 near=min(z for z,i,e in hits);return [(ns['face_meta'][i],z-near,faces[i][2].tolist(),e) for z,i,e in hits if z-near<1e-4]
keys=['chonky_shrimp','mantis_shrimp','prawn','crayfish'];rows=[];edgePixels=[];total=0;sheet=Image.new('RGB',(1536,8*404),(23,41,50));d=ImageDraw.Draw(sheet)
babyPoses=json.loads((R/'modules/taremon-shores/build/validation/d23-wip10-baby-poses.json').read_text())
for row,(key,baby) in enumerate((k,b) for k in keys for b in [False,True]):
 model=('baby/' if baby else '')+key;texture=Image.open(A/'textures/entity'/f'{model}.png').convert('RGBA');frames=[]
 for col,angle in enumerate([0,90,180,270]):
  rot=ns['rotate']([0,math.radians(angle),0])[:3,:3]
  poses=[(state,step) for state in ['EXPLORE','FLEE','FORAGE','REST','FILTERING'] for step in range(0,20,5)] if baby else [('walk',step) for step in range(8)]
  for state,step in poses:
   pose=babyPoses[key.upper()][state][step] if baby else None
   faces=ns['mesh'](model,pose) if baby else ns['mesh'](model,clip=state,time=step*.8/8)
   faces=[((rot@q.T).T,u,rot@n) for q,u,n in faces]
   points=np.concatenate([q for q,u,n in faces]);center=(points.min(0)+points.max(0))/2;span=max(np.ptp(points,axis=0))*1.22
   im=ns['render']([(faces,texture)],center,span,'',glstate,ns['font']);rev=ns['render']([(list(reversed(faces)),texture)],center,span,'',glstate,ns['font']);a=np.array(im);b=np.array(rev);changed=np.any(a!=b,axis=2);count=int(changed.sum());total+=1
   if count:
    hits=[pixel_faces(faces,center,span,p) for p in np.argwhere(changed)]
    # Quantized rasterization can choose either face of a solid cuboid edge.
    # Accept at most two pixels, each with ray evidence within .1 screen
    # pixels of a solid edge, or at the intersection of non-parallel surfaces.
    # Coincident ribbon faces alone cannot qualify: their normals are parallel.
    edge=count<=2 and all(any(face[0][2] and face[3]<.1 for face in h) or any(abs(np.dot(x[2],y[2]))<1-1e-6 for i,x in enumerate(h) for y in h[:i]) for h in hits)
    record={'model':model,'angle':angle,'state':state,'frame':step,'different_pixels':count,'surfaces':hits}
    (edgePixels if edge else rows).append(record)
    if not edge:im.save(O/f'{key}-{baby}-{angle}-{state}-{step}-depth-tie.png');rev.save(O/f'{key}-{baby}-{angle}-{state}-{step}-reverse.png')
   if state==('EXPLORE' if baby else 'walk') and step==0:sheet.paste(im.resize((384,384)),(col*384,row*404));d.text((col*384+8,row*404+386),model+' / '+str(angle),fill='white')
   if col==0 and state==('EXPLORE' if baby else 'walk'):frames.append(im)
 frames[0].save(O/f'{key}_{"baby" if baby else "adult"}_walk.gif',save_all=True,append_images=frames[1:],duration=150,loop=0)
sheet.save(O/'SHRIMP_EGL_ALL_SIDES.png')
result={'shader':'Minecraft 1.21.1 rendertype_entity_cutout_no_cull','comparisons':total,'coplanar_depth_conflicts':rows,'quantized_edge_or_intersection_pixels':edgePixels,'graphical_minecraft_launched':False};(R/'build/reports/graphics/shrimp/egl-result.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
assert not rows,'Visible depth conflicts outside proven non-coplanar edges'
