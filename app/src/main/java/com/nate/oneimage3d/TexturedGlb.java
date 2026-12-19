package com.nate.oneimage3d;
import java.io.*;
/** GLB writer. Each triangle owns one padded UV island; no overlapping UVs or external image files. */
final class TexturedGlb {
 static void writePng(MeshCore.Mesh m,byte[] png,OutputStream output)throws IOException{
  int count=m.ix.length,xyz=count*12,uv=count*8,imageOffset=2*xyz+uv,padImage=(4-png.length%4)%4,bin=imageOffset+png.length+padImage;
  String json="{\"asset\":{\"version\":\"2.0\",\"generator\":\"OneImage3D Human 0.8\"}," + GlbParts.scene(m,true) + "\"materials\":[{\"pbrMetallicRoughness\":{\"baseColorTexture\":{\"index\":0},\"metallicFactor\":0,\"roughnessFactor\":0.85}}],\"textures\":[{\"sampler\":0,\"source\":0}],\"samplers\":[{\"magFilter\":9729,\"minFilter\":9729,\"wrapS\":33071,\"wrapT\":33071}],\"images\":[{\"bufferView\":3,\"mimeType\":\"image/png\"}],\"buffers\":[{\"byteLength\":"+bin+"}],\"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":"+xyz+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+xyz+",\"byteLength\":"+xyz+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+(2*xyz)+",\"byteLength\":"+uv+",\"target\":34962},{\"buffer\":0,\"byteOffset\":"+imageOffset+",\"byteLength\":"+png.length+"}],\"accessors\":[" + GlbParts.accessors(m,true) + "]}";
  byte[] j=json.getBytes("UTF-8");int pad=(4-j.length%4)%4;
  DataOutputStream out=new DataOutputStream(new BufferedOutputStream(output));MeshCore.le(out,0x46546c67);MeshCore.le(out,2);MeshCore.le(out,12+8+j.length+pad+8+bin);
  MeshCore.le(out,j.length+pad);MeshCore.le(out,0x4e4f534a);out.write(j);for(int i=0;i<pad;i++)out.writeByte(32);MeshCore.le(out,bin);MeshCore.le(out,0x004e4942);
  for(float[] a:new float[][]{m.p,m.n})for(int v:m.ix){int q=v*3;MeshCore.le(out,Float.floatToIntBits(a[q+1]));MeshCore.le(out,Float.floatToIntBits(a[q+2]));MeshCore.le(out,Float.floatToIntBits(a[q]));}
  for(int i=0;i<count;i++){MeshCore.le(out,Float.floatToIntBits(m.atlas.u(i/3,i%3)));MeshCore.le(out,Float.floatToIntBits(m.atlas.v(i/3,i%3)));}
  out.write(png);for(int i=0;i<padImage;i++)out.writeByte(0);out.flush();
 }
}
