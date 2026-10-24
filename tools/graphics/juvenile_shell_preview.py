"""Actual juvenile-prefix shell meshes and larval anatomy, vanilla EGL shader.
No graphical client. Opaque organs are drawn before sorted translucent surfaces.
"""
from pathlib import Path
import json,runpy,math,os,ctypes
import numpy as np
from PIL import Image,ImageFont,ImageDraw
from model_mesh import mesh,render,rotate
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/juveniles';O.mkdir(parents=True,exist_ok=True)
os.environ['TAREMON_ENTITY_SHADER']='rendertype_entity_translucent';S=runpy.run_path(str(R/'tools/graphics/native_entity_gl.py'));font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',18)
names=['north','south','west','east','down','up'];normals=[(0,0,-1),(0,0,1),(-1,0,0),(1,0,0),(0,-1,0),(0,1,0)]
def planes(a,b,uvs):
 x,y,z=np.array(a)/16;X,Y,Z=np.array(b)/16
 corners=[[[X,Y,z],[x,Y,z],[x,y,z],[X,y,z]],[[x,Y,Z],[X,Y,Z],[X,y,Z],[x,y,Z]],[[x,Y,z],[x,Y,Z],[x,y,Z],[x,y,z]],[[X,Y,Z],[X,Y,z],[X,y,z],[X,y,Z]],[[x,y,z],[X,y,z],[X,y,Z],[x,y,Z]],[[x,Y,Z],[X,Y,Z],[X,Y,z],[x,Y,z]]]
 for face,q,n in zip(names,corners,normals):
  if face not in uvs:continue
  q=np.array(q)
  if np.linalg.norm(np.cross(q[1]-q[0],q[2]-q[0]))<1e-10:continue
  u,v,U,V=np.array(uvs[face])/128
  tex=[(u,V),(U,V),(U,v),(u,v)] if face in ['up','down'] else [(u,v),(U,v),(U,V),(u,V)]
  yield q-[.5,0,.5],tex,np.array(n,dtype=float)
def shell(key):
 d=json.loads((A/'shell_growth'/f'{key}.json').read_text());vox=d['voxels'][:d.get('juvenile_count',d['count'])];by={(tuple(v['from']),v['source']) for v in vox if not v.get('pearl') and all(b>a for a,b in zip(v['from'],v['to']))};out=[]
 for v in vox:
  if v.get('pearl'):continue
  fs=dict(v['uv'])
  if all(b>a for a,b in zip(v['from'],v['to'])):
   for f,n in zip(names,normals):
    if (tuple(a+b for a,b in zip(v['from'],n)),v['source']) in by:fs.pop(f,None)
  out+=list(planes(v['from'],v['to'],fs))
  for detail in v.get('details',[]):out+=list(planes(detail['from'],detail['to'],{detail['face']:detail['uv']}))
 return out
rawtexture=S['texture']
def material_texture(unit,im):
 alpha=np.array(im)[:,:,3];transparent=bool(np.any((alpha>0)&(alpha<255)))
 (S['enable'] if transparent else S['disable'])(0x0BE2)
 S['gl']('glDepthMask',None,[S['U']])(1)
 return rawtexture(unit,im)
S['texture']=material_texture
viewdir=np.array([3,2,-5],float);viewdir/=np.linalg.norm(viewdir)
def draw(groups,title,angle=0,span=None):
 mat=rotate([0,math.radians(angle),0])[:3,:3];new=[]
 for faces,im in groups:
  fs=[((mat@q.T).T,uv,mat@n) for q,uv,n in faces]
  if np.any((np.array(im)[:,:,3]>0)&(np.array(im)[:,:,3]<255)):fs.sort(key=lambda face:float(face[0].mean(0)@viewdir))
  new.append((fs,im))
 pts=np.concatenate([q for fs,_ in new for q,_,_ in fs]);return render(new,(pts.max(0)+pts.min(0))/2,span or np.ptp(pts,axis=0).max()*1.2,title,S,font)
def body(key,pose=None):
 md=[];fs=mesh('baby/'+key,pose=pose,metadata=md);im=Image.open(A/'textures/entity/baby'/f'{key}.png').convert('RGBA')
 return [([face for face,meta in zip(fs,md) if meta[0].startswith(('organs_','pupil_'))],im),([face for face,meta in zip(fs,md) if not meta[0].startswith(('organs_','pupil_'))],im)]
# Opaque-only images make material state explicit even though their atlas shares skin.
def separate(groups):
 out=[]
 for i,(fs,im) in enumerate(groups):
  if i==0:
   im=im.copy();a=np.array(im);a[:,:,3]=np.where(a[:,:,3]>0,255,0);im=Image.fromarray(a)
  out.append((fs,im))
 return out
sheet=Image.new('RGB',(1536,1024),(23,41,50))
for row,key in enumerate(['mantis_shrimp','turban_snail']):
 for col,angle in enumerate([0,100,200]):
  groups=separate(body(key))
  if key=='turban_snail':groups.append((shell('baby_turban_snail_shell'),Image.open(A/'textures/entity/baby_turban_snail_shell.png').convert('RGBA')))
  sheet.paste(draw(groups,key.replace('_',' ')+' / '+str(angle)+' degrees',angle),(col*512,row*512))
sheet.save(O/'LARVAL_BABIES.png')
keys=['baby_clam_shell','baby_mussel_shell','baby_oyster_shell','baby_razor_limpet_shell','baby_sea_urchin','baby_murex_shell','baby_mollusk_shell','baby_turban_snail_shell']
sheet=Image.new('RGB',(1536,3*512),(23,41,50));report=[]
for i,key in enumerate(keys):
 geom=shell(key);im=Image.open(A/'textures/entity'/f'{key}.png').convert('RGBA');sheet.paste(draw([(geom,im)],('murex / round shell (E)' if key=='baby_mollusk_shell' else key.removeprefix('baby_').replace('_',' ')),35 if i%2 else 0),(i%3*512,i//3*512));d=json.loads((A/'shell_growth'/f'{key}.json').read_text());report.append({'shell':key,'preview_fragments':d.get('juvenile_count',d['count']),'native_quads':len(geom)})
sheet.save(O/'BABY_SHELLS.png');(O/'larval-preview.json').write_text(json.dumps({'graphical_client_launched':False,'shells':report,'larval_views':6},indent=2));print('PASS: actual larvae and eight juvenile shell prefixes rendered')
