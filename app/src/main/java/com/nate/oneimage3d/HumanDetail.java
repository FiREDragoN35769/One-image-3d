package com.nate.oneimage3d;
import java.util.*;

/** Appearance and shape editing stay independent of neural prediction. */
final class HumanDetail {
 static float smooth(float x){return PhotoProjection.smooth(x);}
 static int band(float h){return Math.min(31,Math.max(0,(int)(32*h)));}
 static float[] bounds(float[] p){
  float lo=Float.MAX_VALUE,hi=-lo;
  for(int j=2;j<p.length;j+=3){lo=Math.min(lo,p[j]);hi=Math.max(hi,p[j]);}
  return new float[]{lo,Math.max(.001f,hi-lo)};
 }
 // Match the two fitted meshes by MHR vertex identity. Keep the first pose.
 static int combine(MeshCore.Mesh a,MeshCore.Mesh b){
  if(b==null)return 0;
  if(a.p.length!=b.p.length||!Arrays.equals(a.ix,b.ix))throw new IllegalArgumentException("Incompatible reference mesh");
  int used=0;
  for(int i=0;i<a.confidence.length;i++){
   float u=a.confidence[i],v=b.confidence[i];
   if(v<=u)continue;
   float weight=u==0?1:smooth((v-u)/.25f);
   for(int k=0;k<3;k++)a.c[3*i+k]=PhotoProjection.mix(a.c[3*i+k],b.c[3*i+k],weight);
   a.confidence[i]=v;
   used++;
  }
  return used;
 }
 static int fill(MeshCore.Mesh m,MeshCore.Cancel ca)throws InterruptedException{
  int n=m.p.length/3;float[] box=bounds(m.p);
  int[][] hist=new int[33*3][256];int[] counts=new int[33];int known=0;
  for(int i=0;i<n;i++){
   if(m.confidence[i]<.45f)continue;
   int row=band((m.p[3*i+2]-box[0])/box[1]);counts[row]++;counts[32]++;known++;
   for(int k=0;k<3;k++){int bin=Math.round(255*m.c[3*i+k]);hist[3*row+k][bin]++;hist[96+k][bin]++;}
  }
  if(known==0)throw new IllegalStateException("Could not align photo color. Try a tighter crop or disable color.");
  float[] palette=new float[99];
  for(int j=0;j<99;j++){int total=0;for(int b=0;b<256;b++){total+=hist[j][b];if(2*total>=counts[j/3]){palette[j]=b/255f;break;}}}
  float[] base=new float[m.c.length],raw=m.c.clone(),sum=new float[m.c.length];int[] degree=new int[n];
  for(int i:m.ix)degree[i]+=2;
  for(int i=0;i<n;i++){
   int j=i*3,row=band((m.p[j+2]-box[0])/box[1]);
   if(counts[row]<8)row=32;
   for(int k=0;k<3;k++){base[j+k]=palette[row*3+k];m.c[j+k]=PhotoProjection.mix(base[j+k],raw[j+k],m.confidence[i]);}
  }
  // Diffuse through connected triangles only. A weak palette prior prevents
  // individual markings from spreading all the way across the back.
  for(int pass=0;pass<48;pass++){
   MeshCore.check(ca);Arrays.fill(sum,0);
   for(int f=0;f<m.ix.length;f+=3)for(int k=0;k<3;k++){
    int a=3*m.ix[f+k],b=3*m.ix[f+(k+1)%3];
    for(int q=0;q<3;q++){sum[a+q]+=m.c[b+q];sum[b+q]+=m.c[a+q];}
   }
   for(int i=0;i<n;i++)if(degree[i]>0){
    float w=smooth(m.confidence[i]/.85f);
    for(int k=i*3;k<i*3+3;k++)m.c[k]=PhotoProjection.mix(.975f*sum[k]/degree[i]+.025f*base[k],raw[k],w);
   }
  }
  return known;
 }
 // Bounded normal-direction high-pass enhances existing surface contours.
 // Upper-body depth and width controls are manual corrections for standing poses.
 static MeshCore.Mesh shape(MeshCore.Mesh m,boolean sharpen,float lean,float width,float crown,MeshCore.Cancel ca)throws InterruptedException{
  float[] box=bounds(m.p),p=m.p.clone(),mean=p.clone(),sum=new float[p.length];int[] degree=new int[p.length/3];
  for(int i:m.ix)degree[i]+=2;
  if(sharpen)for(int pass=0;pass<4;pass++){
   MeshCore.check(ca);Arrays.fill(sum,0);
   for(int f=0;f<m.ix.length;f+=3)for(int k=0;k<3;k++){
    int a=3*m.ix[f+k],b=3*m.ix[f+(k+1)%3];
    for(int q=0;q<3;q++){sum[a+q]+=mean[b+q];sum[b+q]+=mean[a+q];}
   }
   for(int i=0;i<p.length;i++)if(degree[i/3]>0)mean[i]=.5f*(mean[i]+sum[i]/degree[i/3]);
  }
  for(int i=0;i<p.length;i+=3){
   float h=(p[i+2]-box[0])/box[1],offset=0;
   for(int k=0;k<3;k++)offset+=(p[i+k]-mean[i+k])*m.n[i+k];
   offset=PhotoProjection.clamp(.8f*offset,-.003f,.003f);
   offset+=crown*smooth((h-.925f)/.06f);
   for(int k=0;k<3;k++)p[i+k]+=offset*m.n[i+k];
   p[i]-=lean*smooth((h-.52f)/.44f);
   p[i+1]*=width;
  }
  float[] base=m.p.clone();
  for(int i=0;i<p.length;i+=3){
   base[i]-=lean*smooth(((base[i+2]-box[0])/box[1]-.52f)/.44f);
   base[i+1]*=width;
  }
  for(int pass=0;pass<12;pass++){
   MeshCore.check(ca);boolean good=true;
   for(int i=0;i<m.ix.length;i+=3)if(!MeshDeform.faceOK(m,p,i)){
    good=false;
    for(int k=0;k<3;k++){
     int a=m.ix[i+k]*3;
     for(int j=a;j<a+3;j++)p[j]=(p[j]+base[j])*.5f;
    }
   }
   if(good)return new MeshCore.Mesh(p,MeshCore.normals(p,m.ix),m.c,m.ix);
  }
  return MeshDeform.safe(m,base,ca);
 }
 // Use high-resolution front samples within confident photo triangles.
 static PhotoProjection.Atlas bake(MeshCore.Mesh m,PhotoProjection.Photo photo,float[] front,MeshCore.Mesh primary,MeshCore.Mesh second,PhotoProjection.Photo rear,MeshCore.Cancel ca)throws InterruptedException{
  int side=2048,faces=m.ix.length/3,cols=(int)Math.ceil(Math.sqrt(faces)),tile=side/cols;
  int[] pixels=new int[side*side];float stride=1f/(tile-3);
  for(int face=0;face<faces;face++){
   if(face%256==0)MeshCore.check(ca);
   int a=m.ix[3*face],b=m.ix[3*face+1],c=m.ix[3*face+2],ox=face%cols*tile,oy=face/cols*tile;
   boolean hair=a>=front.length||b>=front.length||c>=front.length;
   float conf=hair?0:smooth((Math.min(front[a],Math.min(front[b],front[c]))-.45f)/.45f);
   MeshCore.Mesh src=primary;PhotoProjection.Photo image=photo;
   if(!hair&&a<HumanGeometry.VERTICES&&b<HumanGeometry.VERTICES&&c<HumanGeometry.VERTICES&&second!=null&&rear!=null&&conf==0){
    float other=Math.min(second.confidence[a],Math.min(second.confidence[b],second.confidence[c]));
    if(other>.45f){src=second;image=rear;conf=smooth((other-.45f)/.45f);}
   }
   for(int y=0;y<tile;y++)for(int x=0;x<tile;x++){
    float v=PhotoProjection.clamp((x-1)*stride,0,1),w=PhotoProjection.clamp((y-1)*stride,0,1);
    if(v+w>1){float d=v+w;v/=d;w/=d;}float u=1-v-w;
    float px=hair?0:u*src.photoX[a]+v*src.photoX[b]+w*src.photoX[c],py=hair?0:u*src.photoY[a]+v*src.photoY[b]+w*src.photoY[c];
    float weight=conf>0?conf*smooth((image.alpha(px,py)-.72f)/.26f):0;
    int rgb=0xff000000;
    for(int k=0;k<3;k++){
     int shift=16-8*k;float value=u*m.c[3*a+k]+v*m.c[3*b+k]+w*m.c[3*c+k];
     if(weight>0)value=PhotoProjection.mix(value,image.color(px,py,shift),weight);
     rgb|=Math.round(255*PhotoProjection.clamp(value,0,1))<<shift;
    }
    pixels[(oy+y)*side+ox+x]=rgb;
   }
  }
  return new PhotoProjection.Atlas(side,tile,cols,pixels,1);
 }
 static MeshCore.Mesh apply(MeshCore.Mesh m,MeshCore.Mesh second,PhotoProjection.Photo photo,boolean sharpen,float lean,float width,float crown,MeshCore.Progress progress,MeshCore.Cancel ca)throws InterruptedException{
  return apply(m,second,photo,null,false,0,false,0,0,0,0,0,0,0,0,0,false,sharpen,lean,width,crown,progress,ca);
 }
 static MeshCore.Mesh apply(MeshCore.Mesh m,MeshCore.Mesh second,PhotoProjection.Photo photo,PhotoProjection.Photo rear,boolean fit,float depth,boolean hair,float posture,float chest,float abdomen,float spacing,float drop,float registration,float pelvic,float length,float indentation,boolean round,boolean sharpen,float lean,float width,float crown,MeshCore.Progress progress,MeshCore.Cancel ca)throws InterruptedException{
  MeshCore.check(ca);String label="MHR";float[] front=null;
  progress.update("Checking contours and proportions…");
  MeshCore.Mesh out=shape(m,sharpen,lean,width,crown,ca);
  if(out==m&&(sharpen||lean!=0||width!=1||crown!=0))label+=" • shape edit rejected";
  if(rear!=null&&fit){
   MeshCore.Mesh adjusted=RearFit.apply(out,rear,depth,ca);
   label+=adjusted==out?" • hip fit skipped":" • hip fit";out=adjusted;
  }
  if(posture!=0||chest!=0||abdomen!=0){
   MeshCore.Mesh adjusted=ProfileFit.apply(out,posture,chest,abdomen,ca);
   label+=adjusted==out?" • profile skipped":" • profile adjusted";
   out=adjusted;
  }
  if(spacing!=0||drop!=0){
   MeshCore.Mesh adjusted=ProfileFit.contour(out,spacing,drop,ca);
   ProfileFit.register(m,out,adjusted,photo,registration);
   label+=adjusted==out?" • contour skipped":" • chest contour";
   out=adjusted;
  }
  if(rear!=null&&hair){
   MeshCore.Mesh styled=HairShell.add(out,rear,ca);
   label+=styled==out?" • hair not detected":" • 3D hair";out=styled;
  }
  if(m.confidence!=null){
   // Omit hair-colored rear samples from the underlying neck and shoulders.
   if(out.hairStart>0&&second!=null){
    float[] box=bounds(m.p);
    for(int i=0;i<second.confidence.length;i++){
     float t=1-(m.p[3*i+2]-box[0])/box[1];
     if(t<.12f||t>out.hairEnd+.012f||second.confidence[i]==0||m.n[3*i]>.25f)continue;
     int rgb=0;for(int k=0;k<3;k++)rgb=(rgb<<8)|Math.round(second.c[3*i+k]*255);
     if(PhotoProjection.distance(rgb,out.hairColor)<100)second.confidence[i]=0;
    }
   }
   progress.update("Blending surface colors…");front=m.confidence.clone();
   int extra=combine(m,second);int known=fill(m,ca);
   label+=" • "+known+" confident samples • "+(front.length-known)+" blended";
   if(second!=null)label+=" • "+extra+" second-view contributions";

  }
  if(out.hairStart>0)System.arraycopy(m.c,0,out.c,0,m.c.length);
  if(pelvic>0||indentation>0){
   MeshCore.Mesh refined=PelvicDetail.apply(out,pelvic,length,indentation,ca);
   label+=refined==out?" • pelvic detail skipped":" • pelvic detail";
   out=refined;
  }
  MeshCore.Mesh samples=m;
  if(round||chest>0||drop>0){
   MeshCore.Mesh rounded=ChestSurface.refine(out,m,front,ca);
   if(rounded!=out){
    out=round?RoundFit.apply(rounded,out.p.length/3,ca):rounded;samples=out;front=out.confidence;
    label+=out==rounded?(round?" • round fit skipped":" • chest subdivided"):" • round fit";
   }
  }
  if(front!=null){
   progress.update("Baking 2K photo detail…");out.atlas=bake(out,photo,front,samples,second,rear,ca);
  }
  out.geometryMode=label;
  return out;
 }
}
