package com.nate.oneimage3d;
import java.util.*;

/** Shared-cell dual surface extraction. One vertex per intersected cell, projected back
 * toward the trilinear iso-surface; adaptive quad diagonals avoid tetrahedral slivers. */
final class SurfaceNets {
 static final int[][] EDGES={{0,1},{1,2},{2,3},{3,0},{4,5},{5,6},{6,7},{7,4},{0,4},{1,5},{2,6},{3,7}};
 static MeshCore.Mesh extract(float[] field,int size,MeshCore.Progress progress,MeshCore.Cancel cancel)throws InterruptedException{
  int n=size-1;float step=2*MeshCore.R/n;int[] ids=new int[n*n*n];Arrays.fill(ids,-1);
  MeshCore.F pos=new MeshCore.F();MeshCore.I triangles=new MeshCore.I();float[] v=new float[8];float[] q=new float[3];
  for(int z=0;z<n;z++){MeshCore.check(cancel);if(z%12==0)progress.update("Building even surface cells "+100*z/n+"%");
   for(int y=0;y<n;y++)for(int x=0;x<n;x++){
    int mask=0;for(int k=0;k<8;k++){int[] o=MeshCore.O[k];v[k]=field[((z+o[2])*size+y+o[1])*size+x+o[0]]-MeshCore.ISO;if(v[k]>=0)mask|=1<<k;}
    if(mask==0||mask==255)continue;
    float px=0,py=0,pz=0;int count=0;
    for(int[] e:EDGES){int a=e[0],b=e[1];if((v[a]>=0)==(v[b]>=0))continue;float u=PhotoProjection.clamp(v[a]/(v[a]-v[b]),0,1);
     px+=MeshCore.O[a][0]+u*(MeshCore.O[b][0]-MeshCore.O[a][0]);py+=MeshCore.O[a][1]+u*(MeshCore.O[b][1]-MeshCore.O[a][1]);pz+=MeshCore.O[a][2]+u*(MeshCore.O[b][2]-MeshCore.O[a][2]);count++;}
    if(count==0)continue;q[0]=px/count;q[1]=py/count;q[2]=pz/count;project(v,q);
    if(pos.z>3000000)return null;
    ids[(z*n+y)*n+x]=pos.z/3;pos.add(-MeshCore.R+(x+q[0])*step);pos.add(-MeshCore.R+(y+q[1])*step);pos.add(-MeshCore.R+(z+q[2])*step);
   }
  }
  for(int z=0;z<size;z++){MeshCore.check(cancel);if(z%12==0)progress.update("Connecting surface cells "+100*z/size+"%");
   for(int y=0;y<size;y++)for(int x=0;x<size;x++){
    int p=(z*size+y)*size+x;boolean inside=field[p]>=MeshCore.ISO;
    if(x<n&&y>0&&y<n&&z>0&&z<n&&inside!=(field[p+1]>=MeshCore.ISO))
     quad(ids[cell(n,x,y-1,z-1)],ids[cell(n,x,y,z-1)],ids[cell(n,x,y,z)],ids[cell(n,x,y-1,z)],inside,pos,triangles);
    if(y<n&&x>0&&x<n&&z>0&&z<n&&inside!=(field[p+size]>=MeshCore.ISO))
     quad(ids[cell(n,x-1,y,z-1)],ids[cell(n,x-1,y,z)],ids[cell(n,x,y,z)],ids[cell(n,x,y,z-1)],inside,pos,triangles);
    if(z<n&&x>0&&x<n&&y>0&&y<n&&inside!=(field[p+size*size]>=MeshCore.ISO))
     quad(ids[cell(n,x-1,y-1,z)],ids[cell(n,x,y-1,z)],ids[cell(n,x,y,z)],ids[cell(n,x-1,y,z)],inside,pos,triangles);
   }
  }
  if(triangles.z==0)return null;
  float[] p=pos.array();int[] ix=triangles.array();
  // Ambiguous dual cells can produce nonmanifold connectivity. Refuse this surface
  // and let the robust older extractor handle it rather than losing small features.
  progress.update("Checking surface topology…");
  if(!closedManifold(p,ix,cancel))return null;
  return new MeshCore.Mesh(p,MeshCore.normals(p,ix),new float[p.length],ix);
 }
 static int cell(int n,int x,int y,int z){return (z*n+y)*n+x;}
 static float dist2(float[] p,int a,int b){float x=p[3*a]-p[3*b],y=p[3*a+1]-p[3*b+1],z=p[3*a+2]-p[3*b+2];return x*x+y*y+z*z;}
 static void quad(int a,int b,int c,int d,boolean forward,MeshCore.F p,MeshCore.I tris){
  if(a<0||b<0||c<0||d<0)return;if(!forward){int tmp=b;b=d;d=tmp;}
  if(dist2(p.a,a,c)<dist2(p.a,b,d)){face(a,b,c,tris);face(a,c,d,tris);}else{face(a,b,d,tris);face(b,c,d,tris);}
 }
 static void face(int a,int b,int c,MeshCore.I tris){if(a!=b&&b!=c&&c!=a){tris.add(a);tris.add(b);tris.add(c);}}
 /** Project the averaged edge crossings a bounded distance to the interpolated surface. */
 static void project(float[] v,float[] q){
  for(int k=0;k<2;k++){
   float x=q[0],y=q[1],z=q[2],f=0,gx=0,gy=0,gz=0;
   for(int i=0;i<8;i++){int[] a=MeshCore.O[i];float wx=a[0]==0?1-x:x,wy=a[1]==0?1-y:y,wz=a[2]==0?1-z:z;
    f+=v[i]*wx*wy*wz;gx+=v[i]*(a[0]==0?-1:1)*wy*wz;gy+=v[i]*(a[1]==0?-1:1)*wx*wz;gz+=v[i]*(a[2]==0?-1:1)*wx*wy;}
   float gg=gx*gx+gy*gy+gz*gz;if(gg<1e-7f)break;
   float scale=PhotoProjection.clamp(f/gg,-.2f,.2f);
   q[0]=PhotoProjection.clamp(x-scale*gx,.025f,.975f);q[1]=PhotoProjection.clamp(y-scale*gy,.025f,.975f);q[2]=PhotoProjection.clamp(z-scale*gz,.025f,.975f);
  }
 }
 static boolean closedManifold(float[] p,int[] ix,MeshCore.Cancel cancel)throws InterruptedException{
  HashMap<Long,Integer> edges=new HashMap<>();
  for(int i=0;i<ix.length;i+=3){if(i%24576==0)MeshCore.check(cancel);
   int a=ix[i],b=ix[i+1],c=ix[i+2];float[] cross=MeshCore.cross(p,a*3,b*3,c*3);
   if(cross[0]*cross[0]+cross[1]*cross[1]+cross[2]*cross[2]<1e-18f)return false;
   for(int k=0;k<3;k++){int u=ix[i+k],v=ix[i+(k+1)%3];long key=((long)Math.min(u,v)<<32)|(Math.max(u,v)&0xffffffffL);
    int old=edges.getOrDefault(key,0),direction=u<v?1:-1;
    if(old==0)edges.put(key,direction);else if(old==-direction)edges.put(key,2);else return false;}
  }
  for(int n:edges.values())if(n!=2)return false;return true;
 }
 // Resolve only uncertain checkerboard faces. Dual vertices are ambiguous when a
 // grid face alternates inside/outside signs; modify the least confident sample.
 // Work on a private copy and discard it if topology remains invalid.
 static int disambiguate(float[] d,int s,MeshCore.Cancel ca)throws InterruptedException{
  int ss=s*s,changed=0;
  for(int pass=0;pass<3;pass++){int edits=0;
   for(int z=0;z<s;z++){MeshCore.check(ca);for(int y=0;y<s;y++)for(int x=0;x<s;x++){
    int i=(z*s+y)*s+x;
    if(x+1<s&&y+1<s)edits+=fixFace(d,i,i+1,i+1+s,i+s);
    if(x+1<s&&z+1<s)edits+=fixFace(d,i,i+1,i+1+ss,i+ss);
    if(y+1<s&&z+1<s)edits+=fixFace(d,i,i+s,i+s+ss,i+ss);
   }}
   changed+=edits;if(edits==0)break;
  }return changed;
 }
 static int fixFace(float[] d,int a,int b,int c,int e){
  boolean x=d[a]>=MeshCore.ISO,y=d[b]>=MeshCore.ISO;
  if(x==y||x!=(d[c]>=MeshCore.ISO)||y!=(d[e]>=MeshCore.ISO))return 0;
  int q=a;float best=Math.abs(d[a]-MeshCore.ISO);
  if(Math.abs(d[b]-MeshCore.ISO)<best){q=b;best=Math.abs(d[b]-MeshCore.ISO);}
  if(Math.abs(d[c]-MeshCore.ISO)<best){q=c;best=Math.abs(d[c]-MeshCore.ISO);}
  if(Math.abs(d[e]-MeshCore.ISO)<best){q=e;best=Math.abs(d[e]-MeshCore.ISO);}
  if(best>.32f)return 0;d[q]=MeshCore.ISO+(d[q]>=MeshCore.ISO?-.035f:.035f);return 1;
 }
 static MeshCore.Mesh build(float[] d,int s,boolean enabled,MeshCore.Progress progress,MeshCore.Cancel cancel)throws InterruptedException{
  if(enabled){MeshCore.Mesh result=extract(d,s,progress,cancel);if(result!=null)return result;
   progress.update("Resolving uncertain surface crossings…");float[] repaired=d.clone();
   int changes=disambiguate(repaired,s,cancel);
   if(changes>0&&changes<=Math.max(16,d.length/20000)){result=extract(repaired,s,progress,cancel);if(result!=null){System.arraycopy(repaired,0,d,0,d.length);return result;}}
   progress.update("Complex surface detected; using topology-safe extraction…");}
  return MeshCore.surface(d,s,progress,cancel);
 }
}
