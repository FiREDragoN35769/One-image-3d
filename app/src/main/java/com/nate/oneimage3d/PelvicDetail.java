package com.nate.oneimage3d;
import java.util.*;
import static com.nate.oneimage3d.PhotoProjection.smooth;

/** Local closed-surface relief for the pinned MHR topology.
 * Split shared edges on both incident triangles to avoid T junctions.
 * A signed distance along the template seam is independent of camera pose.
 */
final class PelvicDetail {
 static final int FIRST=5724,LAST=5732;
 static long edge(int a,int b){return ((long)Math.min(a,b)<<32)|Math.max(a,b);}
 static MeshCore.Mesh apply(MeshCore.Mesh m,float amount,MeshCore.Cancel ca)throws InterruptedException{
  return apply(m,amount,.75f,amount,ca);
 }
 static MeshCore.Mesh apply(MeshCore.Mesh m,float amount,float length,float indentation,MeshCore.Cancel ca)throws InterruptedException{
  int body=m.hairStart==0?m.ix.length:m.hairStart;
  if((amount<=0&&indentation<=0)||body!=HumanGeometry.TRIANGLES*3||m.p.length<3*HumanGeometry.VERTICES)return m;
  int n=m.p.length/3;
  float[] along=new float[n+256],weight=new float[n+256];
  float[] p=Arrays.copyOf(m.p,3*along.length),c=Arrays.copyOf(m.c,p.length);
  for(int v=FIRST;v<=LAST;v++){
   weight[v]=1;
   if(v>FIRST){
    float d=(float)Math.sqrt(SurfaceNets.dist2(p,v,v-1));
    if(!(d>.003f&&d<.06f))return m;
    along[v]=along[v-1]+d;
   }
  }
  int[] ix=m.ix;
  for(int pass=0;pass<2;pass++){
   MeshCore.check(ca);
   Map<Long,Integer> mids=new HashMap<>();
   int[] links=new int[LAST-FIRST];
   for(int k=0;k<body;k+=3)for(int e=0;e<3;e++){
    int a=ix[k+e],b=ix[k+(e+1)%3];
    if(pass==0&&a>=FIRST&&a<=LAST&&b>=FIRST&&b<=LAST&&Math.abs(a-b)==1)links[Math.min(a,b)-FIRST]++;
    if(weight[a]!=1&&weight[b]!=1)continue;
    long key=edge(a,b);
    if(mids.containsKey(key))continue;
    if(n>=along.length)return m;
    mids.put(key,n);
    for(int j=0;j<3;j++){
     p[3*n+j]=(p[3*a+j]+p[3*b+j])*.5f;
     c[3*n+j]=(c[3*a+j]+c[3*b+j])*.5f;
    }
    weight[n]=(weight[a]+weight[b])*.5f;
    along[n]=(weight[a]*along[a]+weight[b]*along[b])/(2*weight[n]);
    n++;
   }
   if(pass==0)for(int count:links)if(count!=2)return m;
   MeshCore.I tris=new MeshCore.I();
   for(int k=0;k<body;k+=3){
    int a=ix[k],b=ix[k+1],d=ix[k+2];
    if(weight[a]!=1&&weight[b]!=1&&weight[d]!=1){tri(tris,a,b,d);continue;}
    // Rotate the active vertex to the first position.
    if(weight[a]!=1){if(weight[b]==1){int t=a;a=b;b=d;d=t;}else{int t=a;a=d;d=b;b=t;}}
    int ab=mids.get(edge(a,b)),ad=mids.get(edge(a,d));
    Integer bd=mids.get(edge(b,d));
    tri(tris,a,ab,ad);
    if(bd!=null){tri(tris,ab,b,bd);tri(tris,ad,bd,d);tri(tris,ab,bd,ad);}
    else {tri(tris,ab,b,d);tri(tris,ab,d,ad);}
   }
   int next=tris.z;
   for(int k=body;k<ix.length;k++)tris.add(ix[k]);
   ix=tris.array();body=next;
  }
  p=Arrays.copyOf(p,n*3);c=Arrays.copyOf(c,n*3);
  MeshCore.Mesh base=new MeshCore.Mesh(p,MeshCore.normals(p,ix),c,ix);
  float[] q=p.clone();
  float rear=along[5731],end=Math.min(rear-.014f,PhotoProjection.mix(along[5727],along[5730],length));
  for(int i=0;i<n;i++)if(weight[i]>0){
   float s=along[i],w=weight[i];
   float line=smooth(s/.015f)*smooth((end-s)/.019f);
   float spot=ProfileFit.bell((s-rear)/.009f);
   float groove=line*w*w,dim=spot*w*w*w;
   float shift=amount*(.0032f*groove-.00065f*line*ProfileFit.bell((w-.5f)/.36f))+indentation*.0035f*dim;
   for(int j=3*i;j<3*i+3;j++)q[j]-=shift*base.n[j];
  }
  // Back off only the affected vertices on narrow triangles.
  boolean valid=false;
  for(int pass=0;pass<16&&!valid;pass++){
   MeshCore.check(ca);valid=true;
   for(int k=0;k<body;k+=3){
    if(weight[ix[k]]+weight[ix[k+1]]+weight[ix[k+2]]==0||MeshDeform.faceOK(base,q,k))continue;
    valid=false;
    for(int a=k;a<k+3;a++)for(int j=3*ix[a];j<3*ix[a]+3;j++)q[j]=(p[j]+q[j])*.5f;
   }
  }
  if(!valid||!MeshDeform.valid(base,q,ca))return m;
  MeshCore.Mesh result=new MeshCore.Mesh(q,MeshCore.normals(q,ix),c,ix);
  for(int i=0;i<n;i++)if(weight[i]>0){
   float s=along[i],w=weight[i];
   float shade=w*w*(amount*.31f*smooth(s/.015f)*smooth((end-s)/.019f)+indentation*.32f*ProfileFit.bell((s-rear)/.009f));
   for(int k=0;k<3;k++)c[3*i+k]*=1-shade;
  }
  result.hairStart=m.hairStart==0?0:body;
  return result;
 }
 static void tri(MeshCore.I t,int a,int b,int c){t.add(a);t.add(b);t.add(c);}
}
