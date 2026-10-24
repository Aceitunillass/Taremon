"""Author species anatomy in native pixels; preserve original texels without upscaling.

Inputs are immutable, used reference assets in art/reference/native-anatomy.zip.
Run after abyssal.py; outputs are authored from immutable reference surfaces. Explicit anatomical blueprints add body sections while eyes, fins and
barbels retain native thickness. Each volume face
has one texel per native pixel and each sheet has one no-cull quad. Runtime entity
scale remains one. Texture variants and emission masks share the same UV layout.
"""
from pathlib import Path
from io import BytesIO
import copy, json, math, re, zipfile
from PIL import Image

R = Path(__file__).resolve().parents[2]
A = R / 'modules/taremon-shores/src/main/resources/assets/taremon_shores'
SOURCE = zipfile.ZipFile(R / 'art/reference/native-anatomy.zip')
AXES = {'north': (0, 1), 'south': (0, 1), 'west': (2, 1),
        'east': (2, 1), 'up': (0, 2), 'down': (0, 2)}
FAMILIES = ['gull','forager_fish','hagfish','deep_hagfish','blue_whale','bivalve_body','razor_limpet_body','soft_gastropod_body','stingray']
SPECS=json.loads((R/'art/reference/anatomy-native-pixels.json').read_text())

def read(path):
    return json.loads(SOURCE.read(path))

def write(path, value):
    p = A / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(value, indent=2) + '\n')

def family(name):
    return next(k for k in FAMILIES if name == k or name.startswith(k + '_'))

def face_uv(c):
    raw = c.get('uv', {})
    if isinstance(raw, dict):
        return raw
    u, v = raw
    x, y, z = c['size']
    return {n: {'uv': [U, V], 'uv_size': [w, h]} for n, U, V, w, h in [
        ('north', u+z, v+z, x, y), ('south', u+2*z+x, v+z, x, y),
        ('west', u, v+z, z, y), ('east', u+z+x, v+z, z, y),
        ('up', u+z, v, x, z), ('down', u+z+x, v, x, z)]}

def patch(image, uv, size):
    # Preserve original texels at their native size. Newly authored surface area
    # receives new pixels, with palette shading; never enlarge a source tile.
    u,v=uv['uv'];w,h=uv['uv_size']
    tile=image.crop((round(min(u,u+w)),round(min(v,v+h)),round(max(u,u+w)),round(max(v,v+h))))
    if w<0:tile=tile.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    if h<0:tile=tile.transpose(Image.Transpose.FLIP_TOP_BOTTOM)
    if tile.size==size:return tile
    colors=[p for p in tile.getdata() if p[3]>0]
    if not colors:return Image.new('RGBA',size)
    result=Image.new('RGBA',size)
    for y in range(size[1]):
        for x in range(size[0]):
            color=tile.getpixel((x%tile.width,y%tile.height))
            shade=round(4*(1-y/max(1,size[1]-1)))
            result.putpixel((x,y),tuple(max(0,min(255,q+shade)) for q in color[:3])+(color[3],))
    ox=(size[0]-tile.width)//2;oy=(size[1]-tile.height)//2
    result.paste(tile,(ox,oy));return result

