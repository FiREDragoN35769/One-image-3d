package com.nate.oneimage3d;
import java.util.Arrays;
import static com.nate.oneimage3d.PhotoProjection.*;

/** Closed rings following a contrasting hair region, sampled from the rear view. */
final class HairShell {
 static final int N=48,R=46;
 static float sample(Photo p,int x,int y,int shift){
  return p.color(x,y,shift);
 }
 static int mean(Photo p,int x,int y,int d){
  int rgb=0;
  for(int k=0;k<3;k++){
   float sum=0;
   for(int i=-2;i<=2;i++)sum+=sample(p,x+i*d,y,k*8);
   rgb|=Math.round(51*sum)<<(8*k);
  }
  return rgb;
 }
 static MeshCore.Mesh add(MeshCore.Mesh m,Photo p,MeshCore.Cancel ca)throws InterruptedException{
  int h=p.b-p.t,center=(p.l+p.r)/2;
  if(h<120||p.r-p.l>h*.8f)return m;
  int y0=p.t+h/16,l=center,r=center;
  if(p.alpha(center,y0)<.6f)return m;
  while(l>0&&p.alpha(l-1,y0)>.5f)l--;
  while(r<p.w-1&&p.alpha(r+1,y0)>.5f)r++;
  center=(l+r)/2;
  if(r-l<.05f*h||r-l>.21f*h)return m;
  int hair=mean(p,center,y0,h/100),skin=mean(p,(p.l+p.r)/2,p.t+36*h/100,h/100);
  int contrast=distance(hair,skin);
  if(contrast<42)return m;
  float[] widths=new float[43];int end=0;
  for(int k=1;k<=42;k++){
   int row=p.t+k*h/100,lo=p.w,hi=-1,n=0;
   for(int x=Math.max(0,center-h/9);x<=Math.min(p.w-1,center+h/9);x++){
    int rgb=p.rgb[row*p.w+x];
    if(p.mask[row*p.w+x]>.60f&&distance(rgb,hair)<distance(rgb,skin)*1.12f&&distance(rgb,skin)>contrast*.32f){
     lo=Math.min(lo,x);hi=Math.max(hi,x);n++;
    }
   }
   if(n<h*.012f||hi-lo>n*2.5f){if(k>=6)break;continue;}
   widths[k]=.5f*(hi-lo)/h;end=k;
  }
  if(end<16)return m;
  float[] box=HumanDetail.bounds(m.p);float H=box[1],top=box[0]+H;
  float left=10,right=-10,back=10,front=-10;
  for(int j=0;j<m.p.length;j+=3){
   float t=(top-m.p[j+2])/H;if(t<.035f||t>.092f)continue;
   left=Math.min(left,m.p[j+1]);right=Math.max(right,m.p[j+1]);
   back=Math.min(back,m.p[j]);front=Math.max(front,m.p[j]);
  }
  if(right-left<.05f*H||right-left>.17f*H)return m;
  float cy=(left+right)/2;
  int base=m.p.length/3,total=base+R*N+2;
  float[] pos=Arrays.copyOf(m.p,total*3),col=Arrays.copyOf(m.c,total*3);
  int[] ix=Arrays.copyOf(m.ix,m.ix.length+R*N*6);int at=m.ix.length;
  for(int i=0;i<R;i++){
   MeshCore.check(ca);
   float s=(i+.45f)/R,t=s*end*.01f;
   int k=Math.max(1,Math.min(end-1,(int)(100*t)));
   float width=clamp((widths[k-1]+2*widths[k]+widths[k+1])*.25f,.024f,.105f);
   float cap=(float)Math.sqrt(Math.min(1,t/.045f)*(2-Math.min(1,t/.045f)));
   float taper=1-.85f*smooth((s-.84f)/.16f);
   float rad=Math.max(width,(right-left)*.55f/H*(1-smooth((t-.11f)/.07f)))*H*cap*taper;
   float shift=smooth((t-.09f)/.12f);
   float axis=cy*(1-shift*.5f);
   float rear=back;
   if(t>.075f){
    for(int j=0;j<m.p.length;j+=3){
     if(Math.abs(m.p[j+1]-axis)<.065f*H&&Math.abs((top-m.p[j+2])/H-t)<.022f)rear=Math.min(rear,m.p[j]);
    }
   }
   float centerX=mix((back+front)/2,rear-.018f*H,smooth(t/.20f));
   float thick=(.026f+.056f*(1-smooth(t/.19f)))*H*cap*taper;
   for(int a=0;a<N;a++){
    double angle=2*Math.PI*a/N;
    float u=(float)Math.sin(angle),v=(float)Math.cos(angle);
    float wave=(float)Math.cos(23*u+1.6*Math.sin(19*s+u*3));
    int j=3*(base+i*N+a);
    // Front half hollows around the face, sides wrap toward the temples.
    float hollow=smooth((t-.012f)/.025f)*(1-smooth((t-.12f)/.06f));
    pos[j]=centerX+thick*(v-.91f*hollow*Math.max(0,v)*v+.045f*wave);
    pos[j+1]=axis+rad*u*(1+.025f*wave);
    pos[j+2]=top+H*(.009f-t-.008f*s+.004f*wave*s*s);
    float px=center-u*width*h*.94f,py=p.t+t*h;
    int pixel=p.rgb[(int)py*p.w+Math.max(0,Math.min(p.w-1,(int)px))];
    for(int b=0;b<3;b++){
     int bit=16-8*b;
     float value=p.alpha(px,py)>.55f&&distance(pixel,hair)<distance(pixel,skin)*1.2f?p.color(px,py,bit):((hair>>bit)&255)/255f;
     col[j+b]=clamp(value*(1+.075f*wave),0,1);
    }
    int a0=base+i*N+a,a1=base+i*N+(a+1)%N;
    if(i>0){
     ix[at++]=a0-N;ix[at++]=a0;ix[at++]=a1;
     ix[at++]=a0-N;ix[at++]=a1;ix[at++]=a1-N;
    }
    if(i==0||i==R-1){
     int pole=i==0?total-2:total-1;
     ix[at++]=pole;ix[at++]=i==0?a0:a1;ix[at++]=i==0?a1:a0;
     for(int b=0;b<3;b++){pos[3*pole+b]+=pos[j+b]/N;col[3*pole+b]+=col[j+b]/N;}
    }
   }
  }
  pos[3*(total-2)+2]+=.002f*H;pos[3*(total-1)+2]-=.005f*H;
  MeshCore.Mesh out=new MeshCore.Mesh(pos,MeshCore.normals(pos,ix),col,ix);
  out.hairStart=m.ix.length;
  out.hairColor=hair;out.hairEnd=end*.01f;
  return out;
 }
}
