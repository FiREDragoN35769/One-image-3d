package com.nate.oneimage3d;
import java.util.*;

/** Refine the front torso only. Shared edge points use the two tangent planes. */
final class ChestSurface {
 static MeshCore.Mesh refine(MeshCore.Mesh m,MeshCore.Mesh source,float[] front,MeshCore.Cancel ca)throws InterruptedException{
  int end=m.hairStart==0?m.ix.length:m.hairStart,n=m.p.length/3;
  float[] box=HumanDetail.bounds(m.p);
  float h=box[1],top=box[0]+h,lo=Float.POSITIVE_INFINITY,hi=-lo;
  for(int i=0;i<HumanGeometry.VERTICES;i++){
   float t=(top-m.p[3*i+2])/h;
   if(t>.235f&&t<.285f){lo=Math.min(lo,m.p[3*i+1]);hi=Math.max(hi,m.p[3*i+1]);}
  }
  float cy=(lo+hi)*.5f;
  float rib=ProfileFit.center(m.p,top,h,.26f,cy);
  if(!Float.isFinite(rib))return m;
  boolean[] active=new boolean[n];
  for(int i=0;i<HumanGeometry.VERTICES;i++){
   float t=(top-m.p[3*i+2])/h;
   active[i]=t>.202f&&t<.351f&&Math.abs(m.p[3*i+1]-cy)<.099f*h&&m.p[3*i]>rib+.012f*h;
  }
  Map<Long,Integer> map=new HashMap<>();
  for(int k=0;k<end;k+=3)for(int e=0;e<3;e++){
   int a=m.ix[k+e],b=m.ix[k+(e+1)%3];
   if(active[a]||active[b])map.putIfAbsent(PelvicDetail.edge(a,b),n+map.size());
  }
  if(map.isEmpty()||map.size()>4500)return m;
  int count=n+map.size();
  float[] p=Arrays.copyOf(m.p,3*count),q=p.clone(),c=Arrays.copyOf(m.c,p.length);
  float[] x=null,y=null,confidence=null;
  if(front!=null){
   x=Arrays.copyOf(source.photoX,count);y=Arrays.copyOf(source.photoY,count);
   confidence=Arrays.copyOf(front,count);
  }
  for(Map.Entry<Long,Integer> entry:map.entrySet()){
   long key=entry.getKey();int a=(int)(key>>32),b=(int)key,v=entry.getValue();
   float da=0,db=0;
   for(int j=0;j<3;j++){
    float d=m.p[3*b+j]-m.p[3*a+j];
    da+=d*m.n[3*a+j];db+=d*m.n[3*b+j];
   }
   float limit=.12f*(float)Math.sqrt(SurfaceNets.dist2(m.p,a,b));
   for(int j=0;j<3;j++){
    int u=3*a+j,w=3*b+j;
    p[3*v+j]=(m.p[u]+m.p[w])*.5f;
    q[3*v+j]=p[3*v+j]+PhotoProjection.clamp((db*m.n[w]-da*m.n[u])*.125f,-limit,limit);
    c[3*v+j]=(m.c[u]+m.c[w])*.5f;
   }
   if(front!=null){
    x[v]=(x[a]+x[b])*.5f;y[v]=(y[a]+y[b])*.5f;
    confidence[v]=Math.min(front[a],front[b]);
   }
  }
  MeshCore.I tris=new MeshCore.I();
  for(int k=0;k<end;k+=3){
   int a=m.ix[k],b=m.ix[k+1],d=m.ix[k+2];
   if(!active[a]&&!active[b]&&!active[d]){PelvicDetail.tri(tris,a,b,d);continue;}
   if(!active[a]){if(active[b]){int t=a;a=b;b=d;d=t;}else{int t=a;a=d;d=b;b=t;}}
   int ab=map.get(PelvicDetail.edge(a,b)),ad=map.get(PelvicDetail.edge(a,d));
   Integer bd=map.get(PelvicDetail.edge(b,d));
   PelvicDetail.tri(tris,a,ab,ad);
   if(bd!=null){
    PelvicDetail.tri(tris,ab,b,bd);PelvicDetail.tri(tris,ad,bd,d);PelvicDetail.tri(tris,ab,bd,ad);
   }else{PelvicDetail.tri(tris,ab,b,d);PelvicDetail.tri(tris,ab,d,ad);}
  }
  int split=tris.z;
  for(int i=end;i<m.ix.length;i++)tris.add(m.ix[i]);
  int[] ix=tris.array();
  MeshCore.Mesh base=new MeshCore.Mesh(p,MeshCore.normals(p,ix),c,ix);
  MeshCore.Mesh result=MeshDeform.safe(base,q,ca);
  result.hairStart=m.hairStart==0?0:split;
  result.photoX=x;result.photoY=y;result.confidence=confidence;
  return result;
 }
}
