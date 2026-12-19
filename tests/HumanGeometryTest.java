package com.nate.oneimage3d;
import java.util.*;
import java.nio.*;
public class HumanGeometryTest {
 static void need(boolean b,String s){if(!b)throw new AssertionError(s);}
 static PhotoProjection.Photo photo(int w,int h,int l,int t,int r,int b){
  int[] pix=new int[w*h];Arrays.fill(pix,0xffcc3300);float[] mask=new float[pix.length];Arrays.fill(mask,1);
  return new PhotoProjection.Photo(w,h,pix,mask,l,t,r,b);
 }
 public static void main(String[] args)throws Exception{
  PhotoProjection.Photo p=photo(640,480,220,40,419,439);
  HumanGeometry.Crop c=HumanGeometry.crop(p);
  need(Math.abs(c.cliff[0])<1e-7&&Math.abs(c.cliff[1])<1e-7,"Centered CLIFF vector");
  need(c.box[0]==70&&c.box[1]==-10&&c.box[2]==500&&c.box[3]==500,"Reference fit crop "+Arrays.toString(c.box));
  byte[] crop=HumanGeometry.rgbCrop(p,c,()->false);
  int k=(144*288+144)*3;need((crop[k]&255)==204&&(crop[k+1]&255)==51&&(crop[k+2]&255)==0,"HWC RGB order");
  need((crop[0]&255)==0,"Black out-of-frame padding");
  float[] xyz={-.3f,-.3f,0,-.3f,.3f,0,.3f,-.3f,0};
  int[] ix={0,1,2};ByteBuffer b=ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);for(int f:ix)b.putInt(f);
  int[] faces=HumanGeometry.faces(Base64.getEncoder().encodeToString(b.array()),3);
  MeshCore.Mesh m=HumanGeometry.mesh(xyz,faces);
  need(Arrays.equals(faces,ix),"Face decoding");need(m.p[1]==-.3f&&m.p[2]==.3f&&m.n[0]>.99f,"Camera rotation / winding");
  boolean invalid=false;try{HumanGeometry.faces(Base64.getEncoder().encodeToString(new byte[12]),3);}catch(IllegalArgumentException e){invalid=true;}need(invalid,"Degenerate face accepted");
  boolean stopped=false;try{HumanGeometry.rgbCrop(p,c,()->true);}catch(InterruptedException e){stopped=true;}need(stopped,"Cancellation missing");
  System.out.println("PASS: crop bounds, CLIFF camera, RGB padding, faces, camera-axis rotation, cancellation");
 }
}
