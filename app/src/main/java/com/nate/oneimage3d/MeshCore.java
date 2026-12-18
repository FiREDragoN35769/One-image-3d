package com.nate.oneimage3d;
import java.util.*;
import java.io.*;
final class MeshCore {
 static final float R=.87f, ISO=(float)(Math.log(25)+1);
 interface Progress {void update(String text);}
 interface Cancel {boolean cancelled();}
 static void check(Cancel c) throws InterruptedException {if(c.cancelled()||Thread.currentThread().isInterrupted())throw new InterruptedException("Cancelled");}
 static final class Mesh {
   final float[] p,n,c; final int[] ix; PhotoProjection.Atlas atlas; float[] confidence,photoX,photoY; String geometryMode="Single-pass prediction";
   Mesh(float[] p,float[] n,float[] c,int[] ix){this.p=p;this.n=n;this.c=c;this.ix=ix;}
 }
 static class F {float[] a=new float[4096];int z;void add(float f){if(z==a.length)a=Arrays.copyOf(a,z*2);a[z++]=f;}float[] array(){return Arrays.copyOf(a,z);}}
 static class I {int[] a=new int[4096];int z;void add(int f){if(z==a.length)a=Arrays.copyOf(a,z*2);a[z++]=f;}int[] array(){return Arrays.copyOf(a,z);}}
 static final int[][] T={{0,5,1,6},{0,1,2,6},{0,2,3,6},{0,3,7,6},{0,7,4,6},{0,4,5,6}};
 static final int[][] O={{0,0,0},{1,0,0},{1,1,0},{0,1,0},{0,0,1},{1,0,1},{1,1,1},{0,1,1}};
 static Mesh surface(float[] d,int s,Progress pr,Cancel can)throws InterruptedException{
   F pts=new F(); I idx=new I(); HashMap<Long,Integer> edge=new HashMap<>();
   int[] cube=new int[8], in=new int[4], out=new int[4]; float step=2*R/(s-1);
   for(int z=0;z<s-1;z++){check(can); if(z%8==0)pr.update("Extracting surface "+(100*z/(s-1))+"%");
    for(int y=0;y<s-1;y++)for(int x=0;x<s-1;x++){
     int all=0;
     for(int j=0;j<8;j++){int[] o=O[j];cube[j]=(z+o[2])*s*s+(y+o[1])*s+x+o[0];if(d[cube[j]]>=ISO)all++;}
     if(all==0||all==8)continue;
     for(int[] t:T){int ni=0,no=0;for(int k:t){int q=cube[k];if(d[q]>=ISO)in[ni++]=q;else out[no++]=q;}if(ni==0||no==0)continue;
      float vx=0,vy=0,vz=0;for(int j=0;j<no;j++){int q=out[j];vx+=(q%s)/(float)no;vy+=((q/s)%s)/(float)no;vz+=(q/(s*s))/(float)no;}for(int j=0;j<ni;j++){int q=in[j];vx-=(q%s)/(float)ni;vy-=((q/s)%s)/(float)ni;vz-=(q/(s*s))/(float)ni;}
      if(ni==1){int a=v(in[0],out[0],d,s,step,edge,pts),b=v(in[0],out[1],d,s,step,edge,pts),c=v(in[0],out[2],d,s,step,edge,pts);tri(a,b,c,vx,vy,vz,pts,idx);}
      else if(ni==3){int a=v(in[0],out[0],d,s,step,edge,pts),b=v(in[1],out[0],d,s,step,edge,pts),c=v(in[2],out[0],d,s,step,edge,pts);tri(a,b,c,vx,vy,vz,pts,idx);}
      else{int a=v(in[0],out[0],d,s,step,edge,pts),b=v(in[0],out[1],d,s,step,edge,pts),c=v(in[1],out[0],d,s,step,edge,pts),e=v(in[1],out[1],d,s,step,edge,pts);tri(a,b,c,vx,vy,vz,pts,idx);tri(b,e,c,vx,vy,vz,pts,idx);}
      if(pts.z>3000000||idx.z>6000000)throw new IllegalStateException("Mesh too dense; choose lower resolution.");
     }
    }
   }
   if(idx.z==0)throw new IllegalStateException("No surface found. Choose a clear photo of one object.");
   float[] p=pts.array();int[] ix=idx.array();
   return new Mesh(p,normals(p,ix),new float[p.length],ix);
 }
 static float[] normals(float[] p,int[] ix){
   float[] n=new float[p.length];
   for(int j=0;j<ix.length;j+=3){int a=ix[j]*3,b=ix[j+1]*3,c=ix[j+2]*3;float[] cr=cross(p,a,b,c);for(int q:new int[]{a,b,c})for(int k=0;k<3;k++)n[q+k]+=cr[k];}
   for(int j=0;j<n.length;j+=3){float len=(float)Math.sqrt(n[j]*n[j]+n[j+1]*n[j+1]+n[j+2]*n[j+2]);if(len>1e-12f){for(int k=0;k<3;k++)n[j+k]/=len;}else n[j+1]=1;}
   return n;
 }
 static int root(int[] parent,int x){while(parent[x]!=x){parent[x]=parent[parent[x]];x=parent[x];}return x;}
 static void unite(int[] p,int a,int b){a=root(p,a);b=root(p,b);if(a!=b)p[Math.max(a,b)]=Math.min(a,b);}
 // Remove only tiny disconnected specks and apply mild non-shrinking smoothing.
 static Mesh refine(Mesh m,Progress pr,Cancel can)throws InterruptedException{return refine(m,true,pr,can);}
 static Mesh refine(Mesh m,boolean smooth,Progress pr,Cancel can)throws InterruptedException{
   pr.update("Cleaning disconnected specks and smoothing geometry…");int n=m.p.length/3;int[] parent=new int[n],faces=new int[n];
   for(int i=0;i<n;i++)parent[i]=i;
   for(int i=0;i<m.ix.length;i+=3){if(i%12288==0)check(can);unite(parent,m.ix[i],m.ix[i+1]);unite(parent,m.ix[i],m.ix[i+2]);}
   int max=0;for(int i=0;i<m.ix.length;i+=3){int r=root(parent,m.ix[i]);max=Math.max(max,++faces[r]);}
   int threshold=Math.max(8,Math.min(48,max/1000));int[] remap=new int[n];Arrays.fill(remap,-1);F p=new F();I ix=new I();
   for(int i=0;i<m.ix.length;i+=3){
     if(faces[root(parent,m.ix[i])]<threshold&&faces[root(parent,m.ix[i])]!=max)continue;
     for(int j=0;j<3;j++){int v=m.ix[i+j];if(remap[v]<0){remap[v]=p.z/3;for(int k=0;k<3;k++)p.add(m.p[v*3+k]);}ix.add(remap[v]);}
   }
   float[] a=p.array(),b=new float[a.length],sum=new float[a.length];int[] ids=ix.array(),degree=new int[a.length/3];
   if(!smooth)return new Mesh(a,normals(a,ids),new float[a.length],ids);
   for(int i=0;i<ids.length;i+=3)for(int k=0;k<3;k++)degree[ids[i+k]]+=2;
   for(float lambda:new float[]{.37f,-.39f,.28f,-.30f}){
     check(can);Arrays.fill(sum,0);
     for(int i=0;i<ids.length;i+=3)for(int k=0;k<3;k++){int v=ids[i+k]*3,x=ids[i+(k+1)%3]*3,y=ids[i+(k+2)%3]*3;for(int d=0;d<3;d++)sum[v+d]+=a[x+d]+a[y+d];}
     for(int i=0;i<a.length;i++)b[i]=degree[i/3]==0?a[i]:a[i]+lambda*(sum[i]/degree[i/3]-a[i]);float[] swap=a;a=b;b=swap;
   }
   return new Mesh(a,normals(a,ids),new float[a.length],ids);
 }
 static int v(int a,int b,float[] d,int s,float step,HashMap<Long,Integer> map,F p){long key=((long)Math.min(a,b)<<32)|(Math.max(a,b)&0xffffffffL);Integer found=map.get(key);if(found!=null)return found;
  float t=(ISO-d[a])/(d[b]-d[a]);t=Math.max(.000001f,Math.min(.999999f,t));int id=p.z/3;
  p.add(-R+step*(a%s+(b%s-a%s)*t));p.add(-R+step*((a/s)%s+((b/s)%s-(a/s)%s)*t));p.add(-R+step*(a/(s*s)+(b/(s*s)-a/(s*s))*t));map.put(key,id);return id;}
 static float[] cross(float[]p,int a,int b,int c){float u=p[b]-p[a],v=p[b+1]-p[a+1],w=p[b+2]-p[a+2],x=p[c]-p[a],y=p[c+1]-p[a+1],z=p[c+2]-p[a+2];return new float[]{v*z-w*y,w*x-u*z,u*y-v*x};}
 static void tri(int a,int b,int c,float x,float y,float z,F p,I ix){float[] n=cross(p.a,3*a,3*b,3*c);if(n[0]*x+n[1]*y+n[2]*z<0){int tmp=b;b=c;c=tmp;}ix.add(a);ix.add(b);ix.add(c);}
 static void glb(Mesh m,OutputStream out)throws IOException{
  // TripoSR is Z-up and +X faces the input camera; map to glTF Y-up, +Z front.
  int count=m.p.length/3,bytes=m.p.length*4, ib=m.ix.length*4,bin=3*bytes+ib;
  float[] lo={Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY},hi={-Float.MAX_VALUE,-Float.MAX_VALUE,-Float.MAX_VALUE};
  for(int j=0;j<m.p.length;j+=3){float[] v={m.p[j+1],m.p[j+2],m.p[j]};for(int k=0;k<3;k++){lo[k]=Math.min(lo[k],v[k]);hi[k]=Math.max(hi[k],v[k]);}}
  String json="{\"asset\":{\"version\":\"2.0\",\"generator\":\"1 Image to 3D\"},\"scene\":0,\"scenes\":[{\"nodes\":[0]}],\"nodes\":[{\"mesh\":0}],\"meshes\":[{\"primitives\":[{\"attributes\":{\"POSITION\":0,\"NORMAL\":1,\"COLOR_0\":2},\"indices\":3,\"material\":0}]}],\"materials\":[{\"pbrMetallicRoughness\":{\"baseColorFactor\":[1,1,1,1],\"metallicFactor\":0,\"roughnessFactor\":0.85}}],\"buffers\":[{\"byteLength\":"+bin+"}],\"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":"+bytes+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+bytes+",\"byteLength\":"+bytes+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+(bytes*2)+",\"byteLength\":"+bytes+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+(bytes*3)+",\"byteLength\":"+ib+",\"target\":34963}],\"accessors\":[{\"bufferView\":0,\"componentType\":5126,\"count\":"+count+",\"type\":\"VEC3\",\"min\":"+Arrays.toString(lo)+",\"max\":"+Arrays.toString(hi)+"},{\"bufferView\":1,\"componentType\":5126,\"count\":"+count+",\"type\":\"VEC3\"},{\"bufferView\":2,\"componentType\":5126,\"count\":"+count+",\"type\":\"VEC3\"},{\"bufferView\":3,\"componentType\":5125,\"count\":"+m.ix.length+",\"type\":\"SCALAR\"}]}";
  byte[] j=json.getBytes("UTF-8");int pad=(4-j.length%4)%4;BufferedOutputStream b=new BufferedOutputStream(out);DataOutputStream data=new DataOutputStream(b);le(data,0x46546c67);le(data,2);le(data,12+8+j.length+pad+8+bin);le(data,j.length+pad);le(data,0x4e4f534a);data.write(j);for(int i=0;i<pad;i++)data.writeByte(32);le(data,bin);le(data,0x004e4942);
  for(float[] a:new float[][]{m.p,m.n})for(int q=0;q<a.length;q+=3){le(data,Float.floatToIntBits(a[q+1]));le(data,Float.floatToIntBits(a[q+2]));le(data,Float.floatToIntBits(a[q]));}
  for(float f:m.c)le(data,Float.floatToIntBits(linear(f)));for(int i:m.ix)le(data,i);data.flush();
 }
 static float linear(float c){return c<=.04045f?c/12.92f:(float)Math.pow((c+.055f)/1.055f,2.4);}
 static void le(DataOutputStream d,int i)throws IOException{d.writeInt(Integer.reverseBytes(i));}
}
