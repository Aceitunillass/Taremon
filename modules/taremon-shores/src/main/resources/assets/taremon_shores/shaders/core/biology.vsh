#version 150
#moj_import <fog.glsl>
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float BioTime;
uniform float FlowData[384];
uniform int FogShape;
out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord;
flat out int vegetation;
out float coralBleaching;
vec3 yaw(vec3 p,float angle){float c=cos(angle),s=sin(angle);return vec3(c*p.x-s*p.z,p.y,s*p.x+c*p.z);}
vec3 quarter(vec3 p,int turn){int q=turn&3;if(q==1)return vec3(-p.z,p.y,p.x);if(q==2)return vec3(-p.x,p.y,-p.z);if(q==3)return vec3(p.z,p.y,-p.x);return p;}
void main(){
 int packedPivot=(UV1.x&65535)|((UV1.y&65535)<<16);vec3 pivot=vec3(packedPivot&1023,(packedPivot>>10)&1023,(packedPivot>>20)&1023)/16.0-32.0;
 // Modulo-64 packing keeps 1/16 detail at all Anchor positions; every mesh part lies within 32 blocks of its own pivot.
 pivot+=64.0*floor((Position-pivot+32.0)/64.0);
 int type=int(round(Normal.x*127.0));int phaseCode=int(round(Normal.y*127.0));int action=(packedPivot&(1<<30))!=0?phaseCode/16:-1;bool flowing=(packedPivot&(1<<31))!=0;float phase=action<0?Normal.y*3.14159265:float(phaseCode%16)/15.0*6.2831853-3.14159265,t=BioTime;float pace=action==4?.12:action==5?1.7:action==3?1.2:action==0?.65:1.0,move=action==4?.12:action==3?.3:1.0;vec3 p=Position-pivot;
 coralBleaching=type==0?clamp(Normal.z,0.0,1.0):0.0;
 vegetation=type>=1&&type<=6?1:0;
 if(vegetation==1){int face=type-1;vec3 q=p;if(face==0)q.y=-p.y;if(face==2)q=vec3(p.x,-p.z,p.y);if(face==3)q=vec3(p.x,p.z,p.y);if(face==4)q=vec3(p.y,-p.x,p.z);if(face==5)q=vec3(p.y,p.x,p.z);int region=int(round(Normal.z*127.0));float limitX=region==0?.5:float(((region-1)&3)+1)/8.0,limitZ=region==0?.5:float((((region-1)>>2)&3)+1)/8.0;float h=clamp(q.y,0.0,1.0);q.x+=sin(t*.055+phase)*.09*h*h*clamp((limitX-abs(q.x))/.09,0.0,1.0);q.z+=cos(t*.047+phase)*.065*h*h*clamp((limitZ-abs(q.z))/.065,0.0,1.0);p=q;if(face==0)p.y=-q.y;if(face==2)p=vec3(q.x,q.z,-q.y);if(face==3)p=vec3(q.x,q.z,q.y);if(face==4)p=vec3(-q.y,q.x,q.z);if(face==5)p=vec3(q.y,q.x,q.z);}
 else if(type==7){float a=t*.09*pace+phase,c=cos(a),s=sin(a);vec2 q=p.xy-vec2(.03125);p.xy=vec2(c*q.x-s*q.y,s*q.x+c*q.y)+vec2(.03125);p+=vec3(sin(t*.073*pace+phase)*.075*move,sin(t*.051*pace+phase*1.7)*.06*move+(action==1?sin(t*.11+phase)*.02:0.0),cos(t*.067*pace+phase)*.075*move);}
 else if(type>=109&&type<=120){int face=(type-109)/2;bool healthy=((type-109)%2)==0;vec3 q=p;if(face==0)q.y=-p.y;if(face==2)q=vec3(p.x,-p.z,p.y);if(face==3)q=vec3(p.x,p.z,p.y);if(face==4)q=vec3(p.y,-p.x,p.z);if(face==5)q=vec3(p.y,p.x,p.z);float angle=(healthy?(.25+.65*pow(sin(t*.14+phase),2.0)):(1.25+.20*sin(t*.045+phase)))*sign(q.x);float c=cos(angle),s=sin(angle);q=vec3(q.x*c-q.y*s,q.x*s+q.y*c,q.z);p=q;if(face==0)p.y=-q.y;if(face==2)p=vec3(q.x,q.z,-q.y);if(face==3)p=vec3(q.x,q.z,q.y);if(face==4)p=vec3(-q.y,q.x,q.z);if(face==5)p=vec3(q.y,q.x,q.z);}

 else if(type==97){p+=vec3(sin(t*.073*pace+phase)*.075*move,sin(t*.051*pace+phase*1.7)*.06*move+(action==1?sin(t*.11+phase)*.02:0.0),cos(t*.067*pace+phase)*.075*move);}
 else if(type==96){float a=t*.045+phase,c=cos(a),s=sin(a);vec2 q=p.xy;p.xy=vec2(c*q.x-s*q.y,s*q.x+c*q.y);p+=vec3(sin(t*.043+phase)*.04,sin(t*.051+phase)*.04,cos(t*.047+phase)*.04);}
 else if(type>=8&&type<88){int code=type-8,turn=code/20,variant=code%4,part=(code%20)/4;p=quarter(p,4-turn);float own=phase+pivot.x*1.73+pivot.z*2.19,fast=t*(.45+float(variant)*.06)*pace+own;
  if(part==1)p.x+=sin(fast*1.7)*.025*(action==4?.1:1.0)*sign(p.x);if(part==2){float a=sin(fast)*.7*(action==4?.15:1.0);p.y+=sin(a)*abs(p.x);p.x*=cos(a);}if(part==3){p.y+=sin(fast)*.025*(action==4?.15:1.0)*max(0.0,p.z)*3.0;p.z+=cos(fast)*.025*(action==4?.15:1.0);}if(part==4)p.z+=sin(fast*1.5)*.024*(action==3?1.0:move);
  p=yaw(p,sin(t*.13*pace+own)*.25*move);p.y+=sin(t*.25*pace+own)*.035*move+(action==1?sin(t*.11+own)*.02:0.0);p.z-=pow(.5+.5*sin(fast),4.0)*(action==5?.08:action==3?0.0:.06)*move;p.x+=sin(t*.09*pace+own)*.025*move;if(action==3)p.y+=sin(fast)*.012;p=quarter(p,turn);
  if(Normal.z!=0.0&&!flowing){float pulse=sin(t*.12*pace+phase)*.06*move,a=Normal.z*3.14159265;p.xz+=vec2(cos(a),sin(a))*pulse;}
 }
 else if(type>=88&&type<=95){float own=phase+pivot.x*1.73+pivot.z*2.19,fast=t*(.45+float(type-88)*.02)*pace+own;p=yaw(p,sin(fast*.3)*.15*move);p.x+=sin(fast*.2)*.015*move;p.y+=sin(fast*.55)*.035*move+(action==1?sin(fast*.25)*.02:0.0);p.z-=pow(.5+.5*sin(fast),4.0)*(action==3?0.0:.04)*move;if(action==3)p.y+=sin(fast)*.012;if(Normal.z!=0.0&&!flowing){float pulse=sin(t*.12*pace+phase)*.06*move,a=Normal.z*3.14159265;p.xz+=vec2(cos(a),sin(a))*pulse;}}
 int flow=int(round(Normal.z*127.0))*4;if(flowing)p+=vec3(FlowData[flow],FlowData[flow+1],FlowData[flow+2]);
 vec4 cameraPosition=ModelViewMat*vec4(pivot+p,1.0);gl_Position=ProjMat*cameraPosition;vertexDistance=fog_distance(cameraPosition.xyz,FogShape);texCoord=UV0;
 // Exactly the standard Minecraft lightmap address: block and sky packedPivot components / 16.
 vertexColor=Color*texelFetch(Sampler2,UV2/16,0);if(flowing)vertexColor.a*=FlowData[flow+3];if(type==7)vertexColor.a*=.9+.1*sin(t*.17+phase);
}
