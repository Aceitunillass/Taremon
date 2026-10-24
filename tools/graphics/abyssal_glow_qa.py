"""Actual Minecraft 1.21.1 translucent / emissive shaders, zero ambient light,
final abyssal meshes and atlases. No graphical Minecraft process or benchmarks.
"""
from pathlib import Path
import ast,json,math,runpy,ctypes as C
import numpy as np
from PIL import Image,ImageDraw,ImageFont
R=Path(__file__).resolve().parents[2];A=R/'modules/taremon-shores/src/main/resources/assets/taremon_shores';O=R/'build/reports/graphics/abyssal-glow/previews';O.mkdir(parents=True,exist_ok=True)
S=runpy.run_path(str(Path(__file__).with_name('native_entity_gl.py')));globals().update({k:S[k] for k in ['gl','I','U','P','F']});font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',18)
ns={'np':np,'math':math,'json':json,'A':A,'O':O,'Image':Image,'ImageDraw':ImageDraw,'ns':S,'font':font}
source=(R/'tools/graphics/model_mesh.py').read_text()
for node in ast.parse(source).body:
 if isinstance(node,ast.FunctionDef) and node.name in ['trans','rotate','sample','mesh']:
  code=ast.get_source_segment(source,node).replace('mats={};faces=[];',"mats={};faces=[];globals()['face_names']=[];").replace('faces.append((q,',"globals()['face_names'].append(name);faces.append((q,")
  exec(compile(code,'actual-mesh','exec'),ns)
def compile_shader(name):
 shaders=[]
 for kind,suffix in [(0x8B31,'vsh'),(0x8B30,'fsh')]:
  source=((A/'shaders/core'/('abyssal_glow.'+suffix)).read_text() if name=='abyssal_glow' else S['assets'].read('assets/minecraft/shaders/core/'+name+'.'+suffix).decode()).replace('#moj_import <fog.glsl>',S['fog']).replace('#moj_import <light.glsl>',S['light']).encode();p=C.c_char_p(source);sh=gl('glCreateShader',U,[U])(kind);gl('glShaderSource',None,[U,I,C.POINTER(C.c_char_p),P])(sh,1,C.byref(p),None);gl('glCompileShader',None,[U])(sh);ok=I();gl('glGetShaderiv',None,[U,U,C.POINTER(I)])(sh,0x8B81,C.byref(ok));assert ok.value;shaders.append(sh)
 pr=gl('glCreateProgram',U,[])()
 for sh in shaders:gl('glAttachShader',None,[U,U])(pr,sh)
 for i,n in enumerate([b'Position',b'Color',b'UV0',b'UV1',b'UV2',b'Normal']):gl('glBindAttribLocation',None,[U,U,C.c_char_p])(pr,i,n)
 gl('glLinkProgram',None,[U])(pr);ok=I();gl('glGetProgramiv',None,[U,U,C.POINTER(I)])(pr,0x8B82,C.byref(ok));assert ok.value
 return pr
programs={name:compile_shader('rendertype_'+name) for name in ['entity_translucent','entity_translucent_emissive']};programs['entity_cutout_no_cull']=S['program'];programs['abyssal_glow']=compile_shader('abyssal_glow')
def bind(name,view,proj,dark,fogEnd):
 pr=programs[name];gl('glUseProgram',None,[U])(pr)
 def loc(n):return S['getuniform'](pr,n.encode())
 for n,m in [('ProjMat',proj),('ModelViewMat',view)]:S['matrix'](loc(n),1,0,np.array(m,dtype=np.float32).T.copy().ctypes.data)
 gl('glUniform4f',None,[I,F,F,F,F])(loc('ColorModulator'),1,1,1,1);S['uni1'](loc('FogStart'),-8*(1.25/96) if dark else 100);S['uni1'](loc('FogEnd'),fogEnd if dark else 1000);S['int1'](loc('FogShape'),0);gl('glUniform4f',None,[I,F,F,F,F])(loc('FogColor'),0,0,0,1)
 for i in [0,1,2]:S['int1'](loc('Sampler'+str(i)),i)
 for n,d in [('Light0_Direction',[.2,1,-.7]),('Light1_Direction',[-.2,1,.7])]:
  v=np.array(d);v=v/np.linalg.norm(v);gl('glUniform3f',None,[I,F,F,F])(loc(n),*v)

def draw_faces(faces,texture):
 tex=S['texture'](0,texture);data=np.zeros(len(faces)*6,S['DT']);idx=0
 for xyz,uv,n in faces:
  n=n/max(1e-9,np.linalg.norm(n))
  for i in [0,1,2,2,3,0]:
   d=data[idx];idx+=1;d['pos']=xyz[i];d['color']=[255]*4;d['uv']=uv[i];d['light']=[240,240];d['normal']=np.round(n*127).astype(np.int8)
 S['upload'](data);S['draw'](4,0,len(data));gl('glDeleteTextures',None,[I,P])(1,C.byref(tex))
