"""Minimal EGL setup for the actual vanilla entity shader; no client process.\nSet TAREMON_MINECRAFT_CLIENT_JAR to the 1.21.1 client/resources JAR.\n"""
import ctypes as C,ctypes.util,json,math,zipfile,os,hashlib,time
import numpy as np
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
BASE=Path(__file__).resolve().parent
PROJECT=BASE.parents[1]
client=Path(os.environ["TAREMON_MINECRAFT_CLIENT_JAR"])
assets=zipfile.ZipFile(client)
E=C.CDLL(ctypes.util.find_library('EGL'));G=C.CDLL(ctypes.util.find_library('GL'))
def bind(lib,n,ret,args):
 f=getattr(lib,n);f.restype=ret;f.argtypes=args;return f
P=C.c_void_p;I=C.c_int;U=C.c_uint;F=C.c_float
getproc=bind(E,'eglGetProcAddress',P,[C.c_char_p])
platform=C.CFUNCTYPE(P,U,P,C.POINTER(I))(getproc(b'eglGetPlatformDisplayEXT'))
display=platform(0x31DD,None,None)
major=I();minor=I();assert bind(E,'eglInitialize',U,[P,C.POINTER(I),C.POINTER(I)])(display,C.byref(major),C.byref(minor))
assert bind(E,'eglBindAPI',U,[U])(0x30A2)
attrs=(I*15)(0x3033,1,0x3040,8,0x3024,8,0x3023,8,0x3022,8,0x3021,8,0x3025,24,0x3038)
config=P();count=I();assert bind(E,'eglChooseConfig',U,[P,C.POINTER(I),C.POINTER(P),I,C.POINTER(I)])(display,attrs,C.byref(config),1,C.byref(count)) and count.value
context=bind(E,'eglCreateContext',P,[P,P,P,C.POINTER(I)])(display,config,None,(I*7)(0x3098,3,0x30FB,2,0x30FD,1,0x3038))
surface=bind(E,'eglCreatePbufferSurface',P,[P,P,C.POINTER(I)])(display,config,(I*5)(0x3057,512,0x3056,512,0x3038))
assert context and surface and bind(E,'eglMakeCurrent',U,[P,P,P,P])(display,surface,surface,context)
def gl(n,ret,args):return bind(G,n,ret,args)
getstring=gl('glGetString',C.c_char_p,[U]);print('OpenGL:',getstring(0x1F02).decode(),'renderer:',getstring(0x1F01).decode())
fog=assets.read('assets/minecraft/shaders/include/fog.glsl').decode().replace('#version 150','')
light=assets.read('assets/minecraft/shaders/include/light.glsl').decode().replace('#version 150','')
shader=os.environ.get('TAREMON_ENTITY_SHADER','rendertype_entity_cutout_no_cull')
assert shader in ['rendertype_entity_cutout_no_cull','rendertype_entity_translucent']
sources=[assets.read('assets/minecraft/shaders/core/'+shader+'.'+suffix).decode().replace('#moj_import <fog.glsl>',fog).replace('#moj_import <light.glsl>',light).encode() for suffix in ['vsh','fsh']]
shaders=[]
for kind,source in zip([0x8B31,0x8B30],sources):
 sh=gl('glCreateShader',U,[U])(kind);p=C.c_char_p(source);gl('glShaderSource',None,[U,I,C.POINTER(C.c_char_p),P])(sh,1,C.byref(p),None);gl('glCompileShader',None,[U])(sh)
 ok=I();gl('glGetShaderiv',None,[U,U,C.POINTER(I)])(sh,0x8B81,C.byref(ok));log=C.create_string_buffer(8192);gl('glGetShaderInfoLog',None,[U,I,P,P])(sh,8192,None,log);assert ok.value,log.value;shaders.append(sh)
