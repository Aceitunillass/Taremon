#version 150
#moj_import <fog.glsl>
#moj_import <light.glsl>
in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV2;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform vec3 CameraRelative;
uniform vec3 AnchorFraction;
out float vertexDistance;
out vec2 texCoord0;
out vec4 baseColor;
out vec4 lightColor;
out vec3 anchorPosition;
flat out int foamFlags;
void main(){
 gl_Position=ProjMat*ModelViewMat*vec4(Position,1.0);
 vertexDistance=fog_distance(Position-CameraRelative,FogShape);
 texCoord0=UV0;baseColor=Color;
 foamFlags=UV2.x>>8;
 lightColor=minecraft_sample_lightmap(Sampler2,ivec2(UV2.x&255,UV2.y));
 anchorPosition=Position+AnchorFraction;
}
