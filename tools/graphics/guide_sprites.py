"""Render actual production mesh and UV assets directly onto a 32x32 RGBA grid.
No generated illustrations, phenotype recolours, supersampling or model edits.
Run GuideGeometryExportTest first; point TAREMON_MINECRAFT_CLIENT_JAR at vanilla resources.
"""
from pathlib import Path
import json,os,hashlib,zipfile,sys,re
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from model_mesh import mesh,rotate
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=A/'textures/gui/guide';O.mkdir(parents=True,exist_ok=True)
REPORT=R/'build/reports/guide';REPORT.mkdir(parents=True,exist_ok=True)
rows=json.loads((A/'guide/sprites.json').read_text());procedural=json.loads((R/'modules/taremon-shores/build/reports/guide/procedural.json').read_text())
mc=zipfile.ZipFile(os.environ['TAREMON_MINECRAFT_CLIENT_JAR']);hashes={}
def load(path):
 path=Path(path);hashes[str(path.relative_to(A))]=hashlib.sha256(path.read_bytes()).hexdigest();return Image.open(path).convert('RGBA')
def texture(token):
 if token=='white':return Image.new('RGBA',(1,1),'white')
 if token=='seagrass':token='minecraft:block/seagrass'
 namespace,part=token.split(':',1) if ':' in token else ('minecraft','block/'+token)
 if namespace=='taremon_shores':return load(A/'textures'/(part+'.png'))
 import io
 return Image.open(io.BytesIO(mc.read('assets/'+namespace+'/textures/'+part+'.png'))).convert('RGBA')
names=['north','south','west','east','down','up'];normals=[(0,0,-1),(0,0,1),(-1,0,0),(1,0,0),(0,-1,0),(0,1,0)]
def planes(a,b,uvs):
 x,y,z=np.array(a)/16;X,Y,Z=np.array(b)/16
 corners=[[[X,Y,z],[x,Y,z],[x,y,z],[X,y,z]],[[x,Y,Z],[X,Y,Z],[X,y,Z],[x,y,Z]],[[x,Y,z],[x,Y,Z],[x,y,Z],[x,y,z]],[[X,Y,Z],[X,Y,z],[X,y,z],[X,y,Z]],[[x,y,z],[X,y,z],[X,y,Z],[x,y,Z]],[[x,Y,Z],[X,Y,Z],[X,Y,z],[x,Y,z]]]
 for face,q,n in zip(names,corners,normals):
  if face not in uvs:continue
  q=np.array(q)
  if np.linalg.norm(np.cross(q[1]-q[0],q[2]-q[0]))<1e-10:continue
  u,v,U,V=np.array(uvs[face])/128
  uv=[(u,V),(U,V),(U,v),(u,v)] if face in ['up','down'] else [(u,v),(U,v),(U,V),(u,V)]
  yield q-[.5,0,.5],np.array(uv),np.array(n,float)
def shell(key,baby):
 path=A/'shell_growth'/(key+'.json');d=json.loads(path.read_text());hashes[str(path.relative_to(A))]=hashlib.sha256(path.read_bytes()).hexdigest()
 vox=d['voxels'][:d.get('juvenile_count',d['count'])] if baby else d['voxels'];by={(tuple(v['from']),v['source']) for v in vox if not v.get('pearl') and all(b>a for a,b in zip(v['from'],v['to']))};out=[]
 for v in vox:
  if v.get('pearl'):continue
  fs=dict(v['uv'])
  if all(b>a for a,b in zip(v['from'],v['to'])):
   for f,n in zip(names,normals):
    if (tuple(a+b for a,b in zip(v['from'],n)),v['source']) in by:fs.pop(f,None)
  vf=list(planes(v['from'],v['to'],fs))
  for detail in v.get('details',[]):vf+=list(planes(detail['from'],detail['to'],{detail['face']:detail['uv']}))
  # Match ShellRenderer.bake: individual shell fragments retain their native pivot/rotation.
  mat=rotate(np.radians(v.get('rotation',[0,0,0])))[:3,:3];pivot=np.array(v.get('pivot',[8,0,8]))/16-[.5,0,.5]
  out.extend(((mat@(q-pivot).T).T+pivot,uv,mat@n) for q,uv,n in vf)
 return out
