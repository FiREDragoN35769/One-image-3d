package com.nate.oneimage3d;

import java.nio.*;
import java.util.*;

/** Geometry, camera and sampling conventions for the published InstantHMR fit graph. */
final class HumanGeometry {
 static final int INPUT=288, VERTICES=18439, TRIANGLES=36874;
 static final class Crop {
  final float[] box,cliff,cam;
  Crop(float[] box,float[] cliff,float[] cam){this.box=box;this.cliff=cliff;this.cam=cam;}
 }
 // See InstantHMR inference.py: detector box -> GT box -> fit crop (0.9)
 // then 1.2x square and a CLIFF camera conditioning vector.
 static Crop crop(PhotoProjection.Photo photo){
  int w=photo.w,h=photo.h;
  float x1=photo.l,y1=photo.t,x2=photo.r+1f,y2=photo.b+1f;
  if(w<2||h<2||x2-x1<8||y2-y1<8)throw new IllegalArgumentException("Choose a larger, complete person.");
  float cx=(x1+x2)*.5f,cy=(y1+y2)*.5f;
  float size=Math.max(x2-x1,y2-y1)*(.9f/.866f),focal=1.05f*(float)Math.hypot(w,h);
  float side=1.2f*size;
  int l=(int)Math.floor(cx-side*.5f),t=(int)Math.floor(cy-side*.5f);
  int r=(int)Math.ceil(cx+side*.5f),b=(int)Math.ceil(cy+side*.5f);
  return new Crop(new float[]{l,t,r-l,b-t},new float[]{(float)Math.atan((cx-w*.5f)/focal),(float)Math.atan((cy-h*.5f)/focal),size/focal},new float[]{focal,w*.5f,h*.5f});
 }
 static byte[] rgbCrop(PhotoProjection.Photo p,Crop c,MeshCore.Cancel ca)throws InterruptedException{
  byte[] out=new byte[INPUT*INPUT*3];float sx=c.box[2]/INPUT,sy=c.box[3]/INPUT;
  for(int y=0;y<INPUT;y++){
   MeshCore.check(ca);float py=c.box[1]+(y+.5f)*sy-.5f;
   for(int x=0;x<INPUT;x++){
    float px=c.box[0]+(x+.5f)*sx-.5f;int i=(y*INPUT+x)*3;
    int bx=(int)Math.floor(px),by=(int)Math.floor(py);float u=px-bx,v=py-by;
    for(int k=0;k<3;k++){
     int shift=16-k*8;
     float a=channel(p,bx,by,shift),b=channel(p,bx+1,by,shift),d=channel(p,bx,by+1,shift),e=channel(p,bx+1,by+1,shift);
     out[i+k]=(byte)Math.round(PhotoProjection.mix(PhotoProjection.mix(a,b,u),PhotoProjection.mix(d,e,u),v));
    }
   }
  }
  return out;
 }
 static float channel(PhotoProjection.Photo p,int x,int y,int shift){
  if(x<0||x>=p.w||y<0||y>=p.h)return 0;int argb=p.rgb[y*p.w+x];
  return ((argb>>shift)&255)*((argb>>>24)/255f);
 }
 static int[] faces(String encoded,int vertexCount){
  if(encoded==null||encoded.isEmpty())throw new IllegalArgumentException("MHR mesh connectivity missing.");
  byte[] raw=Base64.getDecoder().decode(encoded);
  if(raw.length%12!=0||raw.length==0)throw new IllegalArgumentException("Invalid MHR triangle data.");
  int[] f=new int[raw.length/4];ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(f);
  for(int i=0;i<f.length;i+=3){
   int a=f[i],b=f[i+1],c=f[i+2];
   if(a<0||b<0||c<0||a>=vertexCount||b>=vertexCount||c>=vertexCount||a==b||b==c||a==c)throw new IllegalArgumentException("Invalid MHR triangle index.");
  }
  return f;
 }
 /** Camera axes (right, down, forward) -> app axes (front, right, up).
  * This rotation has determinant +1 and preserves original face winding and metres. */
 static MeshCore.Mesh mesh(float[] xyz,int[] f){
  if(xyz.length<9||xyz.length%3!=0||f.length<3||f.length%3!=0)throw new IllegalArgumentException("Invalid body output.");
  float[] p=new float[xyz.length],c=new float[xyz.length];
  for(int i=0;i<xyz.length;i+=3){
   for(int k=0;k<3;k++)if(!Float.isFinite(xyz[i+k]))throw new IllegalArgumentException("Non-finite body coordinates.");
   p[i]=-xyz[i+2];p[i+1]=xyz[i];p[i+2]=-xyz[i+1];
   c[i]=.65f;c[i+1]=.69f;c[i+2]=.67f;
  }
  for(int ix:f)if(ix<0||ix>=xyz.length/3)throw new IllegalArgumentException("Invalid body connectivity.");
  MeshCore.Mesh m=new MeshCore.Mesh(p,MeshCore.normals(p,f),c,f);
  m.geometryMode="InstantHMR MHR body mesh";
  return m;
 }
 /** Optional, deliberately front-only vertex color, using inferred perspective
  * camera and occlusion. Does not generate a back texture or alter the mesh. */
 static int project(MeshCore.Mesh m,float[] xyz,float[] trans,PhotoProjection.Photo p,Crop crop,MeshCore.Cancel ca)throws InterruptedException{
  m.confidence=new float[xyz.length/3];m.photoX=new float[xyz.length/3];m.photoY=new float[xyz.length/3];
  if(trans.length!=3||!Float.isFinite(trans[2])||trans[2]<=0)return 0;
  final int s=384,n=xyz.length/3;float scale=(s-1f)/Math.max(p.w-1,p.h-1),f=crop.cam[0];
  float[] px=new float[n],py=new float[n],inv=new float[n],depth=new float[s*s];
  for(int i=0;i<n;i++){
   if(i%2048==0)MeshCore.check(ca);int j=3*i;
   float z=xyz[j+2]+trans[2];if(z<=.05f)continue;
   inv[i]=1/z;px[i]=(crop.cam[1]+f*(xyz[j]+trans[0])*inv[i])*scale;py[i]=(crop.cam[2]+f*(xyz[j+1]+trans[1])*inv[i])*scale;
  }
  for(int i=0;i<m.ix.length;i+=3){
   if(i%12288==0)MeshCore.check(ca);int a=m.ix[i],b=m.ix[i+1],c=m.ix[i+2];
   if(inv[a]==0||inv[b]==0||inv[c]==0)continue;
   float d=(py[b]-py[c])*(px[a]-px[c])+(px[c]-px[b])*(py[a]-py[c]);if(Math.abs(d)<1e-7f)continue;
   int l=Math.max(0,(int)Math.floor(Math.min(px[a],Math.min(px[b],px[c])))),r=Math.min(s-1,(int)Math.ceil(Math.max(px[a],Math.max(px[b],px[c])))),t=Math.max(0,(int)Math.floor(Math.min(py[a],Math.min(py[b],py[c])))),bottom=Math.min(s-1,(int)Math.ceil(Math.max(py[a],Math.max(py[b],py[c]))));
   for(int y=t;y<=bottom;y++)for(int x=l;x<=r;x++){
    float u=((py[b]-py[c])*(x-px[c])+(px[c]-px[b])*(y-py[c]))/d,v=((py[c]-py[a])*(x-px[c])+(px[a]-px[c])*(y-py[c]))/d,w=1-u-v;
    if(u>=-.0001f&&v>=-.0001f&&w>=-.0001f)depth[y*s+x]=Math.max(depth[y*s+x],u*inv[a]+v*inv[b]+w*inv[c]);
   }
  }
  int colored=0;
  for(int i=0;i<n;i++){
   if(i%2048==0)MeshCore.check(ca);if(inv[i]<=0)continue;int j=i*3,x=Math.round(px[i]),y=Math.round(py[i]);
   if(x<0||x>=s||y<0||y>=s)continue;
   float z=1/inv[i],front=depth[y*s+x];if(front<=0||z-1/front>.027f)continue;
   float vx=xyz[j]+trans[0],vy=xyz[j+1]+trans[1];
   float facing=(m.n[j]*z-m.n[j+1]*vx+m.n[j+2]*vy)/(float)Math.sqrt(vx*vx+vy*vy+z*z);
   float sx=px[i]/scale,sy=py[i]/scale;
   float weight=PhotoProjection.smooth((facing-.17f)/.45f)*PhotoProjection.smooth((p.alpha(sx,sy)-.65f)/.30f);
   if(weight<.08f)continue;
   m.confidence[i]=weight;m.photoX[i]=sx;m.photoY[i]=sy;
   for(int k=0;k<3;k++)m.c[j+k]=p.color(sx,sy,16-k*8);
   colored++;
  }
  return colored;
 }
}
