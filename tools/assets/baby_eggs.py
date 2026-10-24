"""Native seven-pixel roe icons; generic Item models keep adult spawn-egg mappings intact."""
from pathlib import Path
import json,re
from PIL import Image
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores'
names=['clam','mussel','oyster','urchin','razor_limpet','turban_snail','murex','hermit_crab','chonky_shrimp','sea_slug','mantis_shrimp','prawn','crayfish','sea_star','sea_cucumber','shore_crab','seahorse','forager_fish','hagfish','zooid_copepod','zooid_ostracod','zooid_krill','zooid_sea_butterfly','blue_whale','stingray','reef_echinoderm','deep_hagfish','deep_sea_cucumber','gull','anemone','jellyfish','barnacle_colony','boring_sponge']
for i,name in enumerate(names):
 adult=A/'textures/item'/f'{name}_spawn_egg.png'
 if adult.exists():
  palette=sorted([(n,rgba[:3]) for n,rgba in Image.open(adult).convert('RGBA').getcolors(10000) if rgba[3]],reverse=True)
  base=palette[0][1];accent=max((q for _,q in palette),key=lambda q:sum((x-y)**2 for x,y in zip(q,base)))
 else:base=(213,188,150);accent=(169,109,103)
 im=Image.new('RGBA',(16,16));widths=[3,5,7,7,7,5,3]
 mask={(x,y+5) for y,w in enumerate(widths) for x in range(8-w//2,9+w//2)}
 for x,y in mask:
  edge=any((x+dx,y+dy) not in mask for dx,dy in [(1,0),(-1,0),(0,1),(0,-1)])
  spot=(x,y) in [(7,7),(8,7),(9,9),(8,10)]
  color=accent if spot else base
  shade=1.13-.055*(y-5)-.045*(x-5)
  if edge:shade*=.72
  rgb=tuple(max(0,min(255,round(c*shade))) for c in color)
  if (x,y)==(6,6):rgb=tuple(round(c*.45+255*.55) for c in base)
  im.putpixel((x,y),(*rgb,255))
 key='baby_'+name+'_spawn_egg';im.save(A/'textures/item'/f'{key}.png');(A/'models/item'/f'{key}.json').write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':f'taremon_shores:item/{key}' }},indent=2)+'\n')
for p in (A/'lang').glob('*.json'):
 d=json.loads(p.read_text())
 for name in names:d['item.taremon_shores.baby_'+name+'_spawn_egg']='Baby '+name.replace('_',' ').title()+' Spawn Egg'
 p.write_text(json.dumps(d,indent=2,ensure_ascii=False)+'\n')
print(len(names),'mini juvenile eggs')
