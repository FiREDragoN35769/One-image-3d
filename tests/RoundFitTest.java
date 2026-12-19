package com.nate.oneimage3d;
import java.util.*;

/** Two pointed test surfaces sampled in horizontal, vertical and diagonal sections. */
public class RoundFitTest {
 static void check(float depth)throws Exception{
  int n=HumanGeometry.VERTICES;
  float[] p=new float[(n+2)*3];
  p[3*RoundFit.MID+2]=.72f;p[3*(n-1)+2]=1;
  MeshCore.I tris=new MeshCore.I();
  for(int side=0;side<2;side++){
   float cy=side==0?-.05f:.05f;
   int apex=n+side;
   p[3*apex]=depth;p[3*apex+1]=cy;p[3*apex+2]=.72f;
   for(int ring=0;ring<10;ring++)for(int a=0;a<32;a++){
    int i=side*320+ring*32+a,j=side*320+ring*32+(a+1)%32;
    double angle=a*Math.PI/16;float radius=.0048f*(ring+1);
    p[3*i]=depth*(1-radius/.05f);
    p[3*i+1]=cy+radius*(float)Math.cos(angle);
    p[3*i+2]=.72f+radius*(float)Math.sin(angle);
    if(ring==0)PelvicDetail.tri(tris,apex,i,j);
    else{PelvicDetail.tri(tris,i-32,i,j);PelvicDetail.tri(tris,i-32,j,j-32);}
   }
  }
  int[] ix=tris.array();
  MeshCore.Mesh m=new MeshCore.Mesh(p,MeshCore.normals(p,ix),new float[p.length],ix);
  MeshCore.Mesh fit=RoundFit.apply(m,0,()->false);
  if(fit==m||!MeshDeform.valid(m,fit.p,()->false))throw new AssertionError("Invalid fit");
  for(int side=0;side<2;side++)for(int a=0;a<32;a++){
   int tip=3*(n+side),rim=3*(side*320+a);
   if(fit.p[tip]-fit.p[rim] >= p[tip]-p[rim])throw new AssertionError("Point retained");
  }
  if(!Arrays.equals(m.ix,fit.ix))throw new AssertionError("Connectivity changed");
 }
 public static void main(String[] args)throws Exception{
  for(float d:new float[]{.036f,.043f,.05f,.06f,.07f})check(d);
  System.out.println("PASS rounded tips on both sides for 5 cone depths and 32 directions");
 }
}
