package com.nate.oneimage3d;
import android.content.Context;
import android.graphics.*;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.util.*;
/** Derive a tight single-person bounding region; never send the photo off device. */
final class HumanInput {
 static void asset(Context c,String name,File file)throws IOException{if(file.isFile()&&file.length()>0)return;File temp=new File(file.getPath()+".tmp");try(InputStream in=c.getAssets().open(name);OutputStream out=new FileOutputStream(temp)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}if(!temp.renameTo(file))throw new IOException("Cannot save "+name);}
 static PhotoProjection.Photo prepare(Context c,Bitmap original,boolean remove,MeshCore.Progress pr,MeshCore.Cancel ca)throws Exception{
  final int w=original.getWidth(),h=original.getHeight();int[] pix=new int[w*h];original.getPixels(pix,0,w,0,0,w,h);
  float[] alpha=new float[pix.length];boolean transparent=false;
  for(int k=0;k<pix.length;k++){alpha[k]=Color.alpha(pix[k])/255f;if(alpha[k]<.95f)transparent=true;}
  if(remove&&!transparent&&!PhotoProjection.plainMask(pix,w,h,alpha)){
   pr.update("Separating subject from background…");File b=new File(c.getFilesDir(),"u2netp.onnx");asset(c,"u2netp.onnx",b);
   Bitmap small=Bitmap.createScaledBitmap(original,320,320,true);int[] p=new int[320*320];small.getPixels(p,0,320,0,0,320,320);if(small!=original)small.recycle();
   float[] a=new float[3*p.length];float[] mean={.485f,.456f,.406f},std={.229f,.224f,.225f};int max=1;
   for(int n:p)max=Math.max(max,Math.max(Color.red(n),Math.max(Color.green(n),Color.blue(n))));
   for(int k=0;k<p.length;k++){a[k]=(Color.red(p[k])/(float)max-mean[0])/std[0];a[k+p.length]=(Color.green(p[k])/(float)max-mean[1])/std[1];a[k+2*p.length]=(Color.blue(p[k])/(float)max-mean[2])/std[2];}
   OrtEnvironment env=OrtEnvironment.getEnvironment();float[] mask;
   try(OrtSession.SessionOptions op=HumanNetwork.options();OrtSession ses=env.createSession(b.getPath(),op);OnnxTensor t=OnnxTensor.createTensor(env,FloatBuffer.wrap(a),new long[]{1,3,320,320});OrtSession.Result r=ses.run(Collections.singletonMap("input.1",t))){FloatBuffer f=((OnnxTensor)r.get(0)).getFloatBuffer();mask=new float[f.remaining()];f.get(mask);}
   float lo=Float.POSITIVE_INFINITY,hi=-Float.MAX_VALUE;for(float f:mask){lo=Math.min(lo,f);hi=Math.max(hi,f);}if(hi-lo<1e-6f)throw new IllegalStateException("Could not separate subject. Try disabling background removal.");
   for(int k=0;k<mask.length;k++)mask[k]=(mask[k]-lo)/(hi-lo);
   int[] mp=new int[mask.length];for(int k=0;k<mp.length;k++){int q=Math.round(mask[k]*255);mp[k]=Color.rgb(q,q,q);}
   Bitmap mb=Bitmap.createBitmap(mp,320,320,Bitmap.Config.ARGB_8888),scaled=Bitmap.createScaledBitmap(mb,w,h,true);scaled.getPixels(pix,0,w,0,0,w,h);for(int k=0;k<pix.length;k++)alpha[k]=Color.red(pix[k])/255f;if(scaled!=mb)scaled.recycle();mb.recycle();original.getPixels(pix,0,w,0,0,w,h);
  }
  MeshCore.check(ca);
  int l=w,r=-1,t=h,b=-1;
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){int k=y*w+x;if(alpha[k]>.35f){l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);}}
  if(r<l||b<t)throw new IllegalArgumentException("No visible subject detected.");
  return new PhotoProjection.Photo(w,h,pix,alpha,l,t,r,b);
 }
}
