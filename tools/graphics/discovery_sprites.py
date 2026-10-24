"""Offline 32px guide portraits from production meshes and phenotype resources.
No runtime rasterization. The phenotype atlas is used only by Discoveries.
"""
from pathlib import Path
import os,sys,json,re,hashlib,math,concurrent.futures
import numpy as np
from PIL import Image,ImageDraw
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=A/'textures/gui/guide';REPORT=R/'build/reports/guide'
sys.path.insert(0,str(R/'tools/graphics'))
NS={'__file__':str(R/'tools/graphics/guide_sprites.py')}
prefix=(R/'tools/graphics/guide_sprites.py').read_text().split('adult_metrics={}',1)[0]
prefix=prefix.replace(" return Image.fromarray(out), (center,scale)",""" # Preserve native dark pupil features that fall below one raster pixel.
 for point,color in globals().get('PORTRAIT_EYES',[]):
  sx=int(round((point@right-center[0])*scale+15));sy=int(round(15-(point@up-center[1])*scale))
  if 1<=sx<31 and 1<=sy<31 and out[sy,sx,3]>0:
   front=max((h[0] for h in hits[sy][sx]),default=-1e9)
   if point@view>=front-1/scale:out[sy,sx,:3]=color;out[sy,sx,3]=255
 return Image.fromarray(out), (center,scale)""")