view=np.array([3,2,-5],float);view/=np.linalg.norm(view);right=np.cross(-view,[0,1,0]);right/=np.linalg.norm(right);up=np.cross(right,-view)
light=np.array([-.3,1,-.6]);light/=np.linalg.norm(light)
def render(groups, camera, extent=26, frame=None):
 view=np.array(camera,float);view/=np.linalg.norm(view);right=np.cross(-view,[0,1,0]);right/=np.linalg.norm(right);up=np.cross(right,-view)
 points=np.concatenate([q for faces,_,_ in groups for q,uv,n in faces]);px=points@right;py=points@up;center=np.array([(px.max()+px.min())/2,(py.max()+py.min())/2]);scale=extent/max(np.ptp(px),np.ptp(py),1e-6)
 if frame is not None:center,scale=frame
 hits=[[[] for x in range(32)] for y in range(32)];face_id=0
 for faces,image,tint in groups:
  pixels=np.array(image)/255;th,tw=pixels.shape[:2]
  for q,uv,normal in faces:
   face_id+=1;q=np.asarray(q);uv=np.asarray(uv);scr=np.column_stack([(q@right-center[0])*scale+15.5,15.5-(q@up-center[1])*scale]);depth=q@view;normal=normal/max(1e-9,np.linalg.norm(normal));shade=.72+.28*max(0,normal@light)
   for ids in [(0,1,2),(0,2,3)]:
    a,b,c=scr[list(ids)];cross=np.cross(b-a,c-a)
    if abs(cross)<1e-9:continue
    lo=np.maximum(0,np.floor(np.min([a,b,c],axis=0)).astype(int));hi=np.minimum(31,np.ceil(np.max([a,b,c],axis=0)).astype(int))
    for y in range(lo[1],hi[1]+1):
     for x in range(lo[0],hi[0]+1):
      p=np.array([x+.5,y+.5]);v=np.cross(p-a,c-a)/cross;w=np.cross(b-a,p-a)/cross;weights=np.array([1-v-w,v,w])
      if np.min(weights)<-1e-7:continue
      if any(h[2]==face_id for h in hits[y][x]):continue
      coord=weights@uv[list(ids)];tx=int(np.floor(coord[0]*tw))%tw;ty=int(np.floor(coord[1]*th))%th;color=pixels[ty,tx]*tint
      if color[3]<.03:continue
      color=color.copy();color[:3]*=shade;color[3]=max(.60,color[3]);hits[y][x].append((weights@depth[list(ids)],color,face_id))
 out=np.zeros((32,32,4),np.uint8)
 for y in range(32):
  for x in range(32):
   rgb=np.zeros(3);alpha=0
   for _,color,_ in sorted(hits[y][x],key=lambda h:h[0]):
    a=color[3];rgb=color[:3]*a+rgb*(1-a);alpha=a+alpha*(1-a)
   if alpha>0:out[y,x,:3]=np.clip(rgb/alpha*255,0,255);out[y,x,3]=round(alpha*255)
 return Image.fromarray(out), (center,scale)
def clean(image, collective=False):
 data=np.array(image);mask=data[:,:,3]>0;visited=set();parts=[]
 for y,x in zip(*np.nonzero(mask)):
  if (y,x) in visited:continue
  todo=[(y,x)];visited.add((y,x));part=[]
  while todo:
   yy,xx=todo.pop();part.append((yy,xx))
   for dy in [-1,0,1]:
    for dx in [-1,0,1]:
     n=(yy+dy,xx+dx)
     if 0<=n[0]<32 and 0<=n[1]<32 and mask[n] and n not in visited:visited.add(n);todo.append(n)
  parts.append(part)
 if not collective and parts:
  main=max(parts,key=len)
  for part in parts:
   if len(part)<=2 and min(max(abs(y-Y),abs(x-X)) for y,x in part for Y,X in main)>2:
    for y,x in part:data[y,x]=0
 return Image.fromarray(data)

