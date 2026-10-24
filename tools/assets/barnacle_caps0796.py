"""Give juvenile calcified plates native one-pixel sides, preserving their original top art."""
from pathlib import Path
from PIL import Image
import json,os,time
R=Path(__file__).resolve().parents[2]
A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
def repair(path):
 data=json.loads(path.read_text());texture=A/'textures/entity'/(path.name.replace('.geo.json','.png'))
 image=Image.open(texture).convert('RGBA');used=set()
 for geometry in data['minecraft:geometry']:
  for bone in geometry['bones']:
   for cube in bone.get('cubes',[]):
    if isinstance(cube.get('uv'),list):
     x,y=cube['uv'];w,h,d=cube['size']
     used.update((a,b) for a in range(int(x),int(x+2*(w+d))) for b in range(int(y),int(y+d+h)))
     continue
    for uv in cube.get('uv',{}).values():
     if not isinstance(uv,dict):continue
     x,y=uv['uv'];w,h=uv['uv_size']
     used.update((a,b) for a in range(int(x),int(x+w)) for b in range(int(y),int(y+h)))
 def allocate(w,h,color,shade):
  for y in range(8,image.height-h):
   for x in range(image.width-w):
    points={(a,b) for a in range(x,x+w) for b in range(y,y+h)}
    if points&used:continue
    used.update(points)
    for a,b in points:
     image.putpixel((a,b),tuple(max(0,min(255,round(c*shade))) for c in color)+(255,))
    return {'uv':[x,y],'uv_size':[w,h]}
  raise ValueError('No free UV space')
 for geometry in data['minecraft:geometry']:
  for bone in geometry['bones']:
   if not bone['name'].startswith('plate_'):continue
   for cube in bone.get('cubes',[]):
    if cube['size'][1]!=0:continue
    w,_,d=cube['size'];cube['size'][1]=1
    uv=cube['uv']['up'];x,y=map(int,uv['uv']);colors=[]
    for b in range(int(d)):
     for a in range(int(w)):
      c=image.getpixel((x+a,y+b));colors.append(c[:3]);image.putpixel((x+a,y+b),c[:3]+(255,))
    color=tuple(sum(c[i] for c in colors)/len(colors) for i in range(3))
    for face,fw,fh,shade in [('north',w,1,.88),('south',w,1,.8),('west',d,1,.76),('east',d,1,.9),('down',w,d,.67)]:
     cube['uv'][face]=allocate(int(fw),int(fh),color,shade)
 stamp=max(time.time()+230000,path.stat().st_mtime+1,texture.stat().st_mtime+1)
 path.write_text(json.dumps(data,separators=(',',':'))+'\n');image.save(texture)
 os.utime(path,(stamp,stamp));os.utime(texture,(stamp,stamp))
if __name__=='__main__':
 paths=sorted((A/'geo').glob('barnacle_baby_p*.geo.json'))
 for p in paths:repair(p)
 print(len(paths),'juvenile barnacle plates repaired')