exec(prefix,NS)
from fast_sprite_raster import render as native_render
REFERENCE_RENDER=NS['render']
NS['render']=lambda groups,camera,extent=26,frame=None:native_render(groups,camera,extent,frame,NS.get('PORTRAIT_EYES',()))
ROWS=NS['rows'];PROOF=json.loads((REPORT/'sprite-proof.json').read_text());BEFORE={e['key']:e for e in PROOF['sprites']}
SELECTED={'chonky_shrimp','sea_slug','seahorse','murex','stingray','stingray/young','mantis_shrimp/young'}
PELAGIC={'forager_fish','hagfish','zooid_copepod','zooid_ostracod','zooid_krill','zooid_sea_butterfly','blue_whale','stingray','deep_hagfish'}
MUREX=['murex_shell','banded_dye_murex','spiny_dye_murex','dog_winkle_shell','mollusk_shell']
def exists(kind,token):return (A/kind/(token+('.geo.json' if kind=='geo' else '.png'))).is_file()
def resolve(row,v):
 key=row['key'];base=key.replace('/young','');baby=key.endswith('/young');model=row['model'];tex=row['texture'];shell=row['shell']
 if base=='seahorse' and not baby:model='seahorse_form_'+str(v//6%4);tex=f'seahorse_p{v%6}_s{v//6%4}'
 elif base=='hermit_crab' and not baby:model=f'hermit_crab_body_p{v}';tex=model
 elif base=='sea_slug' and not baby:tex=f'sea_slug_body_p{v%6}_s{v//6%4}'
 elif base in PELAGIC or base in {'shore_crab','reef_echinoderm'}:
  candidate=re.sub(r'_p0$',f'_p{v}',model)
  if exists('geo',candidate):model=candidate
  candidate=re.sub(r'_p0$',f'_p{v}',tex)
  if exists('textures/entity',candidate):tex=candidate
 elif base=='anemone' and not baby:tex=f'cnidarian_anemone_medium_p{v%6}_s{v//6%4}'
 elif base=='jellyfish' and not baby:model=f'cnidarian_jellyfish_v{v}';tex=model
 elif base=='barnacle_colony' and not baby:tex=f'barnacle_colony_p{v}'
 if not baby and base in {'clam','mussel','oyster','urchin','razor_limpet'} and v:
  candidate=shell+f'_p{v%4}'
  if (A/'shell_growth'/(candidate+'.json')).exists():shell=candidate
 if base=='murex' and not baby:shell=MUREX[v%5]
 return model,tex,shell

def groups_for(row,v):
 key=row['key'];base=key.replace('/young','');baby=key.endswith('/young');model,tex,shell=resolve(row,v);groups=[];NS['PORTRAIT_EYES']=[]
 if model=='@procedural':
  token=key+'#'+str(v)
  faces=NS['procedural'].get(token,NS['procedural'].get(key))
  if faces is None:raise ValueError('Missing production export '+token)
  by={}
  for f in faces:
   color=f['color']&0xffffffff;q=np.array(f['xyz']).reshape(4,3);normal=np.cross(q[1]-q[0],q[2]-q[0]);by.setdefault((f['texture'],color),[]).append((q,np.array(f['uv']).reshape(4,2),normal))
  for (token,c),faces in by.items():groups.append((faces,NS['texture'](token),np.array([(c>>16&255)/255,(c>>8&255)/255,(c&255)/255,(c>>24&255)/255])))
 else:
  meta=[];faces=NS['mesh'](model,metadata=meta);frame=NS['procedural']['@frames'].get(base)
  if frame and not baby:faces=[(q+frame['body'],uv,n) for q,uv,n in faces]
  if base=='murex' and not baby:faces=[(q+[0,0,-2/16],uv,n) for q,uv,n in faces]
  image=NS['load'](A/'textures/entity'/(tex+'.png'))
  NS['PORTRAIT_EYES']=[]
  if base in {'murex','seahorse','chonky_shrimp','sea_slug'}:
   pixels=np.array(image);h,w=pixels.shape[:2];candidates={}
   for (q,uv,n),m in zip(faces,meta):
    if 'eye' not in m[0]:continue
    coords=np.asarray(uv).mean(axis=0);color=pixels[int(coords[1]*h)%h,int(coords[0]*w)%w]
    if max(color[:3])>95 or color[3]<100:continue
    # Separate the two pupils even when they share a bone.
    point=np.asarray(q).mean(axis=0);side=round(float(point[0])*16)
    candidates.setdefault((m[0],side),[]).append((point,color[:3]))
   camera=np.array(camera_for(row),float)
   for parts in candidates.values():NS['PORTRAIT_EYES'].append(max(parts,key=lambda p:p[0]@camera))
  groups.append((faces,image,np.ones(4)))
  if shell:
   faces=NS['shell'](shell,baby);sy=frame['shellY'] if frame and not baby else 0
   if base=='hermit_crab' and not baby:
    mat=NS['rotate']([np.radians(10),0,0])[:3,:3];faces=[((mat@q.T).T+[0,sy-1/16,-.5/16],uv,mat@n) for q,uv,n in faces]
   elif base=='razor_limpet' and baby:
    mat=NS['rotate']([np.pi/2,0,0])[:3,:3];faces=[((mat@(q+[0,0,-1/16]).T).T+[0,3/16,0],uv,mat@n) for q,uv,n in faces]
   else:faces=[(q+[0,sy,0],uv,n) for q,uv,n in faces]
   groups.append((faces,NS['load'](A/'textures/entity'/(shell+'.png')),np.ones(4)))
 return groups,(model,tex,shell)

def camera_for(row):
 key=row['key'];base=key.replace('/young','')
 overrides={'chonky_shrimp':[3,.5,-5],'sea_slug':[-4,1,-4],'seahorse':[5,1,-2],'murex':[5,1,-2],'stingray':[2,7,-3],'stingray/young':[2,7,-3],'mantis_shrimp/young':[5,1.5,-2.5]}
 return overrides.get(key,[5,3,-3] if base in {'mantis_shrimp','prawn','crayfish','hagfish','deep_hagfish','blue_whale','forager_fish'} else [3,3,-5] if row['shell'] else [3,2,-5])
def render_job(job):
 row,v,mode=job;key=row['key'];base=key.replace('/young','');baby=key.endswith('/young')
 if mode=='variant' and (v==0 or base=='boring_sponge'):
  image=Image.open(O/(key.replace('/','_')+'.png')).convert('RGBA');sources={'base':key}
 else:
  groups,sources=groups_for(row,v);collective=base in {'ulva','fucus','palmaria','phytoplankton','zooplankton','reef_symbiont'};extent=19 if baby else 26
  image=NS['fitted'](groups,camera_for(row),extent,collective)
  if baby:
   area=BEFORE[base]['body_pixels']
   while np.count_nonzero(np.array(image)[:,:,3])>area*.72 and extent>9:
    extent-=1;image=NS['fitted'](groups,camera_for(row),extent,collective)
  pixels=int(np.count_nonzero(np.array(image)[:,:,3]));image=NS['outline'](image)
  if baby:image=NS['young_badge'](image)
  if mode=='base':BEFORE[key].update(body_pixels=pixels,framing_extent=extent)
 if mode=='base':path=O/(key.replace('/','_')+'.png')
 else:path=REPORT/'phenotypes'/(key.replace('/','_')+'_'+str(v)+'.png');path.parent.mkdir(parents=True,exist_ok=True)
 image.save(path)
 return {'key':key,'variant':v,'path':str(path),'sources':sources,'sha256':hashlib.sha256(path.read_bytes()).hexdigest(),'stats':BEFORE.get(key)}
def worker_init():
 import zipfile
 NS['mc'].close()
 NS['mc']=zipfile.ZipFile(os.environ['TAREMON_MINECRAFT_CLIENT_JAR'])

def sheet():
 atlas=Image.new('RGBA',(512,512));sheet=Image.new('RGB',(1280,math.ceil(len(ROWS)/8)*157),(18,39,47));draw=ImageDraw.Draw(sheet)
 for row in ROWS:
  key=row['key'];i=row['index'];im=Image.open(O/(key.replace('/','_')+'.png'));atlas.paste(im,(i%16*32,i//16*32));x=i%8*160;y=i//8*157;draw.rectangle((x+8,y,x+151,y+127),fill=(197,211,205));thumb=im.resize((128,128),Image.Resampling.NEAREST);sheet.paste(thumb,(x+16,y),thumb);draw.text((x+4,y+131),('sea snail' if key.replace('/young','')=='turban_snail' else key.replace('/young','').replace('_',' '))[:24],fill='white');draw.text((x+4,y+143),'young' if key.endswith('/young') else '',fill=(158,193,183))
 atlas.save(O/'sprites.png');sheet.save(REPORT/'ALL_SPRITES.png')
if __name__=='__main__':
 mode=sys.argv[1] if len(sys.argv)>1 else 'base'
 if mode=='base':
  jobs=[(r,0,'base') for r in ROWS if r['key'] in SELECTED]
 else:jobs=[(r,v,'variant') for r in ROWS if not r['key'].endswith('/young') for v in range(r['phenotypes'])]
 output=[]
 with concurrent.futures.ProcessPoolExecutor(max_workers=3,initializer=worker_init) as pool:
  for item in pool.map(render_job,jobs):output.append(item);print(item['key'],item['variant'],flush=True)
 if mode=='base':
  for result in output:BEFORE[result['key']]=result['stats'];BEFORE[result['key']]['sha256']=result['sha256']
  PROOF['sprites']=[BEFORE[row['key']] for row in ROWS];(REPORT/'sprite-proof.json').write_text(json.dumps(PROOF,indent=2));sheet()
 else:
  atlas=Image.new('RGBA',(1024,1024))
  for index,item in enumerate(output):atlas.paste(Image.open(item['path']),(index%32*32,index//32*32));item['index']=index;item['path']=str(Path(item['path']).relative_to(R))
  atlas.save(O/'phenotypes.png');(O/'phenotypes.png.mcmeta').write_text('{"texture":{"blur":false,"clamp":true}}\n');(REPORT/'phenotype-proof.json').write_text(json.dumps(output,indent=2))
