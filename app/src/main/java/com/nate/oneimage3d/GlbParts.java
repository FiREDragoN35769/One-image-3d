package com.nate.oneimage3d;
import java.util.Arrays;

/** Keep body and hair independently selectable while sharing binary buffers. */
final class GlbParts {
 static String scene(MeshCore.Mesh m,boolean uv){
  StringBuilder nodes=new StringBuilder(),meshes=new StringBuilder();
  boolean split=m.hairStart>0;
  for(int part=0;part<=(split?1:0);part++){
   String name=part==0?"Body":"Hair";
   if(part>0){nodes.append(',');meshes.append(',');}
   nodes.append("{\"name\":\""+name+"\",\"mesh\":"+part+"}");
   int a=uv?3*part:0;
   meshes.append("{\"name\":\""+name+"\",\"primitives\":[{\"attributes\":{\"POSITION\":"+a+",\"NORMAL\":"+(a+1)+",\""+(uv?"TEXCOORD_0":"COLOR_0")+"\":"+(a+2)+"},"+(uv?"":"\"indices\":"+(3+part)+",")+"\"material\":0}]}");
  }
  return "\"scene\":0,\"scenes\":[{\"nodes\":["+(split?"0,1":"0")+"]}],\"nodes\":["+nodes+"],\"meshes\":["+meshes+"],";
 }
 static String accessors(MeshCore.Mesh m,boolean uv){
  java.util.StringJoiner list=new java.util.StringJoiner(",");
  int cut=m.hairStart>0?m.hairStart:m.ix.length;
  for(int start=0;start<m.ix.length;start=cut){
   int end=start==0?cut:m.ix.length;
   if(uv||start==0){
    float[] lo={Float.MAX_VALUE,Float.MAX_VALUE,Float.MAX_VALUE},hi={-Float.MAX_VALUE,-Float.MAX_VALUE,-Float.MAX_VALUE};
    int count=uv?end-start:m.p.length/3;
    for(int i=0;i<count;i++){
     int j=3*(uv?m.ix[start+i]:i);
     for(int k=0;k<3;k++){float v=m.p[j+(k+1)%3];lo[k]=Math.min(lo[k],v);hi[k]=Math.max(hi[k],v);}
    }
    for(int k=0;k<3;k++){
     int size=uv&&k==2?2:3;
     list.add("{\"bufferView\":"+k+",\"byteOffset\":"+(start*size*4)+",\"componentType\":5126,\"count\":"+count+",\"type\":\"VEC"+size+"\""+(k==0?",\"min\":"+Arrays.toString(lo)+",\"max\":"+Arrays.toString(hi):"")+"}");
    }
   }
   if(!uv)list.add("{\"bufferView\":3,\"byteOffset\":"+(start*4)+",\"componentType\":5125,\"count\":"+(end-start)+",\"type\":\"SCALAR\"}");
   if(end==m.ix.length)break;
  }
  return list.toString();
 }
}
