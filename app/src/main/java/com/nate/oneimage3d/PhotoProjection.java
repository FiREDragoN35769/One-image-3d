package com.nate.oneimage3d;
import java.util.*;

/** Source-photo registration and visibility-aware texture baking; no inference or Android dependency. */
final class PhotoProjection {
 static final class Photo {
  final int w,h; final int[] rgb; final float[] mask; final int l,t,r,b;
  Photo(int w,int h,int[] rgb,float[] mask,int l,int t,int r,int b){this.w=w;this.h=h;this.rgb=rgb;this.mask=mask;this.l=l;this.t=t;this.r=r;this.b=b;}
  float alpha(float x,float y){if(x<0||y<0||x>w-1||y>h-1)return 0;int i=(int)x,j=(int)y,ii=Math.min(w-1,i+1),jj=Math.min(h-1,j+1);float u=x-i,v=y-j;return mix(mix(mask[j*w+i],mask[j*w+ii],u),mix(mask[jj*w+i],mask[jj*w+ii],u),v);}
  float color(float x,float y,int shift){x=clamp(x,0,w-1);y=clamp(y,0,h-1);int i=(int)x,j=(int)y,ii=Math.min(w-1,i+1),jj=Math.min(h-1,j+1);float u=x-i,v=y-j;return mix(mix((rgb[j*w+i]>>shift)&255,(rgb[j*w+ii]>>shift)&255,u),mix((rgb[jj*w+i]>>shift)&255,(rgb[jj*w+ii]>>shift)&255,u),v)/255;}
 }
 /** Only use this fast path when almost the entire border agrees on one background color. */
 static boolean plainMask(int[] rgb,int w,int h,float[] alpha){
  int bg=rgb[0], good=0, total=0;
  for(int x=0;x<w;x+=Math.max(1,w/100)){for(int y:new int[]{0,h-1}){total++;if(distance(rgb[y*w+x],bg)<=22)good++;}}
  for(int y=0;y<h;y+=Math.max(1,h/100)){for(int x:new int[]{0,w-1}){total++;if(distance(rgb[y*w+x],bg)<=22)good++;}}
  if(good<total*.97f)return false;
  int size=w*h; int[] queue=new int[size]; byte[] seen=new byte[size];int head=0,tail=0;
  for(int i=0;i<size;i++){if(i%w!=0&&i%w!=w-1&&i>=w&&i<size-w)continue;if(distance(rgb[i],bg)<=32){queue[tail++]=i;seen[i]=1;}}
  while(head<tail){int i=queue[head++],x=i%w,y=i/w;alpha[i]=clamp((distance(rgb[i],bg)-12)/20f,0,1);
   if(x>0)tail=enqueue(i-1,rgb,bg,seen,queue,tail);if(x+1<w)tail=enqueue(i+1,rgb,bg,seen,queue,tail);if(y>0)tail=enqueue(i-w,rgb,bg,seen,queue,tail);if(y+1<h)tail=enqueue(i+w,rgb,bg,seen,queue,tail);
  }
  int foreground=0;for(float a:alpha)if(a>.5f)foreground++;if(foreground<size*.015f||foreground>size*.97f){Arrays.fill(alpha,1);return false;}
  return true;
 }
 static int enqueue(int i,int[] rgb,int bg,byte[] seen,int[] q,int tail){if(seen[i]==0&&distance(rgb[i],bg)<=32){seen[i]=1;q[tail++]=i;}return tail;}
 static int distance(int a,int b){return Math.max(Math.abs((a&255)-(b&255)),Math.max(Math.abs(((a>>8)&255)-((b>>8)&255)),Math.abs(((a>>16)&255)-((b>>16)&255))));}
 static float mix(float a,float b,float t){return a+(b-a)*t;}
 static float clamp(float x,float l,float h){return Math.max(l,Math.min(h,x));}
 static float smooth(float x){x=clamp(x,0,1);return x*x*(3-2*x);}
 static final class Atlas {
  final int side,tile,columns; final int[] pixels; final float score;
  Atlas(int side,int tile,int columns,int[] pixels,float score){this.side=side;this.tile=tile;this.columns=columns;this.pixels=pixels;this.score=score;}
  float u(int face,int corner){return ((face%columns)*tile+1.5f+(corner==1?tile-3:0))/side;}
  float v(int face,int corner){return ((face/columns)*tile+1.5f+(corner==2?tile-3:0))/side;}
 }
 static final int DEPTH=384;
 static final class Fit {
  final Photo photo; final float scale,cx,cy,depthScale; final float[] depth; final float score;
  Fit(Photo photo,float scale,float cx,float cy,float depthScale,float[] depth,float score){this.photo=photo;this.scale=scale;this.cx=cx;this.cy=cy;this.depthScale=depthScale;this.depth=depth;this.score=score;}
  float px(float y){return cx+y*scale;}
  float py(float z){return cy-z*scale;}
  float dx(float y){return px(y)*depthScale;}
  float dy(float z){return py(z)*depthScale;}
  float visibility(float x,float y,float z,float nx){
   if(nx<=.10f)return 0;float tx=dx(y),ty=dy(z);int u=Math.round(tx),v=Math.round(ty);if(u<0||v<0||u>=DEPTH||v>=DEPTH)return 0;
   float front=depth[v*DEPTH+u];if(front==Float.NEGATIVE_INFINITY)return 0;
   // Interpolate only neighboring depth samples belonging to the same surface.
   // This reduces flickering/seams without letting foreground color bleed into occluded surfaces.
   int ix=(int)Math.floor(tx),iy=(int)Math.floor(ty);
   if(ix>=0&&iy>=0&&ix+1<DEPTH&&iy+1<DEPTH){
    float a=depth[iy*DEPTH+ix],b=depth[iy*DEPTH+ix+1],c=depth[(iy+1)*DEPTH+ix],d=depth[(iy+1)*DEPTH+ix+1];
    if(Float.isFinite(a)&&Float.isFinite(b)&&Float.isFinite(c)&&Float.isFinite(d)&&Math.max(Math.max(a,b),Math.max(c,d))-Math.min(Math.min(a,b),Math.min(c,d))<.035f)
      front=mix(mix(a,b,tx-ix),mix(c,d,tx-ix),ty-iy);
   }
   // Scale visibility tolerance to raster pixel spacing. A fixed world-space
   // tolerance painted shallow occluded surfaces even in high-detail views.
   float tolerance=clamp(3f/(scale*depthScale),.006f,.028f);
   if(front-x>tolerance)return 0;
   float a=photo.alpha(px(y),py(z));return smooth((a-.72f)/.24f)*smooth((nx-.12f)/.55f)*smooth((tolerance-(front-x))/(tolerance*.62f));
  }
 }
 /** Orthographic registration preserves aspect ratio. Select a conservative fit via mask overlap. */
 static Fit fit(MeshCore.Mesh mesh,Photo p,MeshCore.Cancel cancel)throws InterruptedException{
  float ymin=Float.MAX_VALUE,ymax=-ymin,zmin=ymin,zmax=-ymin;
  for(int i=0;i<mesh.p.length;i+=3){ymin=Math.min(ymin,mesh.p[i+1]);ymax=Math.max(ymax,mesh.p[i+1]);zmin=Math.min(zmin,mesh.p[i+2]);zmax=Math.max(zmax,mesh.p[i+2]);}
  float yc=(ymin+ymax)/2,zc=(zmin+zmax)/2;
  float centerX=(p.l+p.r)*.5f,centerY=(p.t+p.b)*.5f;
  float s0=Math.min((p.r-p.l+1)/Math.max(.001f,ymax-ymin),(p.b-p.t+1)/Math.max(.001f,zmax-zmin));
  float ds=(DEPTH-1f)/Math.max(p.w-1,p.h-1); float best=-1,bs=s0,bx=centerX-yc*s0,by=centerY+zc*s0;
  // Rasterize a normalized mesh silhouette once, then compare several scale/translation candidates.
  float normalized=170/Math.max(.001f,Math.max(ymax-ymin,zmax-zmin));int scoreSide=192;
  float[] base=raster(mesh,scoreSide,normalized,95.5f-yc*normalized,95.5f+zc*normalized,cancel);
  boolean[] ref=new boolean[scoreSide*scoreSide];
  int refCount=0;for(int jy=0;jy<scoreSide;jy++)for(int ix=0;ix<scoreSide;ix++){float x=ix*(p.w-1f)/(scoreSide-1),y=jy*(p.h-1f)/(scoreSide-1);if(p.alpha(x,y)>.5f){ref[jy*scoreSide+ix]=true;refCount++;}}
  float shift=Math.max(p.r-p.l+1,p.b-p.t+1)*.025f;
  for(float factor:new float[]{.90f,.95f,1,1.05f,1.10f,1.15f})for(int oy=-1;oy<=1;oy++)for(int ox=-1;ox<=1;ox++){
   MeshCore.check(cancel);float s=s0*factor,cx=centerX+shift*ox-yc*s,cy=centerY+shift*oy+zc*s;
   float iou=overlap(p,ref,refCount,base,scoreSide,normalized,yc,zc,s,cx,cy);
   if(iou>best){best=iou;bs=s;bx=cx;by=cy;}
  }
  // Refine the coarse grid around its best candidate. Sub-percent translations
  // avoid a visible offset of fine features on long, narrow subjects.
  for(float fraction:new float[]{.0125f,.004f}){
   float startS=bs,startX=bx+yc*bs,startY=by-zc*bs,delta=shift*fraction/.025f;
   for(int k=-1;k<=1;k++)for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
    MeshCore.check(cancel);float scale=startS*(1+k*fraction),cx=startX+i*delta-yc*scale,cy=startY+j*delta+zc*scale;
    float iou=overlap(p,ref,refCount,base,scoreSide,normalized,yc,zc,scale,cx,cy);
    if(iou>best){best=iou;bs=scale;bx=cx;by=cy;}
   }
  }
  float[] depth=raster(mesh,DEPTH,bs*ds,bx*ds,by*ds,cancel);return new Fit(p,bs,bx,by,ds,depth,best);
 }
 static float overlap(Photo p,boolean[] ref,int refCount,float[] base,int size,float norm,float yc,float zc,float s,float cx,float cy){
  int both=0,render=0;
  for(int j=0;j<size;j++)for(int i=0;i<size;i++){
   float xx=i*(p.w-1f)/(size-1),yy=j*(p.h-1f)/(size-1);
   int u=Math.round(((xx-cx)/s-yc)*norm+95.5f),v=Math.round(((yy-cy)/s+zc)*norm+95.5f);
   if(u<0||v<0||u>=size||v>=size||!Float.isFinite(base[v*size+u]))continue;
   render++;if(ref[j*size+i])both++;
  }
  return both/(float)Math.max(1,refCount+render-both);
 }
 static float[] raster(MeshCore.Mesh m,int side,float s,float cx,float cy,MeshCore.Cancel can)throws InterruptedException{
  float[] d=new float[side*side];Arrays.fill(d,Float.NEGATIVE_INFINITY);
  for(int i=0;i<m.ix.length;i+=3){if(i%12288==0)MeshCore.check(can);int a=m.ix[i]*3,b=m.ix[i+1]*3,c=m.ix[i+2]*3;
   float ax=cx+s*m.p[a+1],ay=cy-s*m.p[a+2],bx=cx+s*m.p[b+1],by=cy-s*m.p[b+2],cx2=cx+s*m.p[c+1],cy2=cy-s*m.p[c+2];
   float den=(by-cy2)*(ax-cx2)+(cx2-bx)*(ay-cy2);if(Math.abs(den)<1e-8)continue;
   int left=Math.max(0,(int)Math.floor(Math.min(ax,Math.min(bx,cx2)))),right=Math.min(side-1,(int)Math.ceil(Math.max(ax,Math.max(bx,cx2)))),top=Math.max(0,(int)Math.floor(Math.min(ay,Math.min(by,cy2)))),bottom=Math.min(side-1,(int)Math.ceil(Math.max(ay,Math.max(by,cy2))));
   for(int y=top;y<=bottom;y++)for(int x=left;x<=right;x++){
    float u=((by-cy2)*(x-cx2)+(cx2-bx)*(y-cy2))/den,v=((cy2-ay)*(x-cx2)+(ax-cx2)*(y-cy2))/den,w=1-u-v;
    if(u<-.0001f||v<-.0001f||w<-.0001f)continue;int k=y*side+x;d[k]=Math.max(d[k],u*m.p[a]+v*m.p[b]+w*m.p[c]);
   }
  }return d;
 }
 /** Constrain clearly empty front-view rays only; never invent density or hidden anatomy.
  * A high overlap gate and a dilated mask protect misregistered details. */
 static int carve(float[] density,int res,MeshCore.Mesh coarse,Photo photo,MeshCore.Cancel can)throws InterruptedException{
  Fit f=fit(coarse,photo,can);if(f.score<.62f)return 0;
  float margin=Math.max(3,Math.max(photo.r-photo.l+1,photo.b-photo.t+1)*.012f);int changed=0;
  for(int z=0;z<res;z++){MeshCore.check(can);for(int y=0;y<res;y++){
   float py=f.py(MeshCore.R*(2f*z/(res-1)-1)),px=f.px(MeshCore.R*(2f*y/(res-1)-1));boolean empty=true;
   for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++)if(photo.alpha(px+i*margin,py+j*margin)>.16f)empty=false;
   if(!empty)continue;
   for(int x=0;x<res;x++){int q=(z*res+y)*res+x;if(density[q]>=MeshCore.ISO){density[q]=MeshCore.ISO-.6f;changed++;}}
  }}return changed;
 }
 static Atlas bake(MeshCore.Mesh m,Photo photo,int side,boolean project,MeshCore.Progress progress,MeshCore.Cancel can)throws InterruptedException{return bake(m,photo,side,project,false,progress,can);}
 static Atlas bake(MeshCore.Mesh m,Photo photo,int side,boolean project,boolean polish,MeshCore.Progress progress,MeshCore.Cancel can)throws InterruptedException{
  int faces=m.ix.length/3,columns=(int)Math.ceil(Math.sqrt(faces)),tile=side/columns;
  if(tile<5){side=4096;tile=side/columns;}if(tile<5)throw new IllegalStateException("Mesh too dense for texture atlas. Try a lower resolution.");
  Fit fit=null;if(project&&photo!=null){progress.update("Aligning source photo to mesh…");fit=fit(m,photo,can);if(fit.score<.46f){progress.update("Source alignment uncertain; using neural colors instead.");}}
  if(polish)SurfacePolish.balance(m,fit,progress,can);
  TextureRegistration local=polish&&fit!=null?TextureRegistration.build(fit,can):null;
  // A low-overlap registration must never blindly stamp the photo onto the surface.
  boolean use=fit!=null&&fit.score>=.46f;int[] pixels=new int[side*side];Arrays.fill(pixels,0xff808080);
  final float s=1f/(tile-3);
  for(int face=0;face<faces;face++){if(face%512==0){MeshCore.check(can);progress.update("Baking texture "+(100*face/faces)+"%");}
   int a=m.ix[3*face]*3,b=m.ix[3*face+1]*3,c=m.ix[3*face+2]*3,ox=(face%columns)*tile,oy=(face/columns)*tile;
   for(int j=0;j<tile;j++)for(int i=0;i<tile;i++){
    float v=clamp((i-1)*s,0,1),w=clamp((j-1)*s,0,1);if(v+w>1){float sum=v+w;v/=sum;w/=sum;}float u=1-v-w;
    float r=u*m.c[a]+v*m.c[b]+w*m.c[c],g=u*m.c[a+1]+v*m.c[b+1]+w*m.c[c+1],bl=u*m.c[a+2]+v*m.c[b+2]+w*m.c[c+2];
    if(use){
     float x=u*m.p[a]+v*m.p[b]+w*m.p[c],y=u*m.p[a+1]+v*m.p[b+1]+w*m.p[c+1],z=u*m.p[a+2]+v*m.p[b+2]+w*m.p[c+2],nx=u*m.n[a]+v*m.n[b]+w*m.n[c];
     float weight=fit.visibility(x,y,z,nx)*smooth((fit.score-.43f)/.25f);
     if(weight>.001f){float px=local==null?fit.px(y):local.sourceX(y,z),py=fit.py(z);weight*=smooth((photo.alpha(px,py)-.65f)/.30f);r=mix(r,photo.color(px,py,16),weight);g=mix(g,photo.color(px,py,8),weight);bl=mix(bl,photo.color(px,py,0),weight);}
    }
    pixels[(oy+j)*side+ox+i]=0xff000000|(Math.round(clamp(r,0,1)*255)<<16)|(Math.round(clamp(g,0,1)*255)<<8)|Math.round(clamp(bl,0,1)*255);
   }
  }
  return new Atlas(side,tile,columns,pixels,fit==null?0:fit.score);
 }
}
