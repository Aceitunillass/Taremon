"""Native articulated model QA; samples JSON clips and a full tail yaw sweep.
No Minecraft client. Uses actual cube/bone transforms and texture alpha coverage.
"""
from pathlib import Path
import json,ast,math,itertools
import numpy as np
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
ns={'np':np,'math':math,'json':json,'A':A}
src=(R/'tools/graphics/model_mesh.py').read_text()
for node in ast.parse(src).body:
 if isinstance(node,ast.FunctionDef) and node.name in ['trans','rotate','sample','mesh']:exec(compile(ast.get_source_segment(src,node).replace('mats={};faces=[];',"mats={};faces=[];globals()['face_meta']=[];").replace('faces.append((q,',"globals()['face_meta'].append((name,cube['origin'],cube['size'],n));faces.append((q,").replace('return faces',"globals()['bone_mats']=mats;return faces"),'production-mesh','exec'),ns)
def cross2(a,b):return a[0]*b[1]-a[1]*b[0]
def polyarea(p):return abs(sum(cross2(p[(i+1)%len(p)]-p[0],p[i]-p[0]) for i in range(1,len(p)-1)))/2 if len(p)>2 else 0
def intersection(a,b):
 p=list(a);orientation=np.sign(sum(cross2(b[(i+1)%len(b)]-b[i],b[(i+2)%len(b)]-b[(i+1)%len(b)]) for i in range(len(b))))
 for i in range(len(b)):
  v=b[i];edge=b[(i+1)%len(b)]-v;out=[]
  if not p:break
  for k,q in enumerate(p):
   r=p[(k+1)%len(p)];dq=orientation*cross2(edge,q-v);dr=orientation*cross2(edge,r-v)
   if dq>=-1e-10:out.append(q)
   if (dq>1e-10 and dr< -1e-10) or (dq< -1e-10 and dr>1e-10):out.append(q+(r-q)*dq/(dq-dr))
  p=out
 return polyarea(p)
issues=[];samples=0;faces=0
for key in ['chonky_shrimp','mantis_shrimp','prawn','crayfish']:
 for prefix in ['', 'baby/']:
  name=prefix+key;g=json.loads((A/'geo'/f'{name}.geo.json').read_text())['minecraft:geometry'][0];tex=Image.open(A/'textures/entity'/f'{name}.png').convert('RGBA');closed=Image.open(A/'textures/entity'/f'{name}_closed.png').convert('RGBA');assert tex.size==closed.size
  for bone in g['bones']:
   for c in bone.get('cubes',[]):
    assert all(x>=0 and int(x)==x for x in c['size']),(name,bone['name'],'subpixel',c)
    if 0 in c['size']:
     zero=c['size'].index(0);expected={0:{'west'},1:{'up'},2:{'north'}}[zero]
     assert c['size'].count(0)==1 and set(c['uv'])==expected,(name,bone['name'],'exactly one no-cull quad per sheet; opposite-facing duplicates also z-fight')
    else:
     assert min(c['size'])>=1 and set(c['uv'])=={'north','south','west','east','up','down'},(name,bone['name'],'uncapped')
    for face,uv in c['uv'].items():
     u,v=uv['uv'];w,h=uv['uv_size'];alpha=tex.crop((u,v,u+w,v+h)).getchannel('A');assert alpha.getextrema()[0]>0,(name,bone['name'],face,'hole in atlas');assert closed.crop((u,v,u+w,v+h)).getchannel('A').getextrema()[0]>0;faces+=1
  # Each appendage begins on its own pivot, which stays fixed in the parent
  # transform. Catch a floating ribbon even when its hierarchy looks correct.
  for bone in g['bones']:
   if not bone.get('cubes') or not any(token in bone['name'] for token in ['leg','antenna','mouth_arm','feeler','claw','swimmeret']):continue
   p=np.array(bone['pivot'],float);covered=False
   for c in bone['cubes']:
    cp=np.array(c.get('pivot',[0,0,0]),float);angles=np.radians(c.get('rotation',[0,0,0]));inv=ns['rotate'](angles)[:3,:3].T;point=cp+inv@(p-cp);lo=np.array(c['origin']);hi=lo+np.array(c['size'])
    covered |= bool(np.all(point>=lo-1e-8) and np.all(point<=hi+1e-8))
   assert covered,(name,bone['name'],'appendage floats away from its animation pivot')
  # Adult compatible clips and synthetic yaw expose the exact old failure.
  animation=json.loads((A/'animations'/f'{key}.animation.json').read_text())['animations'];poses=[(None,None,0)]
  if not prefix:
   poses += [(None,clip,t*data['animation_length']/12) for clip,data in animation.items() for t in range(13)]
   poses += [({'abdomen_1':{'y':math.radians(a)},'abdomen_2':{'y':math.radians(a*.7)},'abdomen_3':{'y':math.radians(a*.5)}},None,0) for a in range(-40,41,2)]
  if prefix:
   babyPoses=json.loads((R/'modules/taremon-shores/build/validation/d23-wip10-baby-poses.json').read_text())[key.upper()]
   poses += [(p,None,0) for frames in babyPoses.values() for p in frames]
  for pose,clip,t in poses:
   mesh=ns['mesh'](name,pose,clip,t,animation_key=key);samples+=1
   matrices=ns['bone_mats'];by={b['name']:b for b in g['bones']}
   for bone in g['bones']:
    if '_leg_' not in bone['name'] or not bone['name'].endswith('_lower'):continue
    parent=by[bone['parent']];pv=np.array(bone['pivot'],float)/16;pv[0]*=-1;point=np.r_[pv,1]
    assert np.linalg.norm(matrices[bone['name']]@point-matrices[parent['name']]@point)<1e-9,(name,clip,t,bone['name'],'detached joint')
    c=parent['cubes'][0];assert abs(bone['pivot'][1]-c['origin'][1])<1e-9

   for bone in g['bones']:
    if not bone['name'].endswith('_antenna_tip'):continue
    base=by[bone['parent']];c=base['cubes'][0];pv=np.array(bone['pivot'],float)/16;pv[0]*=-1;point=np.r_[pv,1]
    assert np.linalg.norm(matrices[bone['name']]@point-matrices[base['name']]@point)<1e-9
    assert bone['pivot'][2]==c['origin'][2],(name,'antenna tip detached from root endpoint')
   # Sheets are separately checked above for *both* face directions. Closed
   # volumes retain their opposite-facing internal joint caps; compare exterior
   # same-facing polygons here as well, over every articulated pose.
   quads=np.array([f[0] for f in mesh]);normals=np.array([f[2] for f in mesh]);same=normals@normals.T>1-1e-8
   for i,(q,uv,n) in enumerate(mesh):
    candidate=np.flatnonzero(same[i,:i])
    if not len(candidate):continue
    planar=np.max(np.abs((quads[candidate]-q[0])@n),axis=1)<1e-7
    axis=int(np.argmax(abs(n)));a=np.delete(q,axis,axis=1)
    for j in candidate[planar]:
     b=np.delete(quads[j],axis,axis=1)
     if np.any(a.max(0)<=b.min(0)+1e-8) or np.any(b.max(0)<=a.min(0)+1e-8):continue
     area=intersection(a,b)
     if area>1e-7:issues.append((name,clip,t,i,int(j),float(area),ns['face_meta'][i],ns['face_meta'][j]))

print(json.dumps({'samples':samples,'mapped_faces':faces,'coplanar_issues':issues[:60],'issue_pairs':list({str((v[0],v[-2],v[-1])) for v in issues})},indent=2))
assert not issues,'Exposed same-facing coplanar shrimp faces'
