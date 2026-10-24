"""Bake the authored native-voxel laminae into 16x16 alpha masks.
No photos, scaling or blur: one texel maps to one Minecraft voxel (1/16 block).
These authored code assets replace hundreds of colored micro-quads, not biology.
"""
from pathlib import Path
import math,struct,zlib,json
MORPHS=("ulva","fucus","palmaria","codium","dictyota","corallina","cladophora")
ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'modules/taremon-shores/src/main/resources/assets/taremon_shores/textures/block/algae'

def legacy_pixel(m,v,x,y):
    height=12+v%5; center=7+(1 if v%7==0 and y>7 else 0);dx=x-center
    if y>=height:return None
    if m=='fucus':
        # Dichotomous frond, continuous midrib, optional paired vesicles.
        spread=1+(y//4);arm=abs(dx-spread) if dx>=0 else abs(dx+spread)
        blade=(abs(dx)<=0 or y>=3 and arm<=1 and y%5!=0 or y in (5,9) and abs(dx)<=spread)
        bladder=v%3!=0 and y in (5,6,9,10) and abs(dx) in (2,3)
        mask=blade or bladder;rib=dx==0 or arm==0
        detail=22 if bladder and (dx<0 or y%4==1) else -12 if bladder else 0
    elif m=='palmaria':
        # Palmate lobes without a central midrib, rather than a narrow wrack stem.
        width=min(6,1+y//2) if y<height-4 else max(1,5-(y-(height-4)))
        notch=y>height//2 and ((dx+v)%5==0 or abs(dx)==3 and y>height-3)
        mask=(abs(dx)<=width and not notch) if y>=2 else abs(dx)<=0
        rib=False;detail=8 if (dx+y+v)%7==0 else 0
    else:
        # Thin sheet with lobed/rippled margins, a small basal attachment.
        width=min(6,2+y//2) if y<height-3 else max(1,5-(y-height+3))
        mask=abs(dx)<=width and not(abs(dx)==width and (y+v)%3==0) if y>=2 else dx==0
        rib=False;detail=8 if (x*3+y+v)%7<2 else 0
    if not mask:return None
    # Neutral luminance retains the morph's healthy/stressed pigment in the existing shader.
    shade=102+int(34*y/max(1,height-1))-abs(dx)*3+detail
    shade+=13 if rib else 0
    shade+=((x*13+y*7+v*5)%7-3)*2
    if (x+y+v)%11==0:shade-=12
    shade=max(48,min(164,shade))
    return shade,shade,shade,255


# Original full-frond masks remain addressable by existing resource packs.
pixel=legacy_pixel

def mat_pixel(m,v,x,y):
    # Overlapping small basal blades form a connected low carpet with irregular openings.
    centers=[(3+(v%2),4),(10,3+v%3),(6,9),(12,11),(2,13)]
    q=max(1-((x-a)**2+(y-b)**2)/(17+((v+i)%4)*3) for i,(a,b) in enumerate(centers))
    cut=.02 if m in ('ulva','codium') else .14
    if q<cut or (x*7+y*11+v)%31==0:return None
    if m=='corallina' and (x+y+v)%4==0:q=min(1,q+.3)
    shade=90+int(q*75)+(15 if (x-y+v)%7==0 else 0)+((x*3+y*5+v)%7-3)*2
    return shade,shade,shade,255

def tile_pixel(m,v,x,y):
    # Four separate native-width stems per atlas image, retaining pixel-to-voxel density.
    col=x//4;xx=x%4;h=10+(v+col)%6
    if m=='corallina':h=5+(v+col)%5
    if y>=h:return None
    center=1+(col+v)%2
    if m=='ulva':mask=y>1 or xx==center
    elif m=='fucus':mask=xx==center or y>2 and (y+v+col)%4 in (0,1)
    elif m=='palmaria':mask=xx==center or y>2 and (y<h-2 or xx in (1,2))
    elif m=='codium':mask=xx in (1,2) or y>3 and (y+v)%5 in (0,1)
    elif m=='dictyota':mask=xx==center if y<3 else xx in ((0,3) if y>h//2 else (1,2))
    elif m=='corallina':mask=xx==center or y%2==0
    else:mask=y<2
    if not mask:return None
    shade=105+y*5+(18 if xx==0 else -5)+((x*7+y*3+v)%7-3)*3
    if m=='corallina' and (y+v)%3==0:shade+=35
    shade=max(55,min(225,shade))
    return shade,shade,shade,255

def png(path,rows):
    def chunk(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b)&0xffffffff)
    raw=b''.join(b'\0'+bytes(sum(row,())) for row in rows)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',16,16,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b''))

if __name__=='__main__':
    OUT.mkdir(parents=True,exist_ok=True);entries=[]
    for m in MORPHS:
        for v in range(26):
            surfaces=[('_mat',mat_pixel),('_tile',tile_pixel)]
            if m in MORPHS[:3]:surfaces.insert(0,('',pixel))
            for surface,fn in surfaces:
                rows=[[fn(m,v,x,15-z) or (0,0,0,0) for x in range(16)] for z in range(16)]
                png(OUT/f'{m}{surface}_p{v}.png',rows)
                name=f'taremon_shores:block/algae/{m}{surface}_p{v}'
                entries.append({'type':'minecraft:single','resource':name,'sprite':name})
    atlas=ROOT/'modules/taremon-shores/src/main/resources/assets/minecraft/atlases/blocks.json'
    data=json.loads(atlas.read_text());data['sources']=[x for x in data['sources'] if 'block/algae/' not in x.get('resource','')]+entries
    atlas.write_text(json.dumps(data,indent=2)+'\n');print('Baked',len(entries),'native 16x16 frond masks')