def geometry(path):
    d=read(path);g=d['minecraft:geometry'][0];old=copy.deepcopy(g)
    key=Path(path).name.removesuffix('.geo.json');fam=family(key)
    baby='_baby' in key
    if path.startswith('geo/remains/'):
        # Anatomy-specific hard remains are authored by carcass_detail.py.
        return None
    layout_key=fam+('_baby' if baby and fam+'_baby' in SPECS else '')
    g['bones']=copy.deepcopy(SPECS[layout_key]);prior={b['name']:b for b in old['bones']}
    records=[]
    for b in g['bones']:
        source_b=prior.get('bill_lower') if fam=='gull' and b['name']=='upper_bill' else prior.get(b['name'])
        if source_b is None and b['name'].startswith('segment_'):source_b=prior.get('segment_0')
        if source_b is None and b['name'].startswith('glow_dorsal_'):source_b=prior.get('glow_dorsal_0')
        if source_b is None:source_b=prior.get('body') or prior.get('head')
        source_cs=source_b.get('cubes',[]) or prior.get('head',{}).get('cubes',[]) or [c for v in prior.values() for c in v.get('cubes',[])]
        for ci,c in enumerate(b.get('cubes',[])):
            prior_c=source_cs[min(ci,len(source_cs)-1)];old_uv=face_uv(prior_c)
            zeros=[i for i,v in enumerate(c['size']) if v==0]
            names=[next(iter(old_uv))] if zeros else list(AXES)
            if zeros:
                eligible=[['west','east'],['up','down'],['north','south']][zeros[0]]
                names=[next((n for n in eligible if n in old_uv),eligible[0])]
            c['uv']={}
            for n in names:
                i,j=AXES[n];w,h=int(c['size'][i]),int(c['size'][j])
                if not w or not h:continue
                source_uv=old_uv.get(n,next(iter(old_uv.values())))
                records.append((b['name'],c,n,source_uv,w,h))
    n=64
    while True:
        x=y=1;row=0;layout=[]
        for bone,c,face,uv,w,h in records:
            if x+w+1>=n:x=1;y+=row+1;row=0
            layout.append((x,y));x+=w+1;row=max(row,h)
        if y+row+1<n:break
        n*=2
    for rec,(x,y) in zip(records,layout):
        _,c,face,_,w,h=rec;c['uv'][face]={'uv':[x,y],'uv_size':[w,h]}
    g['description'].update(texture_width=n,texture_height=n,visible_bounds_width=10 if fam=='blue_whale' else 7,visible_bounds_height=6)
    return d,records,layout,n,fam,key

def texture_paths(path, fam, key):
    dead = path.startswith('geo/carcass/')
    folder = 'textures/entity/carcass/' if dead else 'textures/entity/'
    if path.startswith('geo/remains/'):
        return [('textures/entity/remains.png', 'textures/entity/remains/'+key+'.png')]
    if fam in ['bivalve_body', 'razor_limpet_body']:
        if dead:
            names = ['razor_limpet'] if fam == 'razor_limpet_body' else ['clam', 'mussel', 'oyster', 'urchin']
            return [(folder+s+'.png', folder+s+'.png') for s in names]
        if fam == 'razor_limpet_body':
            # The old razor sampled a shared atlas, but must keep its own repacked UVs.
            return [(folder+'bivalve_body'+suffix+'.png', folder+'razor_limpet_body'+suffix+'.png')
                    for suffix in ['', '_closed', '_cirri', '_cirri_closed', '_gape', '_gape_closed']]
        return [(p, p) for p in SOURCE.namelist() if p.startswith(folder) and '/' not in p[len(folder):]
                and (Path(p).stem.startswith('bivalve_body') or Path(p).stem.startswith('bivalve_orange'))]
    if fam == 'soft_gastropod_body' and dead:
        return [(folder+'murex.png', folder+'murex.png')]
    # Phenotype models each have a matching atlas; babies share a geometry.
    phenotype = re.search(r'_p\d+$', key)
    if phenotype:
        return [(p, p) for p in SOURCE.namelist() if p.startswith(folder+key)
                and re.match(re.escape(folder+key)+r'(?:_closed|_glow_\d+)?\.png$', p)]
    if key.endswith('_baby'):
        return [(p, p) for p in SOURCE.namelist() if p.startswith(folder+key)
                and re.match(re.escape(folder+key)+r'(?:_p\d+)?(?:_closed|_glow_\d+)?\.png$', p)]
    if fam == 'gull':
        return [(p, p) for p in SOURCE.namelist() if p in [folder+'gull.png', folder+'gull_closed.png']]
    return [(p, p) for p in SOURCE.namelist() if p in [folder+key+'.png', folder+key+'_closed.png']]

