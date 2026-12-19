package com.nate.oneimage3d;
import java.util.*;
import static com.nate.oneimage3d.PhotoProjection.*;

/** Fit the whole forward arc after subdivision. The two centers are fitted
 * from the torso, independently of the projected image and texture features. */
final class RoundFit {
 static final int MID=5696;
 static float[] target(float[] p,float h,int side){
  float center=p[3*MID+1],level=p[3*MID+2];
  float max=-Float.MAX_VALUE;
  for(int i=0;i<HumanGeometry.VERTICES;i++){
   int j=3*i;
   float y=side*(p[j+1]-center)/h,z=(p[j+2]-level)/h;
   if(y>.018f&&y<.086f&&Math.abs(z)<.045f)max=Math.max(max,p[j]);
  }
  if(max==-Float.MAX_VALUE)return null;
  // Average the entire forward band so one outlier cannot define the tip.
  float total=0,x=0,u=0,v=0;
  for(int i=0;i<HumanGeometry.VERTICES;i++){
   int j=i*3;
   float y=side*(p[j+1]-center)/h,z=(p[j+2]-level)/h;
   if(y<.012f||y>.09f||Math.abs(z)>.05f)continue;
   float w=smooth(1-(max-p[j])/(.021f*h));
   total+=w;x+=w*p[j];u+=w*y;v+=w*z;
  }
  if(total<3)return null;
  float radius=h*.051f;
  float lateral=clamp(.55f*u/total+.45f*.05f,.047f,.056f);
  float peak=x/total+.003f*h;
  return new float[]{peak-radius,center+side*lateral*h,
      level+h*clamp(v/total,-.012f,.012f),radius};
 }
 static MeshCore.Mesh apply(MeshCore.Mesh m,int firstNew,MeshCore.Cancel cancel)throws InterruptedException{
  float[] p=m.p;
  if(p.length<3*HumanGeometry.VERTICES)return m;
  float[] bounds=HumanDetail.bounds(Arrays.copyOf(p,3*HumanGeometry.VERTICES));
  float h=bounds[1],mid=p[MID*3+1];
  float[] left=target(p,h,-1),right=target(p,h,1);
  if(left==null||right==null)return m;
  float[] q=p.clone();
  int end=m.hairStart==0?m.ix.length:m.hairStart;
  // Limit work to the connected front patches actually subdivided.
  boolean[] patch=new boolean[p.length/3];
  for(int k=0;k<end;k+=3){
   int a=m.ix[k],b=m.ix[k+1],c=m.ix[k+2];
   if(a>=firstNew||b>=firstNew||c>=firstNew)patch[a]=patch[b]=patch[c]=true;
  }
  for(int i=0;i<patch.length;i++){
   if(!patch[i])continue;
   int j=3*i;
   float[] t=p[j+1]<mid?left:right;
   float x=p[j]-t[0],y=p[j+1]-t[1],z=p[j+2]-t[2],r=t[3];
   float d=(float)Math.sqrt(x*x+y*y+z*z);
   if(d<.32f*r||x<=0)continue;
   // Radial motion also fills the flanks and lower arc without dragging
   // the root, center seam or underarm toward the front.
   float w=smooth(x/(.53f*r))*smooth((1.48f-d/r)/.43f)
      *smooth(Math.abs(p[j+1]-mid)/(.32f*r));
   float scale=clamp((r-d)/d,-.24f,.40f)*w*.96f;
   q[j]+=x*scale;q[j+1]+=y*scale;q[j+2]+=z*scale;
  }
  // Reduce invalid local displacements without weakening the opposite side.
  for(int pass=0;pass<20;pass++){
   MeshCore.check(cancel);
   boolean ok=true;
   for(int k=0;k<end;k+=3){
    if(!patch[m.ix[k]]&&!patch[m.ix[k+1]]&&!patch[m.ix[k+2]])continue;
    if(MeshDeform.faceOK(m,q,k))continue;
    ok=false;
    for(int a=k;a<k+3;a++){
     int j=3*m.ix[a];
     for(int b=j;b<j+3;b++)q[b]=mix(p[b],q[b],.65f);
    }
   }
   if(ok){
    MeshCore.Mesh result=new MeshCore.Mesh(q,MeshCore.normals(q,m.ix),m.c,m.ix);
    result.hairStart=m.hairStart;
    result.photoX=m.photoX;result.photoY=m.photoY;result.confidence=m.confidence;
    return result;
   }
  }
  return m;
 }
}
