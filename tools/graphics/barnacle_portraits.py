"""Update only the 26 barnacle Discovery tiles from the exact cosmetic meshes.
32x32 native rasterization and established guide outline; unrelated atlas tiles unchanged.
"""
from pathlib import Path
import sys,json,os,hashlib
import numpy as np
from PIL import Image,ImageDraw
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
sys.path.insert(0,str(R/'tools/graphics'))
ns={'__file__':str(R/'tools/graphics/guide_sprites.py')}
exec((R/'tools/graphics/guide_sprites.py').read_text().split('adult_metrics={}',1)[0],ns)
from fast_sprite_raster import render
ns['render']=render
rows=json.loads((A/'guide/sprites.json').read_text());offset=0
for row in rows:
 if row['key']=='barnacle_colony':break
 if not row['key'].endswith('/young'):offset+=row['phenotypes']
meta=json.loads((A/'guide/barnacle_phenotypes.json').read_text());atlas=Image.open(A/'textures/gui/guide/phenotypes.png').convert('RGBA');before=atlas.copy();proof=[]
out=R/'build/reports/graphics/barnacles';out.mkdir(parents=True,exist_ok=True)
sheet=Image.new('RGB',(1040,5*164),(23,39,48));draw=ImageDraw.Draw(sheet)
for v,item in enumerate(meta):
 key=f'barnacle_colony_p{v}';faces=ns['mesh'](key);texture=ns['load'](A/'textures/entity'/f'{key}.png')
 image=ns['outline'](ns['fitted']([(faces,texture,np.ones(4))],[3,2,-5],26,False));image.save(out/f'{key}.png')
 i=offset+v;atlas.paste(image,(i%32*32,i//32*32));x=v%7*148;y=v//7*164;sheet.paste(image.resize((128,128),Image.Resampling.NEAREST),(x+10,y),image.resize((128,128),Image.Resampling.NEAREST));draw.text((x+6,y+130),chr(65+v)+'  '+item['name'][:20],fill='white')
 proof.append({'variant':v,'atlas_index':i,'model':key,'sha256':hashlib.sha256(image.tobytes()).hexdigest(),'body_pixels':int(np.count_nonzero(np.array(image)[:,:,3]))})
 if v==0:
  image.save(A/'textures/gui/guide/barnacle_colony.png');base=Image.open(A/'textures/gui/guide/sprites.png').convert('RGBA');index=row['index'];base.paste(image,(index%16*32,index//16*32));base.save(A/'textures/gui/guide/sprites.png')
# Prove no unrelated phenotype tile was regenerated or overwritten.
for i in range(32*32):
 if offset<=i<offset+26:continue
 box=(i%32*32,i//32*32,i%32*32+32,i//32*32+32)
 assert before.crop(box).tobytes()==atlas.crop(box).tobytes(),i
atlas.save(A/'textures/gui/guide/phenotypes.png');sheet.crop((0,0,1040,4*164)).save(out/'BARNACLE_PHENOTYPES.png');(out/'portrait-proof.json').write_text(json.dumps(proof,indent=2)+'\n');print('26 native 32x32 Discovery sprites; other 998 atlas tiles byte-identical')
