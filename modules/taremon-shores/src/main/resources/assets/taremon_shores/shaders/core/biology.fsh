#version 150
#moj_import <fog.glsl>
in vec4 vertexColor;
in vec2 texCoord;
flat in int vegetation;
in float coralBleaching;
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
in float vertexDistance;
out vec4 fragColor;
void main(){vec4 tex=texture(Sampler0,texCoord);if(tex.a<.1)discard;
 // Keep vanilla seagrass detail, but allow healthy green to become ochre/brown continuously.
 if(vegetation==1)tex.rgb=vec3(clamp(dot(tex.rgb,vec3(.2126,.7152,.0722))*1.55,0.0,1.0));
 // Pale living skeleton retains the original coral texture detail.
 tex.rgb=mix(tex.rgb,vec3(.88+.12*dot(tex.rgb,vec3(.2126,.7152,.0722))),coralBleaching);
 fragColor=linear_fog(tex*vertexColor*ColorModulator,vertexDistance,FogStart,FogEnd,FogColor);
}