def draw_texture(source, output, records, layout, n, fam):
    image = Image.open(BytesIO(SOURCE.read(source))).convert('RGBA')
    dest = Image.new('RGBA', (n, n)); closed = '_closed' in source or '/carcass/' in source
    skeleton = output.startswith('textures/entity/remains/')
    for (bone, c, face, uv, w, h), (x, y) in zip(records, layout):
        tile = patch(image, uv, (w, h))
        if fam in ['bivalve_body','razor_limpet_body'] and all(v>0 for v in c['size']):
            colors=[q for q in tile.getdata() if q[3]]
            fill=tuple(sorted(q[i] for q in colors)[len(colors)//2] for i in range(3)) if colors else ((226,138,89) if 'orange' in source else (223,155,149))
            tile.putdata([(*q[:3],255) if q[3] else (*fill,255) for q in tile.getdata()])
        if fam=='razor_limpet_body' and bone in ['body','face','foot','fringe'] and not skeleton:
            # Sample the clam's real soft-tissue palette, shifted gently toward beige.
            reference=Image.open(BytesIO(SOURCE.read('textures/entity/bivalve_body_cirri.png'))).convert('RGBA')
            source_bone=next(b for b in read('geo/bivalve_body.geo.json')['minecraft:geometry'][0]['bones'] if b['name'] in ('body','face'))
            sample=source_bone['cubes'][0];uv0=face_uv(sample).get(face,next(iter(face_uv(sample).values())))
            ref=patch(reference,uv0,(w,h))
            for ty in range(h):
                for tx in range(w):
                    q=ref.getpixel((tx,ty));shade=(8 if face=='up' else -12 if face=='down' else 0)+(tx*7+ty*3)%7-3
                    rgb=tuple(max(0,min(255,round(v*.72+beige*.28)+shade)) for v,beige in zip(q[:3],(218,202,164)))
                    tile.putpixel((tx,ty),(*rgb,255))
        if fam in ['bivalve_body','razor_limpet_body'] and bone=='face' and face=='north' and not skeleton:
            eye_width=2 if fam=='razor_limpet_body' else 1
            for ex in [0,w-eye_width]:
                for dx in range(eye_width):tile.putpixel((ex+dx,0),(*tile.getpixel((min(w-1,max(0,w//2)),h-1))[:3],255) if closed else (17,18,20,255))
        if fam in ['stingray','blue_whale','forager_fish','hagfish','deep_hagfish'] and bone.startswith('eye_') and not skeleton:
            # A closed one-pixel eye is an opaque lid in the animal's own palette.
            samples=[image.getpixel((int(v['uv'][0]),int(v['uv'][1]))) for v in [records[0][3]]]
            lid=(139,150,154) if fam=='stingray' else samples[0][:3]
            tile=Image.new('RGBA',(w,h),(*lid,255) if closed else (12,15,18,255))
        if fam=='stingray' and not skeleton and not bone.startswith('eye_'):
            match=re.search(r'_p(\d+)',output);variant=int(match.group(1)) if match else 0
            # Manta Trust / Florida Museum: blue-grey/charcoal dorsum, pale
            # shoulder chevrons and white ventral skin with individual dark spots.
            palettes=[(63,73,79),(75,80,83),(82,86,85),(67,78,89),(92,88,81)]
            top=palettes[variant%len(palettes)];ventral=face=='down'
            base=(231,231,222) if ventral else top if face=='up' else tuple(q+7 for q in top)
            for ty in range(h):
                for tx in range(w):
                    shade=(tx*17+ty*11)%7-3+(variant//5-2)*2
                    rgb=tuple(max(0,min(255,q+shade)) for q in base)
                    u=abs((tx+.5)/w*2-1);v=(ty+.5)/h
                    if face=='up' and bone in ('body','crown'):
                        # Mirror shoulder triangles, separated by a dark midline.
                        reach=.62+.035*(variant%4)
                        if .16<u<.90 and .10<v<reach and u>.16+(v-.10)*.85:
                            rgb=tuple(max(0,min(255,q+shade)) for q in (196,204,202))
                    if ventral and bone not in ('mouth','spiracle_-1','spiracle_1'):
                        # Stable per-genome belly patterns, rather than rainbow hues.
                        if v>.50 and (tx*13+ty*7+variant*11)%31<2+variant%3:rgb=(93+shade,102+shade,105+shade)
                    if bone=='body' and face in ('east','west') and ty<2 and (tx<min(5,w//3) if face=='east' else tx>=w-min(5,w//3)):
                        rgb=tuple(q+shade for q in (139,150,154))
                    tile.putpixel((tx,ty),(*rgb,tile.getpixel((tx,ty))[3]))
            if bone in ('mouth','spiracle_-1','spiracle_1'):
                tile=Image.new('RGBA',(w,h),(54,64,77,255))
            if bone=='body' and face=='down':
                # Five paired ventral gill slits, drawn into the native body face.
                for row in range(5):
                    yy=3+row*2 if w>=20 else 2+row*2
                    for xx in list(range(3,7 if w>=20 else 5))+list(range(w-(7 if w>=20 else 5),w-3)):
                        if 0<=yy<h:tile.putpixel((xx,yy),(91,112,127,255))
        if fam=='forager_fish' and not skeleton and not bone.startswith('eye_'):
            for ty in range(h):
                for tx in range(w):
                    r,g,bb,alpha=tile.getpixel((tx,ty));shade=(10 if face=='up' else 22 if face=='down' else int(10*ty/max(1,h-1))-7)
                    fin=bone.startswith(('pectoral','caudal','dorsal'))
                    shade+=(-17 if (tx+2*ty)%4==0 else 8 if (tx+ty)%4==1 else 0) if fin else (-9 if (tx+ty//2)%4==0 else 5)
                    color=[max(0,min(255,q+shade)) for q in (r,g,bb)]
                    if face=='down':color=[round(q*.7+v*.3) for q,v in zip(color,(203,190,149))]
                    tile.putpixel((tx,ty),(*color,255))
        if fam=='gull' and not skeleton and bone not in ['upper_bill','bill_lower','left_leg','right_leg']:
            for ty in range(h):
                for tx in range(w):
                    shade=(11 if face=='up' else -19 if face=='down' else 0)+((tx*11+ty*7)//3%5)*3
                    if bone in ['upper_bill','bill_lower']:base=(221,138,58) if bone=='bill_lower' else (239,160,67)
                    elif 'leg' in bone:base=(113,101,84)
                    elif 'wing' in bone or 'feather' in bone or bone=='tail':
                        band=(tx+2*ty)//3%4
                        base=[(69,78,88),(94,105,115),(122,132,141),(152,161,166)][band]
                        if bone=='tail' and ty>h//2:base=(43,50,59)
                    else:base=(222,227,220)
                    tile.putpixel((tx,ty),tuple(max(0,min(255,q+shade)) for q in base)+(255,))
            if bone=='head' and face in ['west','east']:
                ex=min(w-1,1 if face=='west' else max(0,w-2));ey=min(h-1,2)
                tile.putpixel((ex,ey),(222,227,220,255) if closed else (18,20,20,255))
        if fam=='gull' and 'leg' in bone and not skeleton:
            # The immutable reference's legacy leg UVs are transparent. Author
            # opaque native texels instead of copying that empty atlas region.
            for ty in range(h):
                for tx in range(w):
                    shade=5*(tx%2)-2*ty
                    tile.putpixel((tx,ty),tuple(max(0,min(255,v+shade)) for v in (160,138,114))+(255,))
        if fam=='gull' and 'leg' in bone and c['size'][1]==0:
            for ty in range(h):
                for tx in range(w):
                    if ty==h-1 and tx in [0,w-1]:tile.putpixel((tx,ty),(0,0,0,0))
        dest.paste(tile, (x, y))
    out = A / output; out.parent.mkdir(parents=True, exist_ok=True); dest.save(out)


def main():
    count = 0
    for path in sorted(SOURCE.namelist()):
        if not path.startswith('geo/') or not path.endswith('.geo.json'): continue
        result=geometry(path)
        if result is None:continue
        d, records, layout, n, fam, key = result
        write(path, d)
        for source, output in texture_paths(path, fam, key):
            draw_texture(source, output, records, layout, n, fam)
        count += 1
    for path in sorted(SOURCE.namelist()):
        if not path.startswith('animations/'): continue
        fam = family(Path(path).name.removesuffix('.animation.json')); d = read(path)
        for name, clip in d['animations'].items():
            for bone in clip.get('bones', {}).values():
                bone.pop('scale',None)
                if fam in ['bivalve_body', 'razor_limpet_body']:
                    # Retraction uses the shell opening, never elastic body resizing.
                    bone.pop('scale', None)
            if fam in ['bivalve_body', 'razor_limpet_body']:
                foot=clip.get('bones',{}).get('foot')
                if foot:
                    foot.pop('rotation',None)
                    if 'position' in foot:
                        values=foot['position'].values() if isinstance(foot['position'],dict) else [foot['position']]
                        for position in values:position[1]=0
                if name == 'retract':
                    clip.setdefault('bones', {}).setdefault('soft_body', {})['position'] = {'0': [0,0,0], str(min(.3,clip['animation_length'])): [0,-1,1]}
                elif name == 'emerge':
                    clip.setdefault('bones', {}).setdefault('soft_body', {})['position'] = {'0': [0,-1,1], str(clip['animation_length']): [0,0,0]}
        if fam=='forager_fish':
            for name,clip in d['animations'].items():
                if name in ['swim','flee','forage','nibble','hunt','lunge_feed']:
                    duration=clip['animation_length']
                    for side,sign in [('upper',1),('lower',-1)]:
                        clip.setdefault('bones',{})['caudal_'+side]={'rotation':{str(round(i*duration/4,6)):[sign*a,0,0] for i,a in enumerate([-7,8,-7,8,-7])}}
        if fam in ['hagfish','deep_hagfish']:
            for clip in d['animations'].values():
                bones=clip.setdefault('bones',{})
                source=bones.get('segment_1',bones.get('segment_0',{}))
                for i in range(2,8):
                    if 'segment_'+str(i) not in bones:bones['segment_'+str(i)]=copy.deepcopy(source)
        write(path, d)
    for alias,animation in json.loads((R/'art/reference/bivalve-animation-inputs.json').read_text()).items():
        model=json.loads((A/'geo/bivalve_body.geo.json').read_text())
        model['minecraft:geometry'][0]['description']['identifier']='geometry.'+alias
        write('geo/'+alias+'.geo.json',model)
        dead=json.loads((A/'geo/carcass/bivalve_body.geo.json').read_text());dead['minecraft:geometry'][0]['description']['identifier']='geometry.'+alias
        write('geo/carcass/'+alias+'.geo.json',dead)
        for name,clip in animation['animations'].items():
            for channel in clip.get('bones',{}).values():channel.pop('scale',None)
            if name in ['retract','emerge']:
                source=json.loads((A/'animations/bivalve_body.animation.json').read_text())
                clip.setdefault('bones',{})['soft_body']=source['animations'][name]['bones']['soft_body']
            foot=clip.get('bones',{}).get('foot',{})
            foot.pop('rotation',None)
            if 'position' in foot:
                for value in foot['position'].values() if isinstance(foot['position'],dict) else [foot['position']]:value[1]=0
        write('animations/'+alias+'.animation.json',animation)
    print('Native anatomy:', count, 'models plus oyster/urchin atlas aliases; per-face palettes preserved')

if __name__ == '__main__': main()