def fitted(groups,camera,extent,collective):
 image,frame=render(groups,camera,extent);image=clean(image,collective)
 mask=np.array(image)[:,:,3]>0;y,x=np.nonzero(mask)
 if len(x):
  center,scale=frame
  # Reframe occupied texels, not transparent geometry or discarded disconnected specks.
  middle=np.array([(x.min()+x.max()+1)/2,(y.min()+y.max()+1)/2])
  center=center+np.array([middle[0]-15.5,15.5-middle[1]])/scale
  scale*=extent/max(np.ptp(x)+1,np.ptp(y)+1)
  image,_=render(groups,camera,extent,(center,scale));image=clean(image,collective)
 return image

def outline(image):
 data=np.array(image);out=data.copy();mask=data[:,:,3]>0
 for y in range(1,31):
  for x in range(1,31):
   if mask[y,x]:continue
   neighbors=[data[Y,X] for Y,X in [(y-1,x),(y+1,x),(y,x-1),(y,x+1)] if mask[Y,X]]
   if neighbors:
    # Hue-preserving ink is darker than the darkest neighbouring texel.
    rgb=min(neighbors,key=lambda c:sum(int(v) for v in c[:3]))[:3].astype(float)
    out[y,x,:3]=np.clip(rgb*.32+np.array([8,9,14]),0,255);out[y,x,3]=255
 return Image.fromarray(out)

def young_badge(image):
 # Tiny hatching egg: a consistent age cue, never a phenotype-specific icon.
 image=image.copy();d=ImageDraw.Draw(image)
 for y,line in enumerate(["..##..",".#ww#.","#wbbw#","#wwww#",".####."]):
  for x,c in enumerate(line):
   if c!='.':d.point((x+1,y+1),fill={'#':(24,42,55,255),'w':(245,243,206,255),'b':(102,202,201,255)}[c])
 return image

