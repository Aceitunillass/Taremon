#version 150
#moj_import <fog.glsl>
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform ivec3 AnchorBlock;
uniform float FoamTime;
in float vertexDistance;
in vec2 texCoord0;
in vec4 baseColor;
in vec4 lightColor;
in vec3 anchorPosition;
flat in int foamFlags;
out vec4 fragColor;
int hashMod(uint h,uint n){if(h<0x80000000u)return int(h%n);uint remainder=((~h)+1u)%n;return remainder==0u?0:int(n-remainder);}
void main(){
 vec4 material=baseColor;int mode=foamFlags&3;
 if(mode!=0){
  ivec3 block=AnchorBlock+ivec3(floor(anchorPosition));
  ivec2 pixel=block.xz*16;
  if(mode==1)pixel+=ivec2(floor(fract(anchorPosition.xz)*16.0));
  else {int face=foamFlags>>2;if(face==1)pixel.y-=16;if(face==3)pixel.x-=16;}
  uint h=uint(pixel.x)*7349u+uint(pixel.y)*19391u;h^=h>>13;
  float phase=float(hashMod(h,628u))/100.0;
  float pulse=pow(max(0.0,sin(FoamTime*.045+phase)),12.0);
  float amount=.48+.16*float(hashMod(h,7u))/6.0+.20*pulse;
  vec3 white=vec3(.90,.95,.97);if(mode==2)white*=((foamFlags>>2)<2)?.8:.6;
  material.rgb=mix(material.rgb,white,amount);
 }
 vec4 color=texture(Sampler0,texCoord0)*material*lightColor*ColorModulator;
 if(color.a<.1)discard;
 fragColor=linear_fog(color,vertexDistance,FogStart,FogEnd,FogColor);
}
