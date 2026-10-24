"""Measure the eye's contrast against the actual rendered lateral skin."""
from pathlib import Path
import json,math,runpy
import numpy as np
from PIL import Image
from model_mesh import mesh,rotate,render
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/manta-eye';O.mkdir(parents=True,exist_ok=True)
S=runpy.run_path(str(R/'tools/graphics/native_entity_gl.py'));records=[];images=[]
for angle in [0,90,180,270]:
 meta=[];m=rotate([0,math.radians(angle),0])[:3,:3];faces=[((m@q.T).T,uv,m@n) for q,uv,n in mesh('stingray_p0',metadata=meta)];points=np.concatenate([q for q,_,_ in faces]);center=(points.max(0)+points.min(0))/2;span=np.ptp(points,axis=0).max()*1.2;tex=Image.open(A/'textures/entity/stingray_p0.png').convert('RGBA')
 im=render([(faces,tex)],center,span,'',S);skin=render([([f for f,b in zip(faces,meta) if not b[0].startswith('eye_')],tex)],center,span,'',S)
 a=np.array(im).astype(float);b=np.array(skin).astype(float);difference=b.mean(2)-a.mean(2);mask=difference>20
 assert mask.sum()>5 and difference[mask].mean()>50,(angle,'eye contrast',int(mask.sum()),float(difference[mask].mean()) if mask.any() else 0)
 records.append({'angle':angle,'visible_eye_pixels':int(mask.sum()),'eye_to_skin_luminance_difference':float(difference[mask].mean())});images.append(im)
sheet=Image.new('RGB',(1024,1024))
for i,im in enumerate(images):sheet.paste(im,(i%2*512,i//2*512))
sheet.save(O/'MANTA_EYE_CONTRAST.png');(O/'result.json').write_text(json.dumps({'actual_shader_views':records},indent=2)+'\n');print('PASS: 4 rendered eye contrast views')
