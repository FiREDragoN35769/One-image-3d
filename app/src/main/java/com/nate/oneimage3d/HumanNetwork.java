package com.nate.oneimage3d;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.util.*;

/** Actual two-model inference. No generic object reconstruction or fallback mesh. */
final class HumanNetwork {
 static OrtSession.SessionOptions options()throws OrtException{
  OrtSession.SessionOptions o=new OrtSession.SessionOptions();
  o.setIntraOpNumThreads(Math.min(4,Runtime.getRuntime().availableProcessors()));o.setInterOpNumThreads(1);
  o.setMemoryPatternOptimization(false);o.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
  return o;
 }
 static OnnxTensor tensor(OrtEnvironment env,float[] a,long... shape)throws OrtException{
  return OnnxTensor.createTensor(env,FloatBuffer.wrap(a),shape);
 }
 static float[] output(OrtSession.Result r,String name,int expected)throws OrtException{
  OnnxTensor t=(OnnxTensor)r.get(name).orElseThrow(()->new IllegalStateException("Missing "+name));
  FloatBuffer b=t.getFloatBuffer();if(b.remaining()!=expected)throw new IllegalStateException("Unexpected "+name+" output length");
  float[] a=new float[expected];b.get(a);for(float f:a)if(!Float.isFinite(f))throw new IllegalStateException("Non-finite "+name+" output");return a;
 }
 static MeshCore.Mesh run(PhotoProjection.Photo photo,File network,File body,boolean project,MeshCore.Progress pr,MeshCore.Cancel ca)throws Exception{
  MeshCore.check(ca);HumanGeometry.Crop crop=HumanGeometry.crop(photo);byte[] rgb=HumanGeometry.rgbCrop(photo,crop,ca);
  OrtEnvironment env=OrtEnvironment.getEnvironment();float[] pose,shape,trans,vertices;int[] faces;
  pr.update("Estimating human pose and body shape…");
  try(OrtSession.SessionOptions opts=options();OrtSession ses=env.createSession(network.getPath(),opts)){
   Map<String,String> meta=ses.getMetadata().getCustomMetadata();
   if(!"288".equals(meta.get("image_size"))||!"1".equals(meta.get("crops"))||!"true".equals(meta.get("cliff_focal"))||!"0.9".equals(meta.get("crop_scales")))throw new IllegalStateException("Unexpected InstantHMR graph. Install the specified medium-fit1 model.");
   try(OnnxTensor image=OnnxTensor.createTensor(env,ByteBuffer.wrap(rgb),new long[]{1,288,288,3},OnnxJavaType.UINT8);
       OnnxTensor cliff=tensor(env,crop.cliff,1,3);OnnxTensor box=tensor(env,crop.box,1,4);OnnxTensor cam=tensor(env,crop.cam,1,3)){
    Map<String,OnnxTensor> feeds=new HashMap<>();feeds.put("image",image);feeds.put("cliff_cond",cliff);feeds.put("crop_box",box);feeds.put("cam",cam);
    try(OrtSession.Result r=ses.run(feeds)){pose=output(r,"mhr_params",204);shape=output(r,"shape_params",45);trans=output(r,"cam_trans",3);}
   }
  }
  MeshCore.check(ca);pr.update("Building the 18,439-vertex MHR mesh…");
  try(OrtSession.SessionOptions opts=options();OrtSession ses=env.createSession(body.getPath(),opts);
      OnnxTensor p=tensor(env,pose,1,204);OnnxTensor s=tensor(env,shape,1,45)){
   faces=HumanGeometry.faces(ses.getMetadata().getCustomMetadata().get("mesh_faces"),HumanGeometry.VERTICES);
   if(faces.length!=HumanGeometry.TRIANGLES*3)throw new IllegalStateException("Unexpected MHR triangle count");
   Map<String,OnnxTensor> feeds=new HashMap<>();feeds.put("mhr_params",p);feeds.put("shape_params",s);
   try(OrtSession.Result r=ses.run(feeds)){vertices=output(r,"vertices",HumanGeometry.VERTICES*3);}
  }
  MeshCore.check(ca);MeshCore.Mesh m=HumanGeometry.mesh(vertices,faces);
  if(project){pr.update("Projecting visible source colors only…");int count=HumanGeometry.project(m,vertices,trans,photo,crop,ca);m.geometryMode+=" • "+count+" photo-colored vertices";}
  return m;
 }
}
