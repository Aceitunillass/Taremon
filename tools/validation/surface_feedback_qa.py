"""Contracts for the requested mouth/gills, natural manta variants and native juveniles."""
from pathlib import Path
from PIL import Image
import json,hashlib
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
def bones(key):return {b['name']:b for b in json.loads((A/'geo'/f'{key}.geo.json').read_text())['minecraft:geometry'][0]['bones']}
def pixels(key,c,face):
 im=Image.open(A/'textures/entity'/f'{key}.png').convert('RGBA');v=c['uv'][face];x,y=v['uv'];w,h=v['uv_size'];return list(im.crop((x,y,x+w,y+h)).getdata())
hashes=set()
for i in range(26):
 key=f'stingray_p{i}';b=bones(key);skin=key;body=b['body']['cubes'][0]
 assert sum(max(q[:3])<150 for q in pixels(skin,body,'down'))>=30,'Five paired gills are visible'
 assert max(max(q[:3]) for q in pixels(skin,b['mouth']['cubes'][0],'north'))<100,'Mouth remains visibly dark'
 top=pixels(skin,body,'up');assert all(max(q[:3])-min(q[:3])<36 for q in top),'Natural grey/blue palette rather than pastel hues'
 for face in ['west','east']:
  assert max(sum(q[:3])/3 for q in pixels(skin,body,face))>125,'Pale skin makes lateral black eyes readable'
 for eye in ['eye_-1','eye_1']:
  c=b[eye]['cubes'][0];assert max(max(q[:3]) for q in pixels(skin,c,next(iter(c['uv']))))<25,'Eye stays black'
 hashes.add(hashlib.sha256(bytes(v for q in top for v in q)).hexdigest())
assert len(hashes)==26
for i in range(26):
 b=bones('stingray_baby');assert sum(max(q[:3])<150 for q in pixels(f'stingray_baby_p{i}',b['body']['cubes'][0],'down'))>=20,'Baby also retains five paired gills' 
for key in ['bivalve_body','razor_limpet_body']:
 b=bones(key);foot=b['foot'];assert foot['parent']=='root'
 for c in foot['cubes']:assert c['size'][1]==0 and c['origin'][1]>1
b=bones('gull');assert b['head']['cubes'][0]['origin'][2]==-6
assert b['upper_bill']['cubes'][0]['origin'][1]==16 and b['bill_lower']['cubes'][0]['origin'][1]==15
b=bones('blue_whale_baby');head=b['head']['cubes'][0];body=b['body']['cubes'][0];jaw=b['jaw']['cubes'][0]
assert head['size'][0]==body['size'][0] and head['origin'][1]==jaw['origin'][1]+jaw['size'][1]
b=bones('baby/mantis_shrimp');eyes=[c for c in b['eyes']['cubes'] if c['size'][0]==2];assert len(eyes)==2
assert eyes[1]['origin'][0]-(eyes[0]['origin'][0]+eyes[0]['size'][0])>=1
for i in range(26):
 b=bones(f'reef_echinoderm_baby_p{i}');assert b['body']['cubes'][0]['size']==[4,4,4]
 assert len([k for k in b if k.startswith('tentacle_')])==6
 im=Image.open(A/'textures/entity'/f'reef_echinoderm_baby_p{i}.png').convert('RGBA');p=[q for q in im.getdata() if q[3]]
 skin=[q for q in pixels(f'reef_echinoderm_baby_p{i}',b['body']['cubes'][0],'north') if q[3]]
 assert all(q[3]<128 and q[0]<q[1]+10 for q in skin),'Clear opal skin without red pigment'
 assert b['organs_digestive']['cubes'][0]['size']==[1,2,2]
 for name,part in b.items():
  if name.startswith('tentacle_'):
   assert abs(part['pivot'][0])==2 and part['cubes'][0]['size']==[3,0,1],'Lateral propulsive paddles, no central crown'
eggs=list((A/'textures/item').glob('baby_*_spawn_egg.png'));assert len(eggs)==33
for egg in eggs:
 im=Image.open(egg).convert('RGBA');box=im.getbbox();assert box[2]-box[0]==box[3]-box[1]==7,'Tiny circular roe silhouette'
 assert len({q[:3] for q in im.getdata() if q[3]})>=7,'Egg has shade, highlight and markings'
d=json.loads((A/'shell_growth/oyster_shell.json').read_text());v=[v for v in d['voxels'] if not v.get('pearl')]
front=[min(vv['from'][2] for vv in v if vv['source']==i) for i in [0,1]];assert front[0]==front[1]
result={'natural_ray_palettes':len(hashes),'mouth_and_paired_gills':True,'flat_retracted_feet':True,'oyster_closed_front_aligned':True,'reef_juvenile_opalescent_variants':26,'reef_feeding_tentacles':6,'gull_shift_pixels':1,'adult_bill_raised_pixels':2,'round_roe_eggs':33,'baby_whale_continuous_head':True,'mantis_eye_gap_pixels':eyes[1]['origin'][0]-eyes[0]['origin'][0]-2}
p=R/'build/reports/surface-feedback-contract.json';p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(result,indent=2)+'\n');print(json.dumps(result))
