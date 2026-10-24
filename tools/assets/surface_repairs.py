"""Small rig repairs from immutable inputs; run before carcass_detail.py."""
from pathlib import Path
import json, zipfile, math, copy, sys
from PIL import Image
from native_anatomy import face_uv

R = Path(__file__).resolve().parents[2]
A = R / 'modules/taremon-shores/src/main/resources/assets/taremon_shores'
SOURCE = zipfile.ZipFile(R / 'art/reference/surface-repairs.zip')

for path in SOURCE.namelist():
    if not path.startswith('geo/'):
        continue
    if '--jelly-only' in sys.argv and 'cnidarian_jellyfish' not in path:continue
    data = json.loads(SOURCE.read(path))
    geo = data['minecraft:geometry'][0]
    jelly = 'cnidarian_jellyfish' in path
    cucumber = 'sea_cucumber' in path
    star = 'sea_star' in path
    for bone in geo['bones']:
        if cucumber and bone['name'].startswith('oral_tentacle_'):
            index = int(bone['name'].rsplit('_', 1)[1])
            centre = bone['pivot']
            centre[2] -= index / 32
            for cube in bone.get('cubes', []):
                cube['origin'][1] = centre[1] + 1
                cube['origin'][2] = centre[2]
        elif star and bone['name'].startswith('arm_') and not bone['name'].startswith('arm_tip_'):
            for cube in bone.get('cubes', []):cube['size'][2]=5 if cube['size'][2]==6 else cube['size'][2]
        elif not cucumber and 'eye' in bone['name']:
            for cube in bone.get('cubes', []):
                if cube['size'][2] == 0:
                    cube['origin'][2] -= 1 / 16
    if jelly:
        # Historical exports omitted some exterior faces. Restore native-size UV
        # rectangles before removing only interfaces that touch another volume.
        for b in geo['bones']:
            for c in b.get('cubes',[]):
                if not all(v>0 for v in c['size']):continue
                for f,other in [('east','west'),('west','east'),('north','south'),('south','north'),('up','down'),('down','up')]:
                    if f not in c['uv'] and other in c['uv']:c['uv'][f]=copy.deepcopy(c['uv'][other])
        by={b['name']:b for b in geo['bones']}
        for index,b in enumerate(geo['bones']):
            if b.get('parent')!='oral_root' or not b.get('cubes'):continue
            c=b['cubes'][0]
            if c['size'].count(0)!=1:continue
            axis=c['size'].index(0);offset=(index+1)/128
            descendants=[b['name']]
            for child in geo['bones']:
                if child.get('parent') in descendants:descendants.append(child['name'])
            for name in descendants:
                child=by[name];child['pivot'][axis]+=offset
                for cube in child.get('cubes',[]):cube['origin'][axis]+=offset
                if '_curl_' in name and axis==0:
                    rotation=child.get('rotation',[0,0,0]);child['rotation']=[0,0,rotation[0]]
        # Remove duplicate internal interfaces in the transparent bell. Keep the
        # underside membrane; the upper face of its contacting oral pad is hidden.
        bell = next((b for b in geo['bones'] if b['name']=='bell'), None)
        belt = next((b for b in geo['bones'] if b['name']=='belt'), None)
        if bell and belt:
            floor = min(c['origin'][1] for c in bell.get('cubes',[]))
            for c in belt.get('cubes',[]):
                if c['origin'][1]+c['size'][1]==floor:c.get('uv',{}).pop('up',None)
            # Four outer-rim bars overlap the bell along only part of their
            # inner faces; omit those complete internal faces, including corners.
            for c in belt.get('cubes',[]):
                if c['size'][1]!=1:continue
                o=c['origin'];z=c['size']
                if z[2]==1 and z[0]>1:c['uv'].pop('south' if o[2]<0 else 'north',None)
                if z[0]==1 and z[2]>1:c['uv'].pop('west' if o[0]<0 else 'east',None)
            # The cap is inside the main bell's upper face; remove its hidden base.
            for c in bell.get('cubes',[])[1:]:c.get('uv',{}).pop('down',None)
        # One surface per touching volume interface, including the rim corners.
        cubes=[c for b in geo['bones'] if b['name'] in ('bell','belt') for c in b.get('cubes',[])]
        for i,c in enumerate(cubes):
            for other in cubes[i+1:]:
                for axis,low,high in [(0,'east','west'),(1,'down','up'),(2,'north','south')]:
                    for first,second in [(c,other),(other,c)]:
                        if abs(first['origin'][axis]+first['size'][axis]-second['origin'][axis])>1e-8:continue
                        contained=all(first['origin'][k]>=second['origin'][k] and first['origin'][k]+first['size'][k]<=second['origin'][k]+second['size'][k] for k in range(3) if k!=axis)
                        if contained:first.get('uv',{}).pop(high,None)
                        elif all(second['origin'][k]>=first['origin'][k] and second['origin'][k]+second['size'][k]<=first['origin'][k]+first['size'][k] for k in range(3) if k!=axis):second.get('uv',{}).pop(low,None)
        # Separate coincident ribbon planes without changing their native width.
        sheets=[]
        for b in geo['bones']:
            for c in b.get('cubes',[]):
                if c['size'].count(0)!=1:continue
                axis=c['size'].index(0)
                if any(axis==a and abs(c['origin'][axis]-o[axis])<1e-8 and all(min(c['origin'][k]+c['size'][k],o[k]+sz[k])>max(c['origin'][k],o[k]) for k in range(3) if k!=axis) for a,o,sz in sheets):
                    c['origin'][axis]+=1/16
                    b['pivot'][axis]+=1/16
                sheets.append((axis,c['origin'][:],c['size'][:]))
    if 'shore_crab' in path:
        key=Path(path).name.removesuffix('.geo.json')
        for suffix in ['', '_closed']:
            texture=A/'textures/entity'/(key+suffix+'.png')
            if not texture.exists():continue
            im=Image.open(texture).convert('RGBA')
            for b in geo['bones']:
                if 'eye' not in b['name']:continue
                for c in b.get('cubes',[]):
                    for f,uv in face_uv(c).items():
                        x,y=map(int,uv['uv']);w,h=map(int,uv['uv_size'])
                        for yy in range(min(y,y+h),max(y,y+h)):
                            for xx in range(min(x,x+w),max(x,x+w)):
                                q=im.getpixel((xx,yy));im.putpixel((xx,yy),(179,165,137,255) if suffix else (*q[:3],255))
            im.save(texture)
    out = A / path
    out.write_text(json.dumps(data, indent=2) + '\n')
    if cucumber or star:
        (A / path.replace('geo/', 'geo/carcass/', 1)).write_text(json.dumps(data, indent=2) + '\n')
        key = Path(path).name.removesuffix('.geo.json')
        texture = 'textures/entity/' + key + '.png'
        (A / texture.replace('entity/', 'entity/carcass/', 1)).write_bytes(SOURCE.read(texture))