def render(model,texkey,dark=False,frame=None,hide_organs=False,distance=None,angle=0,old=False,occluder=False):
 faces=ns['mesh'](model);names=list(ns['face_names']);rot=ns['rotate']([0,math.radians(angle),0])[:3,:3];faces=[((rot@q.T).T,u,rot@n) for q,u,n in faces]
 if hide_organs:faces=[f for f,n in zip(faces,names) if not n.startswith('organs_')]
 pts=np.concatenate([q for q,u,n in faces]);center=(pts.max(0)+pts.min(0))/2;span=max(np.ptp(pts,axis=0))*1.22;direction=np.array([3,2,-5],float);direction/=np.linalg.norm(direction);eye=center+direction*(distance if distance is not None else .65 if dark else 6)
 f=center-eye;f/=np.linalg.norm(f);side=np.cross(f,[0,1,0]);side/=np.linalg.norm(side);up=np.cross(side,f);view=np.eye(4);view[0,:3]=side;view[1,:3]=up;view[2,:3]=-f;view[:3,3]=-view[:3,:3]@eye;h=span/2;proj=np.array([[1/h,0,0,0],[0,1/h,0,0],[0,0,-2/160,0],[0,0,0,1]])
 S['clearcolor'](0,0,0,1) if dark else S['clearcolor'](.09,.16,.20,1);S['clear'](0x4000|0x0100);S['texture'](1,Image.new('RGBA',(16,16),(255,255,255,255)));S['texture'](2,Image.new('RGBA',(16,16),(0,0,0,255) if dark else (255,255,255,255)))
 gl('glBlendFunc',None,[U,U])(0x0302,0x0303);translucent=model.startswith('deep_sea_cucumber');base='entity_translucent' if translucent else 'entity_cutout_no_cull';bind(base,view,proj,dark,1.25);S['enable'](0x0BE2) if translucent else S['disable'](0x0BE2);gl('glDepthMask',None,[U])(1)
 if translucent:faces=sorted(faces,key=lambda x:np.linalg.norm(x[0].mean(0)-eye),reverse=True)
 draw_faces(faces,Image.open(A/'textures/entity'/f'{texkey}.png').convert('RGBA'))
 if occluder:
  c=eye+f*.1;q=np.array([c-side*span+up*span,c+side*span+up*span,c+side*span-up*span,c-side*span-up*span]);draw_faces([(q,[(0,0),(1,0),(1,1),(0,1)],-f)],Image.new('RGBA',(1,1),(0,0,0,255)))
 if frame is not None:
  if not old:gl('glBlendFunc',None,[U,U])(0x0302,1)
  bind('entity_translucent_emissive' if old else 'abyssal_glow',view,proj,dark,1.25);S['enable'](0x0BE2);gl('glDepthMask',None,[U])(0);draw_faces(faces,Image.open(A/'textures/entity'/f'{texkey}_glow_{frame}.png').convert('RGBA'))
 pix=np.empty((512,512,4),np.uint8);S['read'](0,0,512,512,0x1908,0x1401,pix.ctypes.data);gl('glDepthMask',None,[U])(1);return Image.fromarray(pix[::-1,:,:3].copy())

result={'graphical_minecraft_launched':False,'ambient_light':0,'environment_fog_far':1.25,'emission_full_strength_distance':12,'emission_fade_end':32,'checks':[]}
entries=[('deep_hagfish_p0','Deep Hagfish'),('deep_sea_cucumber','Deep-sea Cucumber')]
sheet=Image.new('RGB',(1536,1128),(0,0,0));d=ImageDraw.Draw(sheet)
for row,(model,label) in enumerate(entries):
 old=render(model,model,True,0,distance=4,old=True);near=render(model,model,True,0,distance=4);medium=render(model,model,True,0,distance=12);far=render(model,model,True,0,distance=24);hidden=render(model,model,True,0,distance=4,occluder=True);expired=render(model,model,True,0,distance=40)
 assert np.array(old).max()==0,(model,'old material must reproduce the reported black abyss')
 assert np.array(near).max()>200,(model,'strong emission at 4 blocks')
 assert np.array(medium).max()>180,(model,'emission remains bright at 12 blocks')
 assert np.array(far).max()>50,(model,'emission still visible at 24 blocks')
 assert np.array(hidden).max()==0,(model,'solid depth occluder must hide the light')
 assert np.array(expired).max()==0,(model,'emission must fade out at long distance')
 frames=[render(model,model,True,i,distance=8) for i in range(6)];assert any(np.any(np.array(frames[0])!=np.array(x)) for x in frames[1:])
 frames[0].save(O/(model+'_strong_glow.gif'),save_all=True,append_images=frames[1:],duration=160,loop=0)
 for col,(im,text) in enumerate([(old,'Anterior: 4 bloques'),(medium,'Nuevo: 12 bloques'),(far,'Nuevo: 24 bloques')]):x=col*512;y=row*564;sheet.paste(im,(x,y));d.text((x+10,y+520),label+' / '+text,font=font,fill='white')
 for angle in [0,90,180,270]:assert np.array(render(model,model,True,2,distance=8,angle=angle)).max()>180,(model,angle)
 result['checks'].append({'model':model,'old_max_at_4':int(np.array(old).max()),'new_max_at_4':int(np.array(near).max()),'new_max_at_12':int(np.array(medium).max()),'new_max_at_24':int(np.array(far).max()),'solid_occlusion_passed':True,'fade_at_40_passed':True,'four_angles_passed':True,'six_animated_masks_passed':True})
sheet.save(O/'ABYSSAL_GLOW_BEFORE_AFTER.png');(O.parent/'glow-result.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
