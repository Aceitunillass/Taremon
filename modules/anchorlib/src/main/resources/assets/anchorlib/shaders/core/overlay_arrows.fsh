#version 150
uniform float ArrowTime;
uniform vec4 ColorModulator;
in vec4 vertexColor;
in vec2 texCoord;
out vec4 fragColor;
void main(){vec4 color=vertexColor*ColorModulator;if(texCoord.x>=0.0){float phase=fract(texCoord.x-ArrowTime*(.025+.035*texCoord.y));if(phase<.23)discard;color.rgb*=.80+.20*smoothstep(.23,.85,phase);}fragColor=color;}