print('Separated oral tentacle roots; opaque eye sheets clear the translucent carapace')

# Pelagic reef juvenile: a tiny opalescent body and six lateral propulsive ribbons and visible organs.
# Deliberately separate from the adult's opaque, symbiont-colored branch modules.
for variant in range(26):
    key=f'reef_echinoderm_baby_p{variant}'
    original=json.loads((A/'animations'/(key+'.animation.json')).read_text())
    bones=[{'name':'root','pivot':[0,0,0]}, {'name':'body','parent':'root','pivot':[0,2,0], 'cubes':[{'origin':[-2,0,-2], 'size':[4,4,4]}]},
           {'name':'organs_digestive','parent':'body','pivot':[0,2,0], 'cubes':[{'origin':[-.5,1,-1],'size':[1,2,2]}]},
           {'name':'organs_lobes','parent':'body','pivot':[0,2,0], 'cubes':[{'origin':[-1.5,1.5,-.5],'size':[1,1,1]},{'origin':[.5,1.5,-.5],'size':[1,1,1]}]}]
    # Three propulsive paddles on each side, hinged at the skin edge. No
    # central crown; each ribbon is one native pixel wide and has no thickness.
    for index,(side,z) in enumerate([(-1,-1.5),(-1,0),(-1,1.5),(1,-1.5),(1,0),(1,1.5)]):
        x=side*2
        bones.append({'name':f'tentacle_{index}','parent':'body','pivot':[x,3,z],'rotation':[0,0,side*12],
                      'cubes':[{'origin':[-5 if side<0 else 2,3,z-.5],'size':[3,0,1]}]})
    texture=Image.new('RGBA',(128,128));u=1;y=1;row=0
    for b in bones:
        for c in b.get('cubes',[]):
            size=c['size'];uv={}
            for f,axes in [('north',(0,1)),('south',(0,1)),('west',(2,1)),('east',(2,1)),('up',(0,2)),('down',(0,2))]:
                w,h=[size[k] for k in axes]
                if not w or not h or 0 in size and f!={0:'west',1:'up',2:'north'}[size.index(0)]:continue
                if u+w>=127:u=1;y+=row+1;row=0
                uv[f]={'uv':[u,y],'uv_size':[w,h]}
                for yy in range(h):
                    for xx in range(w):
                        phase=(xx+yy+variant)%4;colors=[(210,236,245),(219,225,246),(224,242,236),(243,246,251)]
                        rgb=colors[phase];alpha=65 if b['name']=='body' else 160
                        if b['name']=='body' and (xx==0 or yy==0):alpha=105
                        if b['name'].startswith('organs_'):
                            # Sea butterfly digestive core: warm visible tissue,
                            # framed by pale opalescent lobes inside clear skin.
                            rgb=(224+phase*2,145+phase*4,96+phase*5) if b['name']=='organs_digestive' else (193+phase*4,197+phase*3,230+phase*3)
                            alpha=255
                        texture.putpixel((u+xx,y+yy),(*rgb,alpha))
                u+=w+1;row=max(row,h)
            c['uv']=uv
    data={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.reef_echinoderm_baby','texture_width':128,'texture_height':128,'visible_bounds_width':1,'visible_bounds_height':1,'visible_bounds_offset':[0,.125,0]},'bones':bones}]}
    (A/'geo'/(key+'.geo.json')).write_text(json.dumps(data,indent=2)+'\n');texture.save(A/'textures/entity'/(key+'.png'))
    for clipname,clip in original['animations'].items():
        clip['bones']={'body':{'rotation':[0,0,0]}}
        for index in range(6):
            extent=0 if 'death' in clipname else 3 if any(k in clipname for k in ['rest','recover','retract']) else 22 if 'capture' in clipname or 'feeding' in clipname else 32
            side=-1 if index<3 else 1
            clip['bones'][f'tentacle_{index}']={'rotation':{'0.0':[0,0,-side*extent],'0.5':[0,0,side*extent],'1.0':[0,0,-side*extent]}}
        clip['animation_length']=1
    (A/'animations'/(key+'.animation.json')).write_text(json.dumps(original,indent=2)+'\n')
    if variant==0:
        (A/'geo/reef_echinoderm_baby.geo.json').write_text(json.dumps(data,indent=2)+'\n');texture.save(A/'textures/entity/reef_echinoderm_baby.png')
print('Reef juveniles: native tiny opalescent body and six feeding tentacles')
