"""Geometric evidence for quantized solid edges, never blanket z-fighting tolerance."""
import numpy as np
def pixel_faces(faces,center,span,pixel,metadata):
 eye=center+np.array([3,2,-5]);forward=center-eye;forward/=np.linalg.norm(forward);right=np.cross(forward,[0,1,0]);right/=np.linalg.norm(right);up=np.cross(right,forward);hits=[];px=np.array([pixel[1]+.5,pixel[0]+.5]);h=span/2
 for index,(q,uv,n) in enumerate(faces):
  screen=np.column_stack([256+256*((q-center)@right)/h,256-256*((q-center)@up)/h]);z=(q-eye)@forward
  for ids in [[0,1,2],[0,2,3]]:
   v=screen[ids];t=z[ids];matrix=np.column_stack([v[0]-v[2],v[1]-v[2]])
   if abs(np.linalg.det(matrix))<1e-10:continue
   a,b=np.linalg.solve(matrix,px-v[2]);c=1-a-b
   if min(a,b,c)<-.002:continue
   distance=min(float(np.linalg.norm(px-(screen[k]+np.clip(np.dot(px-screen[k],screen[(k+1)%4]-screen[k])/max(1e-15,np.dot(screen[(k+1)%4]-screen[k],screen[(k+1)%4]-screen[k])),0,1)*(screen[(k+1)%4]-screen[k])))) for k in range(4))
   hits.append((float(a*t[0]+b*t[1]+c*t[2]),index,distance));break
 if not hits:return []
 near=min(z for z,i,e in hits);return [(metadata[i],z-near,faces[i][2].tolist(),e) for z,i,e in hits if z-near<1e-4]
