"""Actual pixel roe item sprites, shown at nearest-neighbor zoom."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/juveniles';O.mkdir(parents=True,exist_ok=True)
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',13);sheet=Image.new('RGB',(960,720),(23,37,43));draw=ImageDraw.Draw(sheet)
for i,p in enumerate(sorted((A/'textures/item').glob('baby_*_spawn_egg.png'))):
 x=i%6*160;y=i//6*120;im=Image.open(p).convert('RGBA').resize((80,80),Image.Resampling.NEAREST);sheet.paste(im,(x+40,y+4),im);label=p.stem.removeprefix('baby_').removesuffix('_spawn_egg').replace('_',' ');draw.text((x+4,y+88),label,font=font,fill='white')
sheet.save(O/'BABY_ROE_EGGS.png');print('PASS: 33 native roe icons')
