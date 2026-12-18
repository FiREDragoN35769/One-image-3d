package com.nate.oneimage3d;

import java.util.ArrayList;
import java.util.List;

/** Local, bounded silhouette correspondences. A single global fit can misplace
 * source detail when a reconstructed shape is wider or narrower in one region.
 * Only match rows with compatible foreground intervals; never warp geometry,
 * move a feature across a silhouette gap, or paint an unseen surface. */
final class TextureRegistration {
 static final int S=PhotoProjection.DEPTH;
 final PhotoProjection.Fit fit;
 final float[] offsets;
 private TextureRegistration(PhotoProjection.Fit fit,float[] offsets){this.fit=fit;this.offsets=offsets;}
 static List<int[]> runs(boolean[] mask){
  List<int[]> out=new ArrayList<>();
  for(int i=0;i<mask.length;){if(!mask[i]){i++;continue;}int l=i++;while(i<mask.length&&mask[i])i++;if(i-l>=3)out.add(new int[]{l,i-1});}
  return out;
 }
 static TextureRegistration build(PhotoProjection.Fit f,MeshCore.Cancel cancel)throws InterruptedException{
  float[] raw=new float[S*S],smooth=new float[S*S];
  if(f.score<.60f)return new TextureRegistration(f,smooth);
  boolean[] model=new boolean[S],source=new boolean[S];
  float limit=S*.027f;
  for(int row=0;row<S;row++){
   if(row%16==0)MeshCore.check(cancel);
   for(int x=0;x<S;x++){model[x]=Float.isFinite(f.depth[row*S+x]);source[x]=f.photo.alpha(x/f.depthScale,row/f.depthScale)>.5f;}
   List<int[]> a=runs(model),b=runs(source);
   if(a.size()!=b.size()||a.isEmpty())continue;
   for(int k=0;k<a.size();k++){
    int[] m=a.get(k),p=b.get(k);float l=p[0]-m[0],r=p[1]-m[1],width=m[1]-m[0],ratio=(p[1]-p[0])/width;
    if(width<6||ratio<.74f||ratio>1.34f||Math.abs(l)>limit||Math.abs(r)>limit)continue;
    for(int x=m[0];x<=m[1];x++)raw[row*S+x]=PhotoProjection.mix(l,r,(x-m[0])/width);
   }
  }
  // Smooth along rows to taper transitions when silhouettes split or merge.
  int[] weights={1,2,3,4,5,4,3,2,1};
  for(int row=0;row<S;row++){
   if(row%16==0)MeshCore.check(cancel);
   for(int x=0;x<S;x++){
    if(!Float.isFinite(f.depth[row*S+x]))continue;
    float sum=0;
    for(int dy=-4;dy<=4;dy++){int y=row+dy;if(y>=0&&y<S)sum+=raw[y*S+x]*weights[dy+4];}
    smooth[row*S+x]=sum/25;
   }
  }
  return new TextureRegistration(f,smooth);
 }
 float geometryOffset(float y,float z){
  int u=Math.round(fit.dx(y)),v=Math.round(fit.dy(z));
  if(u<0||u>=S||v<0||v>=S)return 0;
  if(Float.isFinite(fit.depth[v*S+u]))return offsets[v*S+u]/fit.depthScale;
  for(int r=1;r<=2;r++)for(int dx:new int[]{-r,r}){
   int x=u+dx;if(x>=0&&x<S&&Float.isFinite(fit.depth[v*S+x]))return offsets[v*S+x]/fit.depthScale;
  }
  return 0;
 }
 float sourceX(float y,float z){
  float x=fit.dx(y),row=fit.dy(z);if(x<0||row<0||x>=S-1||row>=S-1)return fit.px(y);
  int u=(int)x,v=(int)row;float a=x-u,b=row-v;
  float delta=PhotoProjection.mix(PhotoProjection.mix(offsets[v*S+u],offsets[v*S+u+1],a),
    PhotoProjection.mix(offsets[(v+1)*S+u],offsets[(v+1)*S+u+1],a),b);
  return fit.px(y)+delta/fit.depthScale;
 }
}
