package com.nate.oneimage3d;
import java.util.*;
final class SurfacePolish {
 /** Smooth only the near-surface density while protecting thin positive components.
  * Two small, bounded passes reduce voxel-scale wrinkles, not large-scale geometry. */
 static void regularize(float[] d,int s,MeshCore.Progress pr,MeshCore.Cancel ca)throws InterruptedException{
  pr.update("Reducing small density spikes…");float[] next=d.clone();int ss=s*s;
  for(int pass=0;pass<2;pass++){
   for(int z=1;z<s-1;z++){MeshCore.check(ca);for(int y=1;y<s-1;y++)for(int x=1;x<s-1;x++){
    int i=(z*s+y)*s+x;float a=d[i];if(Math.abs(a-MeshCore.ISO)>1.6f){next[i]=a;continue;}
    float sum=d[i-1]+d[i+1]+d[i-s]+d[i+s]+d[i-ss]+d[i+ss];int inside=0;
    if(d[i-1]>=MeshCore.ISO)inside++;if(d[i+1]>=MeshCore.ISO)inside++;if(d[i-s]>=MeshCore.ISO)inside++;if(d[i+s]>=MeshCore.ISO)inside++;if(d[i-ss]>=MeshCore.ISO)inside++;if(d[i+ss]>=MeshCore.ISO)inside++;
    // Preserve isolated thin foreground and narrow approach gaps rather than bridging them.
    if((a>=MeshCore.ISO&&inside<=2)||(a<MeshCore.ISO&&inside>=4)){next[i]=a;continue;}
    // Never turn a decoder-supported empty sample into solid (or vice versa).
    // A one-voxel groove or thin detail must not disappear during denoising.
    float delta=PhotoProjection.clamp(.22f*(sum/6-a),-.16f,.16f);
    float candidate=a+delta;
    next[i]=((a>=MeshCore.ISO)==(candidate>=MeshCore.ISO))?candidate:a;
   }}
   System.arraycopy(next,0,d,0,d.length);
  }
 }
 /** Feature-aware surface smoothing with a maximum total displacement of 0.55 voxel. */
 static MeshCore.Mesh relax(MeshCore.Mesh m,int res,MeshCore.Progress pr,MeshCore.Cancel ca)throws InterruptedException{
  pr.update("Refining surface and protecting sharp features…");float step=2*MeshCore.R/(res-1),cap=step*.55f;
  float[] original=m.p.clone(),a=m.p.clone(),b=new float[a.length],sum=new float[a.length],weight=new float[a.length/3];int[] ix=m.ix;
  for(float lambda:new float[]{.42f,-.44f,.34f,-.36f,.28f,-.30f}){
   MeshCore.check(ca);float[] normals=MeshCore.normals(a,ix);Arrays.fill(sum,0);Arrays.fill(weight,0);
   for(int j=0;j<ix.length;j+=3){if(j%24576==0)MeshCore.check(ca);for(int k=0;k<3;k++){int u=ix[j+k],v=ix[j+(k+1)%3],uq=u*3,vq=v*3;
    float dot=normals[uq]*normals[vq]+normals[uq+1]*normals[vq+1]+normals[uq+2]*normals[vq+2];float w=.08f+.92f*PhotoProjection.smooth((dot-.15f)/.85f);
    for(int c=0;c<3;c++){sum[uq+c]+=w*a[vq+c];sum[vq+c]+=w*a[uq+c];}weight[u]+=w;weight[v]+=w;
   }}
   for(int j=0;j<weight.length;j++){int q=j*3;if(weight[j]==0){System.arraycopy(a,q,b,q,3);continue;}
    float dx=lambda*(sum[q]/weight[j]-a[q]),dy=lambda*(sum[q+1]/weight[j]-a[q+1]),dz=lambda*(sum[q+2]/weight[j]-a[q+2]);
    float norm=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);float scale=norm>step*.22f?step*.22f/norm:1;
    dx=a[q]+dx*scale-original[q];dy=a[q+1]+dy*scale-original[q+1];dz=a[q+2]+dz*scale-original[q+2];
    norm=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);scale=norm>cap?cap/norm:1;
    b[q]=original[q]+dx*scale;b[q+1]=original[q+1]+dy*scale;b[q+2]=original[q+2]+dz*scale;
   }
   float[] swap=a;a=b;b=swap;
  }
  // Revert triangles that flipped or collapsed relative to the original tessellation.
  boolean[] restore=new boolean[weight.length];
  for(int i=0;i<ix.length;i+=3){int u=ix[i]*3,v=ix[i+1]*3,w=ix[i+2]*3;float[] x=MeshCore.cross(original,u,v,w),y=MeshCore.cross(a,u,v,w);
   float dot=x[0]*y[0]+x[1]*y[1]+x[2]*y[2],old=x[0]*x[0]+x[1]*x[1]+x[2]*x[2];
   if(dot<old*.18f){restore[ix[i]]=restore[ix[i+1]]=restore[ix[i+2]]=true;}
  }
  for(int i=0;i<restore.length;i++)if(restore[i])System.arraycopy(original,3*i,a,3*i,3);
  // Restoration of shared vertices cannot introduce a new bad triangle unnoticed.
  for(int i=0;i<ix.length;i+=3){int u=ix[i]*3,v=ix[i+1]*3,w=ix[i+2]*3;float[] x=MeshCore.cross(original,u,v,w),y=MeshCore.cross(a,u,v,w);
   if(x[0]*y[0]+x[1]*y[1]+x[2]*y[2]<.12f*(x[0]*x[0]+x[1]*x[1]+x[2]*x[2]))return m;
  }
  return new MeshCore.Mesh(a,MeshCore.normals(a,ix),new float[a.length],ix);
 }
 /** Preserve the neural topology colors, sharpen modest local gradients, and learn
  * a conservative palette correction from reliably visible photo samples. No hidden
  * photo copying or mirrored features. */
 static void balance(MeshCore.Mesh m,PhotoProjection.Fit fit,MeshCore.Progress pr,MeshCore.Cancel can)throws InterruptedException{
  pr.update("Refining inferred texture colors…");int n=m.p.length/3;float[] weights=new float[n],sum=new float[m.c.length],base=m.c.clone();
  for(int i=0;i<m.ix.length;i+=3){if(i%24576==0)MeshCore.check(can);for(int k=0;k<3;k++){
   int a=m.ix[i+k],b=m.ix[i+(k+1)%3],q=a*3,r=b*3;
   float ndot=m.n[q]*m.n[r]+m.n[q+1]*m.n[r+1]+m.n[q+2]*m.n[r+2];
   float diff=Math.max(Math.abs(base[q]-base[r]),Math.max(Math.abs(base[q+1]-base[r+1]),Math.abs(base[q+2]-base[r+2])));
   float w=PhotoProjection.smooth((ndot-.15f)/.85f)*PhotoProjection.smooth((.35f-diff)/.30f);
   weights[a]+=w;weights[b]+=w;for(int j=0;j<3;j++){sum[q+j]+=w*base[r+j];sum[r+j]+=w*base[q+j];}
  }}
  for(int i=0;i<n;i++)if(weights[i]>.001f)for(int k=0;k<3;k++){int q=3*i+k;float delta=PhotoProjection.clamp(.38f*(base[q]-sum[q]/weights[i]),-.045f,.045f);m.c[q]=PhotoProjection.clamp(base[q]+delta,0,1);}
  if(fit==null||fit.score<.58f)return;
  final int side=5,nb=side*side*side;float[] count=new float[nb],residual=new float[nb*3];
  // Match similar predicted/observed colors only. Never learn a correction from
  // mismatched regions, such as a foreground feature being projected onto a different surface.
  for(int i=0;i<n;i++){if(i%8192==0)MeshCore.check(can);int q=3*i;float vis=fit.visibility(m.p[q],m.p[q+1],m.p[q+2],m.n[q]);
   if(vis<.78f)continue;float px=fit.px(m.p[q+1]),py=fit.py(m.p[q+2]);
   float r=fit.photo.color(px,py,16)-base[q],g=fit.photo.color(px,py,8)-base[q+1],b=fit.photo.color(px,py,0)-base[q+2];float diff=Math.max(Math.abs(r),Math.max(Math.abs(g),Math.abs(b)));
   if(diff>.24f)continue;float w=vis*PhotoProjection.smooth((.24f-diff)/.17f);if(w<.02f)continue;
   int bin=bin(base[q],base[q+1],base[q+2],side);count[bin]+=w;residual[bin*3]+=w*r;residual[bin*3+1]+=w*g;residual[bin*3+2]+=w*b;
  }
  for(int i=0;i<n;i++){if(i%8192==0)MeshCore.check(can);int q=3*i,idx=bin(base[q],base[q+1],base[q+2],side),r=idx%side,g=(idx/side)%side,b=idx/(side*side);float scale=0,rr=0,gg=0,bb=0;
   for(int z=Math.max(0,b-1);z<=Math.min(side-1,b+1);z++)for(int y=Math.max(0,g-1);y<=Math.min(side-1,g+1);y++)for(int x=Math.max(0,r-1);x<=Math.min(side-1,r+1);x++){
    int j=(z*side+y)*side+x;if(count[j]<8)continue;float w=1f/(1+2*(Math.abs(x-r)+Math.abs(y-g)+Math.abs(z-b)));w*=Math.min(1,count[j]/40);scale+=w;
    rr+=w*residual[3*j]/count[j];gg+=w*residual[3*j+1]/count[j];bb+=w*residual[3*j+2]/count[j];}
   if(scale>.001f){float gain=.72f*PhotoProjection.smooth((fit.score-.58f)/.26f);
    m.c[q]=PhotoProjection.clamp(m.c[q]+gain*PhotoProjection.clamp(rr/scale,-.13f,.13f),0,1);
    m.c[q+1]=PhotoProjection.clamp(m.c[q+1]+gain*PhotoProjection.clamp(gg/scale,-.13f,.13f),0,1);
    m.c[q+2]=PhotoProjection.clamp(m.c[q+2]+gain*PhotoProjection.clamp(bb/scale,-.13f,.13f),0,1);}
  }
 }
 static int bin(float r,float g,float b,int n){int a=Math.min(n-1,Math.max(0,(int)(r*n))),c=Math.min(n-1,Math.max(0,(int)(g*n))),d=Math.min(n-1,Math.max(0,(int)(b*n)));return (d*n+c)*n+a;}
}
