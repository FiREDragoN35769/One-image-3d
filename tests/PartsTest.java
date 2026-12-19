package com.nate.oneimage3d;
import java.io.*;
import java.util.*;

public class PartsTest {
 public static void main(String[] args)throws Exception{
  int w=400,h=800;
  int[] rgb=new int[w*h];float[] mask=new float[w*h];
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){
   boolean hair=y<240&&Math.abs(x-200)<55;
   mask[y*w+x]=hair||y>=130&&Math.abs(x-200)<90?1:0;
   rgb[y*w+x]=hair?0x502711:0xe0b49b;
  }
  PhotoProjection.Photo photo=new PhotoProjection.Photo(w,h,rgb,mask,110,0,290,799);
  float[] xyz={0,0,0,0,0,1.7f,.09f,.08f,1.6f,-.09f,-.08f,1.6f};
  int[] faces={0,1,2,1,3,2,0,3,1,0,2,3};
  MeshCore.Mesh body=new MeshCore.Mesh(xyz,MeshCore.normals(xyz,faces),new float[12],faces);
  MeshCore.Mesh result=HairShell.add(body,photo,()->false);
  if(result.hairStart!=faces.length)throw new AssertionError("Missing hair");
  Set<Long> edges=new HashSet<>();
  for(int i=result.hairStart;i<result.ix.length;i+=3){
   for(int j=0;j<3;j++){
    long a=result.ix[i+j],b=result.ix[i+(j+1)%3];
    if(a<4||a>=result.p.length/3||a==b)throw new AssertionError("Bad hair index");
    if(!edges.remove((b<<32)|a)&&!edges.add((a<<32)|b))throw new AssertionError("Duplicate edge");
   }
  }
  if(!edges.isEmpty())throw new AssertionError("Open hair shell");
  result.atlas=new PhotoProjection.Atlas(2048,10,204,new int[0],1);
  ByteArrayOutputStream png=new ByteArrayOutputStream();
  javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2,2,1),"PNG",png);
  for(boolean textured:new boolean[]{false,true}){
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   if(textured)TexturedGlb.writePng(result,png.toByteArray(),bytes);else MeshCore.glb(result,bytes);
   if(args.length>0)try(FileOutputStream out=new FileOutputStream(new File(args[0],"parts-"+textured+".glb"))){bytes.writeTo(out);}
  }
  Arrays.fill(rgb,0xcccccc);
  if(HairShell.add(body,photo,()->false)!=body)throw new AssertionError("Low contrast");
  System.out.println("PASS hair connectivity, low contrast fallback, both export paths");
 }
}
