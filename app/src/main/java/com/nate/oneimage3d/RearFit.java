package com.nate.oneimage3d;

import static com.nate.oneimage3d.PhotoProjection.*;

/** Standing, upright, front/back pairs only. Coordinates are depth, lateral, up. */
final class RearFit {
 static float gauss(float t){return (float)Math.exp(-t*t);}
 static MeshCore.Mesh apply(MeshCore.Mesh m,Photo p,float depth,MeshCore.Cancel ca)throws InterruptedException{
  float[] box=HumanDetail.bounds(m.p);float H=box[1],top=box[0]+H;
  int h=p.b-p.t;
  if(h<120||p.r-p.l>h*.8f)return m;
  // Follow the central foreground run, stopping at gaps before the hands.
  float radius=0;int hits=0;
  for(int k=45;k<=52;k++){
   int y=p.t+h*k/100,x=(p.l+p.r)/2,l=x,r=x;
   if(p.alpha(x,y)<.55f)continue;
   while(l>0&&p.alpha(l-1,y)>.55f)l--;
   while(r<p.w-1&&p.alpha(r+1,y)>.55f)r++;
   float w=(r-l)*.5f/h;
   if(w>.069f&&w<.137f){radius+=w;hits++;}
  }
  if(hits<4)return m;
  radius/=hits;
  // Isolate the pelvis component inside a horizontal slab, excluding wrists.
  int[] parent=new int[m.p.length/3];int seed=-1;float nearest=10;
  for(int i=0;i<parent.length;i++){
   int j=3*i;float t=(top-m.p[j+2])/H,y=m.p[j+1]/H;
   parent[i]=t>.37f&&t<.62f?i:-1;
   float d=Math.abs(t-.49f)+Math.abs(y);
   if(d<nearest&&parent[i]>=0){nearest=d;seed=i;}
  }
  if(seed<0)return m;
  for(int f=0;f<m.ix.length;f+=3)for(int k=0;k<3;k++){
   int a=m.ix[f+k],b=m.ix[f+(k+1)%3];
   if(parent[a]>=0&&parent[b]>=0)MeshCore.unite(parent,a,b);
  }
  int root=MeshCore.root(parent,seed);
  for(int i=0;i<parent.length;i++)if(parent[i]>=0)parent[i]=MeshCore.root(parent,i);
  float l=10,r=-10,near=-10,far=10;
  for(int i=0;i<parent.length;i++){
   if(parent[i]!=root){parent[i]=-1;continue;}
   int j=i*3;float t=(top-m.p[j+2])/H;
   if(t<.46f||t>.52f)continue;
   l=Math.min(l,m.p[j+1]);r=Math.max(r,m.p[j+1]);
   near=Math.max(near,m.p[j]);far=Math.min(far,m.p[j]);
  }
  float half=(r-l)/2,c=(l+r)/2,mid=(near+far)/2;
  if(half<.065f*H||half>.155f*H||near-far<.06f*H)return m;
  float scale=clamp(radius*H/half-1,-.12f,.12f);
  float[] q=m.p.clone();
  for(int i=0;i<parent.length;i++)if(parent[i]>=0){
   int j=3*i;float t=(top-q[j+2])/H,u=(q[j+1]-c)/half;
   float back=smooth((mid+.035f*H-q[j])/(.08f*H));
   float blend=smooth((t-.39f)/.08f)*smooth((.60f-t)/.085f);
   float round=gauss((Math.abs(u)-.45f)/.47f)*gauss((t-.497f)/.051f);
   q[j]-=back*blend*round*(depth+.22f*half*scale);
   q[j+1]+=back*blend*scale*(q[j+1]-c);
  }
  return MeshDeform.safe(m,q,ca);
 }
}
