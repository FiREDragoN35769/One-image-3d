package com.nate.oneimage3d;

import static com.nate.oneimage3d.PhotoProjection.*;

/** Side-profile adjustments for an upright person facing the camera.
 * X points toward the viewer. All weights use the original height and pose. */
final class ProfileFit {
 static float bell(float u){
  float v=Math.max(0,1-u*u);
  return v*v;
 }
 // Central depth range in a narrow slice. Ignore arms outside the torso.
 static float center(float[] p,float top,float h,float row,float cy){
  float min=Float.POSITIVE_INFINITY,max=-min;
  for(int j=0;j<p.length;j+=3){
   if(Math.abs((top-p[j+2])/h-row)>.017f||Math.abs(p[j+1]-cy)>.056f*h)continue;
   min=Math.min(min,p[j]);max=Math.max(max,p[j]);
  }
  return (min+max)*.5f;
 }
 static MeshCore.Mesh apply(MeshCore.Mesh m,float posture,float chest,float abdomen,MeshCore.Cancel ca)throws InterruptedException{
  if(posture==0&&chest==0&&abdomen==0)return m;
  float[] p=m.p,box=HumanDetail.bounds(p);
  float h=box[1],top=h+box[0];
  // Locate the torso midline from the upper torso span.
  float low=Float.POSITIVE_INFINITY,high=-low;
  for(int j=0;j<p.length;j+=3){
   float t=(top-p[j+2])/h;
   if(t>.26f&&t<.32f){low=Math.min(low,p[j+1]);high=Math.max(high,p[j+1]);}
  }
  float cy=(low+high)*.5f;
  if(!Float.isFinite(cy)||Math.abs(cy)>.09f*h)cy=0;
  float head=center(p,top,h,.063f,cy),rib=center(p,top,h,.215f,cy);
  float waist=center(p,top,h,.365f,cy),hip=center(p,top,h,.485f,cy);
  if(!Float.isFinite(rib+waist+hip))return m;
  float shoulderShift=clamp(rib-hip-.022f*h,0,.032f*h);
  float neckShift=Float.isFinite(head)?clamp(head-rib-.018f*h,0,.074f*h):0;
  float[] q=p.clone();
  for(int j=0;j<p.length;j+=3){
   float t=(top-p[j+2])/h;
   if(t>=.48f)continue;
   float shift=posture*(shoulderShift*smooth((.45f-t)/.24f)+neckShift*smooth((.23f-t)/.119f));
   float lateral=Math.abs(p[j+1]-cy)/h;
   float mid=mix(rib,waist,smooth((t-.22f)/.14f));
   float front=smooth(((p[j]-mid)/h-.006f)/.044f);
   float bust=bell((t-.261f)/.069f)*bell((lateral-.049f)/.055f);
   float stomach=bell((t-.384f)/.087f)*bell(lateral/.099f);
   q[j]+=front*(chest*bust-abdomen*stomach)-shift;
  }
  return MeshDeform.safe(m,q,ca);
 }
}
