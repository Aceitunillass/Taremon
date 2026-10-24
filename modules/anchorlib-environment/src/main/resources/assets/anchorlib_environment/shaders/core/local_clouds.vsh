#version 150
in vec3 Position;
in vec4 Color;
layout(std140) uniform CloudData { vec4 CloudValues[780]; };
uniform int CloudCount;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec4 vertexColor;
void main(){
 int row=Position.y<0.0?CloudCount:int(Position.z)/8;
 vec4 a=CloudValues[row*4],b=CloudValues[row*4+1],c=CloudValues[row*4+2],d=CloudValues[row*4+3];
 vec3 p;
 if(row==CloudCount)p=vec3(Position.x,c.z,Position.z);
 else {
  int ix=int(Position.x),iy=int(Position.y),iz=int(Position.z)%8;
  float x=ix==4?b.x:a[ix];
  float y=iy==0?c.z:iy==1?c.w:d.x;
  float z=iz<3?b[iz+1]:iz==3?c.x:c.y;
  p=vec3(x,y,z);
 }
 gl_Position=ProjMat*ModelViewMat*vec4(p,1.0);
 vertexColor=vec4(Color.rgb,d.y);
}
