package com.nate.oneimage3d;

/** Validate any deformation against the original triangles. Back off rather
 * than creating folds, collapsed triangles or sudden edge stretching. */
final class MeshDeform {
 static boolean valid(MeshCore.Mesh m,float[] p,MeshCore.Cancel ca)throws InterruptedException{
  for(int i=0;i<m.ix.length;i+=3){
   if(i%24576==0)MeshCore.check(ca);
   if(!faceOK(m,p,i))return false;
  }
  return true;
 }
 static boolean faceOK(MeshCore.Mesh m,float[] p,int i){
   int a=3*m.ix[i],b=3*m.ix[i+1],c=3*m.ix[i+2];
   float[] old=MeshCore.cross(m.p,a,b,c),now=MeshCore.cross(p,a,b,c);
   float norm=0,dot=0;
   for(int k=0;k<3;k++){norm+=old[k]*old[k];dot+=old[k]*now[k];}
   if(!Float.isFinite(dot)||dot<norm*.18f)return false;
   for(int k=0;k<3;k++){
    int u=m.ix[i+k],v=m.ix[i+(k+1)%3];
    float before=SurfaceNets.dist2(m.p,u,v),after=SurfaceNets.dist2(p,u,v);
    if(!Float.isFinite(after)||after>before*3.24f||after<before*.16f)return false;
   }
  return true;
 }
 static MeshCore.Mesh safe(MeshCore.Mesh m,float[] proposed,MeshCore.Cancel ca)throws InterruptedException{
  if(proposed.length!=m.p.length)throw new IllegalArgumentException("Invalid deformation");
  for(float strength:new float[]{1,.5f,.25f,.125f}){
   float[] p=new float[m.p.length];
   for(int i=0;i<p.length;i++)p[i]=PhotoProjection.mix(m.p[i],proposed[i],strength);
   if(valid(m,p,ca))return new MeshCore.Mesh(p,MeshCore.normals(p,m.ix),m.c,m.ix);
  }
  return m;
 }
}
