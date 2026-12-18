package com.nate.oneimage3d;

/** Optional bounded tone mapping on the generated texture atlas. Hue is
 * preserved by scaling the three color channels together; highlights and
 * true black are protected. This operates on the export as well as preview. */
final class TextureTone {
 static int lift(int argb){
  int r=(argb>>16)&255,g=(argb>>8)&255,b=argb&255;
  float max=Math.max(r,Math.max(g,b))/255f;
  if(max<=0||max>=.70f)return argb;
  float bump=.18f*PhotoProjection.smooth((.70f-max)/.60f)*PhotoProjection.smooth(max/.13f);
  float gain=(max+bump)/max;
  return (argb&0xff000000)|(Math.min(255,Math.round(r*gain))<<16)|(Math.min(255,Math.round(g*gain))<<8)|Math.min(255,Math.round(b*gain));
 }
 static void apply(PhotoProjection.Atlas atlas,MeshCore.Cancel ca)throws InterruptedException{
  if(atlas==null)return;
  // Process the complete atlas, including UV padding, so export and preview match.
  for(int q=0;q<atlas.pixels.length;q++){
   if(q%32768==0)MeshCore.check(ca);
   atlas.pixels[q]=lift(atlas.pixels[q]);
  }
 }
}
