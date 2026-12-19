package com.nate.oneimage3d;
import java.util.Arrays;

public class ProfileTest {
 public static void main(String[] args)throws Exception{
  int n=32;
  float[] p=new float[101*n*3];
  int[] ix=new int[100*n*6];int k=0;
  for(int row=0;row<=100;row++)for(int a=0;a<n;a++){
   int i=row*n+a;
   double theta=2*Math.PI*a/n;
   p[3*i]=(float)(.105*Math.cos(theta)+.12*Math.max(0,1-row/20.0));
   p[3*i+1]=(float)(.13*Math.sin(theta));
   p[3*i+2]=1.7f*(1-row*.01f);
   if(row==100)continue;
   int b=row*n+(a+1)%n;
   ix[k++]=i;ix[k++]=i+n;ix[k++]=b;
   ix[k++]=b;ix[k++]=i+n;ix[k++]=b+n;
  }
  MeshCore.Mesh m=new MeshCore.Mesh(p,MeshCore.normals(p,ix),new float[p.length],ix);
  if(ProfileFit.apply(m,0,0,0,()->false)!=m)throw new AssertionError();
  for(float scale:new float[]{.5f,1}){
   MeshCore.Mesh out=ProfileFit.apply(m,scale,.06f*scale,.045f*scale,()->false);
   if(!MeshDeform.valid(m,out.p,()->false))throw new AssertionError("Invalid surface");
   int head=6*n*3,chest=(26*n+3)*3,abdomen=38*n*3;
   if(out.p[head]>=p[head]||out.p[chest]<=p[chest]||out.p[abdomen]>=p[abdomen])throw new AssertionError("Profile direction");
   for(int j=0;j<p.length;j++){
    if((j%3!=0||j>=3*n*48)&&p[j]!=out.p[j])throw new AssertionError("Unrelated change");
   }
   if(!Arrays.equals(m.ix,out.ix))throw new AssertionError("Topology");
  }
  System.out.println("PASS profile direction, neutral settings, triangle quality and lower body");
 }
}
