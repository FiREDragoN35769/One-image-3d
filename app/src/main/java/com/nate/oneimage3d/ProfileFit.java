package com.nate.oneimage3d;

import static com.nate.oneimage3d.PhotoProjection.*;

/** Side-profile adjustments for an upright person facing the camera.
 * X points toward the viewer. All weights use the original height and pose. */
final class ProfileFit {
 // A wider, flatter peak spreads depth across neighboring rings.
 static float dome(float u){
  float a=u*u;
  return a>=1?0:(1-a)*(1-a)*(1+1.65f*a);
 }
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
   float bust=dome((t-.269f)/.073f)*dome((lateral-.049f)/.055f);
   float stomach=bell((t-.384f)/.087f)*bell(lateral/.099f);
   q[j]+=front*(chest*bust-abdomen*stomach)-shift;
  }
  return MeshDeform.safe(m,q,ca);
 }

 // Change spacing and the lower curve independently of forward projection.
 // The smooth sign keeps the midline continuous. Fade out before the arms.
 static MeshCore.Mesh contour(MeshCore.Mesh m,float space,float drop,MeshCore.Cancel ca)throws InterruptedException{
  if(space==0&&drop==0)return m;
  float[] p=m.p,box=HumanDetail.bounds(p);
  float h=box[1],top=h+box[0],lo=Float.POSITIVE_INFINITY,hi=-lo;
  for(int j=0;j<p.length;j+=3){
   float t=(top-p[j+2])/h;
   if(t>.235f&&t<.285f){
    lo=Math.min(lo,p[j+1]);hi=Math.max(hi,p[j+1]);
   }
  }
  float cy=(lo+hi)*.5f;
  if(!Float.isFinite(cy)||Math.abs(cy)>.09f*h)return m;
  float rib=center(p,top,h,.245f,cy),waist=center(p,top,h,.34f,cy);
  if(!Float.isFinite(rib+waist))return m;
  float[] q=p.clone();
  for(int j=0;j<p.length;j+=3){
   float t=(top-p[j+2])/h,y=(p[j+1]-cy)/h,u=Math.abs(y);
   if(t<=.183f||t>=.355f||u>=.102f)continue;
   float mid=mix(rib,waist,smooth((t-.245f)/.095f));
   float front=smooth(((p[j]-mid)/h-.004f)/.045f);
   float outer=1-smooth((u-.052f)/.05f);
   float split=(float)Math.tanh(y/.016f);
   float band=bell((t-.263f)/.08f);
   q[j+1]+=space*split*front*outer*band;
   float lower=dome((t-.295f)/.060f)*dome((u-.049f)/.054f);
   float fullness=dome((t-.289f)/.065f)*dome((u-.054f)/.052f);
   q[j+2]-=drop*lower*front;
   q[j]+=front*(drop*(.44f*lower+.52f*fullness)-.54f*space*band*bell(u/.026f));
  }
  return MeshDeform.safe(m,q,ca);
 }

 // Use the measured lateral displacement to re-register the front photo.
 // Shift the lookup outward so the visible detail stays near the front.
 static void register(MeshCore.Mesh source,MeshCore.Mesh before,MeshCore.Mesh after,
                      PhotoProjection.Photo photo,float strength){
  if(source.confidence==null||strength==0||before==after)return;
  float scale=(photo.b-photo.t)/HumanDetail.bounds(before.p)[1];
  for(int i=0;i<source.confidence.length;i++){
   int j=3*i;
   float dx=(after.p[j+1]-before.p[j+1])*scale*strength;
   if(source.confidence[i]<.08f||Math.abs(dx)<.01f)continue;
   float x=source.photoX[i]+dx,y=source.photoY[i];
   if(photo.alpha(x,y)<.9f)continue;
   source.photoX[i]=x;
   for(int k=0;k<3;k++)source.c[j+k]=photo.color(x,y,16-8*k);
  }
 }
}
