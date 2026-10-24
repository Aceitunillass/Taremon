"""Fan native zero-thickness cirri in distinct planes; keep geometry sizes, UVs and IDs."""
import json
from pathlib import Path
R=Path(__file__).resolve().parents[2]
A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores/geo'
def repair(path):
 data=json.loads(path.read_text());changed=0
 for geometry in data['minecraft:geometry']:
  for b in geometry['bones']:
   if b['name'].startswith('plate_'):
    for cube in b.get('cubes',[]):
     if cube['size'][1]==0 and cube['origin'][1]==b['pivot'][1]:cube['origin'][1]+=.03125
  bones=[b for b in geometry['bones'] if b['name'].startswith('cirrus_')]
  for i,bone in enumerate(bones):
   angle=-35+70*i/max(1,len(bones)-1)
   if abs(angle)<1e-6:angle=7.5
   for cube in bone.get('cubes',[]):
    cube['rotation']=[0,angle,0];cube['pivot']=[bone['pivot'][0],bone['pivot'][1],bone['pivot'][2]+.5];changed+=1
 path.write_text(json.dumps(data,separators=(',',':'))+'\n')
 return changed
def polyp_fan():
 path=A/'cnidarian_shell_attached_polyp.geo.json';data=json.loads(path.read_text())
 for geometry in data['minecraft:geometry']:
  for bone in geometry['bones']:
   if bone['name'].startswith('cirrus_'):
    angle=[-22,-12,17,27][int(bone['name'].split('_')[1])]
    for cube in bone.get('cubes',[]):cube['rotation']=[0,angle,0];cube['pivot']=bone['pivot']
 path.write_text(json.dumps(data,separators=(',',':'))+'\n')
if __name__=='__main__':
 polyp_fan()
 files=sorted({*A.glob('barnacle_colony*.geo.json'),*A.glob('barnacle_baby*.geo.json')})
 print('Barnacle surfaces:',len(files),'models;',sum(repair(p) for p in files),'native sheets fanned')
