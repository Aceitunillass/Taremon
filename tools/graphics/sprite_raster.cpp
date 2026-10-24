// Offline portrait renderer. Never linked into the mod or run by Minecraft.
#include <vector>
#include <algorithm>
#include <cmath>
#include <cstdint>
struct Hit{double depth,c[4];int face;};
struct Canvas{std::vector<Hit> p[1024];int face=0;};
extern "C" {
void* raster_create(){return new Canvas;}
void raster_add(void* context,int count,const double* q,const double* uv,const double* normals,const double* pixels,int height,int width,const double* tint,const double* view,const double* right,const double* up,const double* center,double scale){
 auto& ctx=*(Canvas*)context;const double light[3]={-.2491364395612199,.8304547985373997,-.4982728791224398};
 for(int f=0;f<count;f++){
  ++ctx.face;double sx[4],sy[4],depth[4];
  for(int i=0;i<4;i++){double x=0,y=0,z=0;for(int k=0;k<3;k++){x+=q[f*12+i*3+k]*right[k];y+=q[f*12+i*3+k]*up[k];z+=q[f*12+i*3+k]*view[k];}sx[i]=(x-center[0])*scale+15.5;sy[i]=15.5-(y-center[1])*scale;depth[i]=z;}
  double norm=0,dot=0;for(int k=0;k<3;k++){norm+=normals[f*3+k]*normals[f*3+k];dot+=normals[f*3+k]*light[k];}double shade=.72+.28*std::max(0.,dot/std::max(1e-9,std::sqrt(norm)));
  for(int t=0;t<2;t++){
   int ia=0,ib=t?2:1,ic=t?3:2;double ax=sx[ia],ay=sy[ia],bx=sx[ib]-ax,by=sy[ib]-ay,cx=sx[ic]-ax,cy=sy[ic]-ay,cross=bx*cy-by*cx;if(std::abs(cross)<1e-9)continue;
   int x0=std::max(0,(int)std::floor(std::min({sx[ia],sx[ib],sx[ic]}))),x1=std::min(31,(int)std::ceil(std::max({sx[ia],sx[ib],sx[ic]})));
   int y0=std::max(0,(int)std::floor(std::min({sy[ia],sy[ib],sy[ic]}))),y1=std::min(31,(int)std::ceil(std::max({sy[ia],sy[ib],sy[ic]})));
   for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){
    double px=x+.5-ax,py=y+.5-ay,v=(px*cy-py*cx)/cross,w=(bx*py-by*px)/cross,a=1-v-w;if(std::min({a,v,w})< -1e-7)continue;
    auto& hits=ctx.p[y*32+x];if(!hits.empty()&&hits.back().face==ctx.face)continue;
    int tx=(int)std::floor((a*uv[f*8+ia*2]+v*uv[f*8+ib*2]+w*uv[f*8+ic*2])*width),ty=(int)std::floor((a*uv[f*8+ia*2+1]+v*uv[f*8+ib*2+1]+w*uv[f*8+ic*2+1])*height);tx=(tx%width+width)%width;ty=(ty%height+height)%height;
    Hit h;h.face=ctx.face;h.depth=a*depth[ia]+v*depth[ib]+w*depth[ic];for(int k=0;k<4;k++)h.c[k]=pixels[(ty*width+tx)*4+k]*tint[k];if(h.c[3]<.03)continue;for(int k=0;k<3;k++)h.c[k]*=shade;h.c[3]=std::max(.60,h.c[3]);hits.push_back(h);
   }
  }
 }
}
void raster_finish(void* context,unsigned char* out,double* front){auto* ctx=(Canvas*)context;for(int i=0;i<1024;i++){auto& hits=ctx->p[i];std::stable_sort(hits.begin(),hits.end(),[](const Hit&a,const Hit&b){return a.depth<b.depth;});double rgb[3]={0,0,0},alpha=0;front[i]=hits.empty()?-1e9:hits.back().depth;for(auto& h:hits){for(int k=0;k<3;k++)rgb[k]=h.c[k]*h.c[3]+rgb[k]*(1-h.c[3]);alpha=h.c[3]+alpha*(1-h.c[3]);}if(alpha>0){for(int k=0;k<3;k++)out[i*4+k]=(unsigned char)std::clamp(rgb[k]/alpha*255.,0.,255.);out[i*4+3]=(unsigned char)std::nearbyint(alpha*255);}}delete ctx;}
}
