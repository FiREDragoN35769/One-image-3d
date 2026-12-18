package com.nate.oneimage3d;

/** Improve visible shape, not just photo alignment: register compatible
 * silhouette sections and adjust mesh width/position a bounded amount.
 * Accept only a measurable improvement in the original camera's overlap. */
final class SilhouetteGeometry {
 static int S=PhotoProjection.DEPTH;
 static MeshCore.Mesh fit(MeshCore.Mesh m,PhotoProjection.Photo photo,MeshCore.Progress pr,MeshCore.Cancel ca)throws InterruptedException{
  pr.update("Matching visible geometry to source outline…");
  PhotoProjection.Fit f=PhotoProjection.fit(m,photo,ca);
  if(f.score<.70f)return m;
  TextureRegistration local=TextureRegistration.build(f,ca);
  float[] proposed=m.p.clone();
  for(int i=0;i<proposed.length;i+=3){
   if(i%24576==0)MeshCore.check(ca);
   float dy=local.geometryOffset(m.p[i+1],m.p[i+2])/f.scale;
   proposed[i+1]+=dy;
  }
  float before=overlap(f.depth,f);
  MeshCore.Mesh candidate=MeshDeform.safe(m,proposed,ca);
  if(candidate==m)return m;
  float[] raster=PhotoProjection.raster(candidate,S,f.scale*f.depthScale,f.cx*f.depthScale,f.cy*f.depthScale,ca);
  float after=overlap(raster,f);
  return after>=before+.004f?candidate:m;
 }
 static float overlap(float[] depth,PhotoProjection.Fit f){
  int both=0,total=0;
  for(int row=0;row<S;row++)for(int x=0;x<S;x++){
   boolean a=Float.isFinite(depth[row*S+x]),b=f.photo.alpha(x/f.depthScale,row/f.depthScale)>.5f;
   if(a||b)total++;if(a&&b)both++;
  }
  return both/(float)Math.max(1,total);
 }
}