adult_metrics={}
atlas=Image.new('RGBA',(512,512));sheet=Image.new('RGB',(1280,((len(rows)+7)//8)*157),(18,39,47));draw=ImageDraw.Draw(sheet);proof=[]
for row in rows:
 key=row['key'];baby=key.endswith('/young');base=key.replace('/young','');groups=[]
 if key.startswith('boring_sponge'):
  source=(R/'modules/taremon-shores/src/main/java/com/taremon/shores/client/PorousBodyRenderer.java').read_text()
  block=source.split('PIECES = {',1)[1].split('\n  };',1)[0]
  pieces=[list(map(float,v.replace('f','').split(','))) for v in re.findall(r'\{([^{}]+)\}',block)]
  if baby:pieces=[[-.125,0,-.125,.125,.25,.125]]
  corners=[[1,1,0,0,1,0,0,0,0,1,0,0],[0,1,1,1,1,1,1,0,1,0,0,1],[0,1,0,0,1,1,0,0,1,0,0,0],[1,1,1,1,1,0,1,0,0,1,0,1],[0,0,0,1,0,0,1,0,1,0,0,1],[0,1,1,1,1,1,1,1,0,0,1,0]]
  for index,piece in enumerate(pieces):
   for side,corner in enumerate(corners):
    q=np.array([[piece[axis+3] if corner[j*3+axis] else piece[axis] for axis in range(3)] for j in range(4)])
    uv=np.array([[0,1],[1,1],[1,0],[0,0]] if side>=4 else [[0,0],[1,0],[1,1],[0,1]])*.25+[index%4*.25,((index//4+side)%4)*.25]
    shade=1 if side==5 else .65 if side==4 else .85
    groups.append(([(q,uv,np.array(normals[side]))],texture('minecraft:block/sponge'),np.array([shade,shade,shade,1])))
 elif row['model']=='@procedural':
  by={}
  for face in procedural[key]:
   token=face['texture'];argb=face['color']&0xffffffff;tint=np.array([(argb>>16&255)/255,(argb>>8&255)/255,(argb&255)/255,(argb>>24&255)/255]);q=np.array(face['xyz']).reshape(4,3);n=np.cross(q[1]-q[0],q[2]-q[0]);by.setdefault((token,argb),[]).append((q,np.array(face['uv']).reshape(4,2),n))
  for (token,argb),faces in by.items():groups.append((faces,texture(token),np.array([(argb>>16&255)/255,(argb>>8&255)/255,(argb&255)/255,(argb>>24&255)/255])))
 else:
  path=A/'geo'/(row['model']+'.geo.json');hashes[str(path.relative_to(A))]=hashlib.sha256(path.read_bytes()).hexdigest();faces=mesh(row['model']);frame=procedural['@frames'].get(base)
  if frame and not baby:faces=[(q+frame['body'],uv,n) for q,uv,n in faces]
  groups.append((faces,load(A/'textures/entity'/(row['texture']+'.png')),np.ones(4)))
  if row['shell']:
   faces=shell(row['shell'],baby);shellY=frame['shellY'] if frame and not baby else 0
   if base=='hermit_crab' and not baby:
    mat=rotate([np.radians(10),0,0])[:3,:3];faces=[((mat@q.T).T+[0,shellY-1/16,-.5/16],uv,mat@n) for q,uv,n in faces]
   elif base=='razor_limpet' and baby:
    mat=rotate([np.pi/2,0,0])[:3,:3];faces=[((mat@(q+[0,0,-1/16]).T).T+[0,3/16,0],uv,mat@n) for q,uv,n in faces]
   else:faces=[(q+[0,shellY,0],uv,n) for q,uv,n in faces]
   groups.append((faces,load(A/'textures/entity'/(row['shell']+'.png')),np.ones(4)))
 camera=[5,3,-3] if base in ['chonky_shrimp','mantis_shrimp','prawn','crayfish','hagfish','deep_hagfish','blue_whale','forager_fish'] else [3,3,-5] if row['shell'] else [3,2,-5]
 collective=base in ['phytoplankton','reef_symbiont','zooplankton','ulva','fucus','palmaria']
 extent=26 if not baby else 19
 image=fitted(groups,camera,extent,collective)
 if baby:
  # Independent full-frame normalization previously made compact young look larger than adults.
  adult_area=adult_metrics[base]['area']
  while np.count_nonzero(np.array(image)[:,:,3])>adult_area*.72 and extent>9:
   extent-=1;image=fitted(groups,camera,extent,collective)
 else:adult_metrics[base]={'area':int(np.count_nonzero(np.array(image)[:,:,3]))}
 body_area=int(np.count_nonzero(np.array(image)[:,:,3]));image=outline(image)
 if baby:image=young_badge(image)
 name=key.replace('/','_')+'.png';image.save(O/name);i=row['index'];atlas.paste(image,(i%16*32,i//16*32));thumb=image.resize((128,128),Image.Resampling.NEAREST);sx=i%8*160;sy=i//8*157;draw.rectangle((sx+8,sy,sx+151,sy+127),fill=(197,211,205));sheet.paste(thumb,(sx+16,sy),thumb);draw.text((sx+4,sy+131),base.replace('_',' ')[:24],fill=(222,233,225));draw.text((sx+4,sy+143),'young' if baby else '',fill=(158,193,183));proof.append(dict(key=key,faces=sum(len(f) for f,_,_ in groups),sha256=hashlib.sha256((O/name).read_bytes()).hexdigest(),body_pixels=body_area,framing_extent=extent,opaque_pixels=int(np.count_nonzero(np.array(image)[:,:,3]))));print(key,flush=True)
atlas.save(O/'sprites.png');(O/'sprites.png.mcmeta').write_text('{"texture":{"blur":false,"clamp":true}}\n');sheet.save(REPORT/'ALL_SPRITES.png');(REPORT/'sprite-proof.json').write_text(json.dumps(dict(resolution=[32,32],method='Actual production meshes and UV, direct pixel raster; guide alpha floor; fragment pivots; paired age framing; isolated speck cleanup; hue-preserving outline; hatching-egg age badge',sprites=proof,resources=hashes),indent=2))