program=gl('glCreateProgram',U,[])()
for sh in shaders:gl('glAttachShader',None,[U,U])(program,sh)
for index,name in enumerate([b'Position',b'Color',b'UV0',b'UV1',b'UV2',b'Normal']):gl('glBindAttribLocation',None,[U,U,C.c_char_p])(program,index,name)
varyings=(C.c_char_p*1)(b'gl_Position');gl('glTransformFeedbackVaryings',None,[U,I,C.POINTER(C.c_char_p),U])(program,1,varyings,0x8C8C)
gl('glLinkProgram',None,[U])(program);ok=I();gl('glGetProgramiv',None,[U,U,C.POINTER(I)])(program,0x8B82,C.byref(ok));log=C.create_string_buffer(8192);gl('glGetProgramInfoLog',None,[U,I,P,P])(program,8192,None,log);assert ok.value,log.value
gl('glUseProgram',None,[U])(program)
getuniform=gl('glGetUniformLocation',I,[U,C.c_char_p]);matrix=gl('glUniformMatrix4fv',None,[I,I,U,P]);uni1=gl('glUniform1f',None,[I,F]);int1=gl('glUniform1i',None,[I,I])
def uniform(name,m):matrix(getuniform(program,name),1,0,np.array(m,dtype=np.float32).T.copy().ctypes.data)
uniform(b'ProjMat',np.eye(4));uniform(b'ModelViewMat',np.eye(4))
gl('glUniform4f',None,[I,F,F,F,F])(getuniform(program,b'ColorModulator'),1,1,1,1)
uni1(getuniform(program,b'FogStart'),100);uni1(getuniform(program,b'FogEnd'),1000);int1(getuniform(program,b'FogShape'),0)
gl('glUniform4f',None,[I,F,F,F,F])(getuniform(program,b'FogColor'),.08,.15,.18,0)
vao=U();vbo=U();gl('glGenVertexArrays',None,[I,C.POINTER(U)])(1,C.byref(vao));gl('glBindVertexArray',None,[U])(vao);gl('glGenBuffers',None,[I,C.POINTER(U)])(1,C.byref(vbo));gl('glBindBuffer',None,[U,U])(0x8892,vbo)
for index,size,typ,normalized,offset in [(0,3,0x1406,0,0),(1,4,0x1401,1,12),(2,2,0x1406,0,16),(5,3,0x1400,1,32)]:
 gl('glEnableVertexAttribArray',None,[U])(index);gl('glVertexAttribPointer',None,[U,I,U,U,I,P])(index,size,typ,normalized,36,P(offset))
for index,offset in [(3,24),(4,28)]:
 gl('glEnableVertexAttribArray',None,[U])(index);gl('glVertexAttribIPointer',None,[U,I,U,I,P])(index,2,0x1402,36,P(offset))
enable=gl('glEnable',None,[U]);disable=gl('glDisable',None,[U]);enable(0x0BE2);gl('glBlendFunc',None,[U,U])(0x0302,0x0303);disable(0x0B44);gl('glDepthFunc',None,[U])(0x0203);gl('glDepthMask',None,[U])(0)
gl('glViewport',None,[I,I,I,I])(0,0,512,512)
clearcolor=gl('glClearColor',None,[F,F,F,F]);clear=gl('glClear',None,[U]);draw=gl('glDrawArrays',None,[U,I,I]);read=gl('glReadPixels',None,[I,I,I,I,U,U,P]);finish=gl('glFinish',None,[])
def texture(unit, pixels):
 t=U();gl('glGenTextures',None,[I,C.POINTER(U)])(1,C.byref(t));gl('glActiveTexture',None,[U])(0x84C0+unit);gl('glBindTexture',None,[U,U])(0x0DE1,t);gl('glTexParameteri',None,[U,U,I])(0x0DE1,0x2801,0x2600);gl('glTexParameteri',None,[U,U,I])(0x0DE1,0x2800,0x2600);gl('glTexParameteri',None,[U,U,I])(0x0DE1,0x2802,0x812F);gl('glTexParameteri',None,[U,U,I])(0x0DE1,0x2803,0x812F);a=np.asarray(pixels,dtype=np.uint8).copy();gl('glTexImage2D',None,[U,I,I,I,I,I,U,U,P])(0x0DE1,0,0x1908,a.shape[1],a.shape[0],0,0x1908,0x1401,a.ctypes.data);return t

DT=np.dtype([('pos','<f4',3),('color','u1',4),('uv','<f4',2),('pivot','<i2',2),('light','<i2',2),('normal','i1',3),('pad','u1')]);assert DT.itemsize==36
def upload(a):gl('glBindBuffer',None,[U,U])(0x8892,vbo);gl('glBufferData',None,[U,C.c_ssize_t,P,U])(0x8892,a.nbytes,a.ctypes.data,0x88E8)
for unit in [1,2]:
 texture(unit,Image.new('RGBA',(16,16),(255,255,255,255)));int1(getuniform(program,('Sampler'+str(unit)).encode()),unit)
int1(getuniform(program,b'Sampler0'),0)
for name,direction in [('Light0_Direction',[.2,1,-.7]),('Light1_Direction',[-.2,1,.7])]:
 d=np.array(direction);d=d/np.linalg.norm(d);gl('glUniform3f',None,[I,F,F,F])(getuniform(program,name.encode()),*d)
enable(0x0B71);disable(0x0B44);disable(0x0BE2);gl('glDepthMask',None,[U])(1)
