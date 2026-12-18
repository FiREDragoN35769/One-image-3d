package com.nate.oneimage3d;
import java.io.*;
import java.util.*;
/** GLB writer. Each triangle owns one padded UV island; no overlapping UVs or external image files. */
final class TexturedGlb {
 static void writePng(MeshCore.Mesh m,byte[] png,OutputStream output)throws IOException{
  int count=m.ix.length,xyz=count*12,uv=count*8,imageOffset=2*xyz+uv,padImage=(4-png.length%4)%4,bin=imageOffset+png.length+padImage;
  float[] lo={Float.MAX_VALUE,Float.MAX_VALUE,Float.MAX_VALUE},hi={-Float.MAX_VALUE,-Float.MAX_VALUE,-Float.MAX_VALUE};
  for(int v:m.ix){int q=v*3;float[] a={m.p[q+1],m.p[q+2],m.p[q]};for(int k=0;k<3;k++){lo[k]=Math.min(lo[k],a[k]);hi[k]=Math.max(hi[k],a[k]);}}
  String json="{\"asset\":{\"version\":\"2.0\",\"generator\":\"OneImage3D Human 0.2\"},\"scene\":0,\"scenes\":[{\"nodes\":[0]}],\"nodes\":[{\"mesh\":0}],\"meshes\":[{\"primitives\":[{\"attributes\":{\"POSITION\":0,\"NORMAL\":1,\"TEXCOORD_0\":2},\"material\":0}]}],\"materials\":[{\"pbrMetallicRoughness\":{\"baseColorTexture\":{\"index\":0},\"metallicFactor\":0,\"roughnessFactor\":0.85}}],\"textures\":[{\"sampler\":0,\"source\":0}],\"samplers\":[{\"magFilter\":9729,\"minFilter\":9729,\"wrapS\":33071,\"wrapT\":33071}],\"images\":[{\"bufferView\":3,\"mimeType\":\"image/png\"}],\"buffers\":[{\"byteLength\":"+bin+"}],\"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":"+xyz+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+xyz+",\"byteLength\":"+xyz+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+(2*xyz)+",\"byteLength\":"+uv+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+imageOffset+",\"byteLength\":"+png.length+"}],\"accessors\":[{\"bufferView\":0,\"componentType\":5126,\"count\":"+count+",\"type\":\"VEC3\",\"min\":"+Arrays.toString(lo)+",\"max\":"+Arrays.toString(hi)+"},{\"bufferView\":1,\"componentType\":5126,\"count\":"+count+",\"type\":\"VEC3\"},{\"bufferView\":2,\"componentType\":5126,\"count\":"+count+",\"type\":\"VEC2\"}]}";
  byte[] j=json.getBytes("UTF-8");int pad=(4-j.length%4)%4;
  DataOutputStream out=new DataOutputStream(new BufferedOutputStream(output));MeshCore.le(out,0x46546c67);MeshCore.le(out,2);MeshCore.le(out,12+8+j.length+pad+8+bin);
  MeshCore.le(out,j.length+pad);MeshCore.le(out,0x4e4f534a);out.write(j);for(int i=0;i<pad;i++)out.writeByte(32);MeshCore.le(out,bin);MeshCore.le(out,0x004e4942);
  for(float[] a:new float[][]{m.p,m.n})for(int v:m.ix){int q=v*3;MeshCore.le(out,Float.floatToIntBits(a[q+1]));MeshCore.le(out,Float.floatToIntBits(a[q+2]));MeshCore.le(out,Float.floatToIntBits(a[q]));}
  for(int i=0;i<count;i++){MeshCore.le(out,Float.floatToIntBits(m.atlas.u(i/3,i%3)));MeshCore.le(out,Float.floatToIntBits(m.atlas.v(i/3,i%3)));}
  out.write(png);for(int i=0;i<padImage;i++)out.writeByte(0);out.flush();
 }
}
