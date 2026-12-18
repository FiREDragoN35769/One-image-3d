package com.nate.oneimage3d;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;

final class ModelDownload {
 static final class Spec {
  final String name,hash;final long bytes;
  Spec(String name,long bytes,String hash){this.name=name;this.bytes=bytes;this.hash=hash;}
  String url(){return "https://huggingface.co/momolesang/InstantHMR/resolve/main/"+name+"?download=true";}
  File file(File dir){return new File(dir,name);}
 }
 static final Spec NETWORK=new Spec("instanthmr-medium-fit1.onnx",83175072L,"80ade00315dd38a3579c476a809efa3735374c0e127e9334d9cf05f5cf8a5311");
 static final Spec BODY=new Spec("mhr-body.onnx",12676712L,"eca2224d724f91b9e4f4bd7c86f6eafc74ab59ff0494bfb462e375cd04dac0fb");
 static final Spec[] ALL={NETWORK,BODY};
 static boolean ready(File dir){for(Spec spec:ALL)if(!ready(dir,spec))return false;return true;}
 static boolean ready(File dir,Spec spec){File f=spec.file(dir);return f.isFile()&&f.length()==spec.bytes;}
 static boolean partial(File dir){for(Spec s:ALL)if(new File(s.file(dir).getPath()+".part").isFile())return true;return false;}
 static void clearPartial(File dir){for(Spec s:ALL)new File(s.file(dir).getPath()+".part").delete();}
 static void verify(File f,Spec spec,MeshCore.Progress p,MeshCore.Cancel c)throws Exception{
  p.update("Verifying "+spec.name+"…");if(f.length()!=spec.bytes)throw new IOException("Wrong model size: "+spec.name);
  MessageDigest md=MessageDigest.getInstance("SHA-256");
  try(InputStream in=new BufferedInputStream(new FileInputStream(f))){byte[] buf=new byte[1024*1024];int n;while((n=in.read(buf))!=-1){MeshCore.check(c);md.update(buf,0,n);}}
  StringBuilder hash=new StringBuilder();for(byte b:md.digest())hash.append(String.format(Locale.US,"%02x",b&255));
  if(!spec.hash.equals(hash.toString()))throw new IOException("Model checksum mismatch. The publisher may have changed the file.");
 }
 static void download(File dir,MeshCore.Progress p,MeshCore.Cancel c)throws Exception{
  if(dir.getUsableSpace()<250L*1024*1024)throw new IOException("Free at least 250 MB for the two models.");
  for(Spec spec:ALL){MeshCore.check(c);if(!ready(dir,spec))downloadOne(dir,spec,p,c);}
 }
 static void downloadOne(File dir,Spec spec,MeshCore.Progress p,MeshCore.Cancel c)throws Exception{
  File dst=spec.file(dir),tmp=new File(dst.getPath()+".part");long off=tmp.length();
  if(off>spec.bytes){tmp.delete();off=0;}
  if(off<spec.bytes){
   HttpURLConnection conn=(HttpURLConnection)new URL(spec.url()).openConnection();conn.setConnectTimeout(30000);conn.setReadTimeout(30000);conn.setInstanceFollowRedirects(true);if(off>0)conn.setRequestProperty("Range","bytes="+off+"-");
   try{
    int code=conn.getResponseCode();
    if(code==200)off=0;
    else if(code==206){String range=conn.getHeaderField("Content-Range");if(range==null||!range.startsWith("bytes "+off+"-"))throw new IOException("Unexpected download range");}
    else throw new IOException("Model server HTTP "+code);
    try(InputStream in=conn.getInputStream();OutputStream out=new BufferedOutputStream(new FileOutputStream(tmp,off>0))){
     byte[] buf=new byte[256*1024];long total=off,last=0;int n;
     while((n=in.read(buf))!=-1){MeshCore.check(c);out.write(buf,0,n);total+=n;if(total>spec.bytes)throw new IOException("Unexpected download size");
      if(System.currentTimeMillis()-last>400){last=System.currentTimeMillis();p.update(String.format(Locale.US,"%s: %.1f / %.1f MB",spec==NETWORK?"Pose model":"Body model",total/1e6,spec.bytes/1e6));}}
    }
   }finally{conn.disconnect();}
  }
  verify(tmp,spec,p,c);if(!tmp.renameTo(dst))throw new IOException("Cannot install "+spec.name);
 }
 static void importModel(InputStream in,File dir,Spec spec,MeshCore.Progress p,MeshCore.Cancel c)throws Exception{
  File dst=spec.file(dir),tmp=new File(dst.getPath()+".import");
  if(dir.getUsableSpace()<spec.bytes+50000000L)throw new IOException("Not enough storage.");
  try{
   try(InputStream src=in;OutputStream out=new BufferedOutputStream(new FileOutputStream(tmp))){
    byte[] b=new byte[256*1024];long total=0,last=0;int n;
    while((n=src.read(b))!=-1){MeshCore.check(c);out.write(b,0,n);total+=n;if(total>spec.bytes)throw new IOException("Wrong model file.");if(System.currentTimeMillis()-last>400){last=System.currentTimeMillis();p.update("Importing "+spec.name+" "+100*total/spec.bytes+"%");}}
   }
   verify(tmp,spec,p,c);if(!tmp.renameTo(dst))throw new IOException("Cannot install imported model.");new File(dst.getPath()+".part").delete();
  }finally{tmp.delete();}
 }
}
