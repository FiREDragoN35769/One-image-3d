package com.nate.oneimage3d;
import java.io.*;
import java.nio.*;
import java.util.*;
public class HumanNetworkTest {
 public static void main(String[] args)throws Exception{
  int w=480,h=640;int[] rgb=new int[w*h];float[] mask=new float[w*h];
  int l=w,t=h,r=0,b=0;
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){
   float u=(x-w*.5f)/h,v=(y-h*.5f)/h;
   boolean in=(u*u+(v+.29f)*(v+.29f)<.065f*.065f)||(Math.abs(u)<.09f&&v>-.23f&&v<.1f)||(Math.abs(u)<.21f&&v>-.17f&&v<-.09f)||(Math.abs(Math.abs(u)-.05f)<.035f&&v>.05f&&v<.38f);
   rgb[y*w+x]=in?0xff1e5a96:0xff808080;mask[y*w+x]=in?1:0;if(in){l=Math.min(l,x);t=Math.min(t,y);r=Math.max(r,x);b=Math.max(b,y);}
  }
  PhotoProjection.Photo p=new PhotoProjection.Photo(w,h,rgb,mask,l,t,r,b);
  MeshCore.Mesh mesh=HumanNetwork.run(p,new File(args[0]),new File(args[1]),true,System.out::println,()->false);
  if(mesh.p.length!=18439*3||mesh.ix.length!=36874*3)throw new AssertionError("Unexpected real model geometry");
  MeshCore.Mesh sharp=HumanDetail.shape(mesh,true,0,1,0,()->false);
  if(java.util.Arrays.equals(sharp.p,mesh.p))throw new AssertionError("No contour change");
  if(PelvicDetail.apply(mesh,0,()->false)!=mesh)throw new AssertionError("Disabled");
  MeshCore.Mesh refined=PelvicDetail.apply(mesh,1,()->false);
  if(refined==mesh||refined.ix.length<=mesh.ix.length)throw new AssertionError("No refinement");
  MeshCore.Mesh shortLine=PelvicDetail.apply(mesh,.7f,0,0,()->false);
  MeshCore.Mesh longLine=PelvicDetail.apply(mesh,.7f,1,0,()->false);
  MeshCore.Mesh rearOnly=PelvicDetail.apply(mesh,0,0,.7f,()->false);
  if(Arrays.equals(shortLine.c,longLine.c)||Arrays.equals(shortLine.p,longLine.p))throw new AssertionError("Length inactive");
  for(int j=0;j<3;j++){
   if(rearOnly.c[5726*3+j]!=mesh.c[5726*3+j]||longLine.c[5731*3+j]!=mesh.c[5731*3+j])throw new AssertionError("Control overlap");
  }
  refined=ChestSurface.refine(refined,mesh,null,()->false);
  if(refined.ix.length<=longLine.ix.length)throw new AssertionError("No chest subdivision");
  java.util.HashMap<Long,Integer> edges=new java.util.HashMap<>();
  for(int i=0;i<refined.ix.length;i+=3)for(int k=0;k<3;k++){
   int a=refined.ix[i+k],otherIndex=refined.ix[i+(k+1)%3];
   long key=PelvicDetail.edge(a,otherIndex);
   edges.merge(key,1,Integer::sum);
  }
  for(int count:edges.values())if(count!=2)throw new AssertionError("Open edge");
  ByteArrayOutputStream plain=new ByteArrayOutputStream();
  MeshCore.glb(refined,plain);
  if(ByteBuffer.wrap(plain.toByteArray()).order(ByteOrder.LITTLE_ENDIAN).getInt(8)!=plain.size())throw new AssertionError("Invalid GLB");
  System.out.println("PASS independent controls, closed torso and pelvic refinement and untextured GLB");
  float[] original=mesh.p.clone();
  mesh=HumanDetail.apply(mesh,null,p,true,.055f,1.03f,.005f,System.out::println,()->false);
  float delta=0;for(int i=0;i<mesh.p.length;i++)delta=Math.max(delta,Math.abs(mesh.p[i]-original[i]));
  if(delta<.004f||mesh.atlas==null)throw new AssertionError("No meaningful change: "+delta);
  System.out.println("DETAIL max displacement "+delta+" "+mesh.geometryMode);
  float lo=Float.MAX_VALUE,hi=-Float.MAX_VALUE;for(int i=2;i<mesh.p.length;i+=3){lo=Math.min(lo,mesh.p[i]);hi=Math.max(hi,mesh.p[i]);}
  if(hi-lo<.3f||hi-lo>3.5f)throw new AssertionError("Implausible coordinate scale");
  ByteArrayOutputStream out=new ByteArrayOutputStream();java.awt.image.BufferedImage img=new java.awt.image.BufferedImage(2048,2048,java.awt.image.BufferedImage.TYPE_INT_ARGB);
  img.setRGB(0,0,2048,2048,mesh.atlas.pixels,0,2048);
  ByteArrayOutputStream png=new ByteArrayOutputStream();javax.imageio.ImageIO.write(img,"PNG",png);
  TexturedGlb.writePng(mesh,png.toByteArray(),out);
  byte[] bytes=out.toByteArray();ByteBuffer header=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
  if(header.getInt()!=0x46546c67||header.getInt()!=2||header.getInt()!=bytes.length)throw new AssertionError("GLB invalid");
  System.out.printf("PASS: real Java ONNX pipeline produced %,d vertices, %,d triangles, height %.3fm, GLB %,d bytes%n",mesh.p.length/3,mesh.ix.length/3,hi-lo,bytes.length);
 }
}
