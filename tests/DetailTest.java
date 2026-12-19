package com.nate.oneimage3d;
import java.util.*;
public class DetailTest {
 public static void main(String[] arg)throws Exception{
  float[] pos={0,0,0,1,0,0,0,1,0,0,0,1};int[] ix={0,1,2,0,2,3,1,3,2,0,3,1};
  MeshCore.Mesh a=HumanGeometry.mesh(pos,ix),b=HumanGeometry.mesh(pos,ix);
  a.confidence=new float[]{1,0,0,0};b.confidence=new float[]{0,0,0,1};
  Arrays.fill(a.c,0);a.c[0]=1;Arrays.fill(b.c,0);b.c[11]=1;
  if(HumanDetail.combine(a,b)!=1)throw new AssertionError();
  HumanDetail.fill(a,()->false);
  if(a.c[0]!=1||a.c[11]!=1||a.c[3]<=0||a.c[5]<=0||a.c[4]!=0)throw new AssertionError("color mixing");
  MeshCore.Mesh adjusted=HumanDetail.shape(a,false,.06f,1.05f,0,()->false);
  if(!MeshDeform.valid(a,adjusted.p,()->false)||Math.abs(adjusted.p[3]+.06f)>.0001f||Math.abs(adjusted.p[4]-1.05f)>.0001f)throw new AssertionError("width");
  System.out.println("PASS second view, estimated colors, locked samples and width");
 }
}
