package com.nate.oneimage3d;
import android.content.Context;
import android.opengl.*;
import android.graphics.Bitmap;
import android.view.*;
import java.nio.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
final class MeshView extends GLSurfaceView {
 final Scene scene;float lastX,lastY,lastSpan;int lastPointers;boolean panMode;
 MeshView(Context c){super(c);setEGLContextClientVersion(2);setPreserveEGLContextOnPause(true);scene=new Scene();setRenderer(scene);setRenderMode(RENDERMODE_WHEN_DIRTY);}
 void setMesh(MeshCore.Mesh mesh){queueEvent(()->scene.set(mesh));requestRender();}
 void reset(){queueEvent(()->scene.camera.reset());requestRender();}
 void angle(float degrees){queueEvent(()->scene.camera.angle(degrees));requestRender();}
 void upper(){queueEvent(()->scene.camera.upper(scene.top));requestRender();}
 void panMode(boolean enabled){panMode=enabled;}
 void bright(boolean c){queueEvent(()->scene.bright=c);requestRender();}
 void clay(boolean c){queueEvent(()->scene.clay=c);requestRender();}
 // Average active pointer positions. Rebase when fingers enter or leave to avoid
 // jumps; two fingers always pan while their separation independently zooms.
 void track(MotionEvent e,int skip){
  float x=0,y=0;int n=0,first=-1,second=-1;
  for(int i=0;i<e.getPointerCount();i++){if(i==skip)continue;x+=e.getX(i);y+=e.getY(i);if(n==0)first=i;if(n==1)second=i;n++;}
  if(n==0){lastPointers=0;return;}
  lastX=x/n;lastY=y/n;lastPointers=n;
  lastSpan=n==2?(float)Math.hypot(e.getX(first)-e.getX(second),e.getY(first)-e.getY(second)):0;
 }
 @Override public boolean onTouchEvent(MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN: getParent().requestDisallowInterceptTouchEvent(true);track(e,-1);break;
   case MotionEvent.ACTION_POINTER_DOWN:track(e,-1);break;
   case MotionEvent.ACTION_POINTER_UP:track(e,e.getActionIndex());break;
   case MotionEvent.ACTION_MOVE:
    float ox=lastX,oy=lastY,os=lastSpan;int on=lastPointers;track(e,-1);
    if(on==lastPointers&&on>0){
     final float dx=lastX-ox,dy=lastY-oy,f=on==2&&os>8&&lastSpan>8?lastSpan/os:1;
     final boolean move=on>=2||panMode;
     queueEvent(()->{if(move){scene.camera.pan(dx,dy);scene.camera.zoom(f);}else scene.camera.orbit(dx,dy);});requestRender();
    }break;
   case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:lastPointers=0;getParent().requestDisallowInterceptTouchEvent(false);break;
  }return true;
 }
 static class Scene implements Renderer {
  final ViewCamera camera=new ViewCamera();float top;boolean clay=false,bright=false;int program,aP,aN,aC,aUV,uM,uR,uClay,uTex,uHasTex,uBright,count,tex;MeshCore.Mesh current;FloatBuffer buf;float[] projection=new float[16],view=new float[16],model=new float[16],mv=new float[16],mvp=new float[16];float cx,cy,cz,scale=1;
  void set(MeshCore.Mesh m){current=m;if(tex!=0){GLES20.glDeleteTextures(1,new int[]{tex},0);tex=0;}if(m==null){buf=null;count=0;return;}float[] min={Float.MAX_VALUE,Float.MAX_VALUE,Float.MAX_VALUE},max={-Float.MAX_VALUE,-Float.MAX_VALUE,-Float.MAX_VALUE};for(int i=0;i<m.p.length;i++) {int j=i%3;min[j]=Math.min(min[j],m.p[i]);max[j]=Math.max(max[j],m.p[i]);}
   cx=(min[1]+max[1])/2;cy=(min[2]+max[2])/2;cz=(min[0]+max[0])/2;scale=1.65f/Math.max(.001f,Math.max(max[0]-min[0],Math.max(max[1]-min[1],max[2]-min[2])));
   top=(max[2]-cy)*scale;count=m.ix.length;buf=ByteBuffer.allocateDirect(count*11*4).order(ByteOrder.nativeOrder()).asFloatBuffer();for(int i=0;i<m.ix.length;i++){int q=m.ix[i],j=q*3;for(float[] a:new float[][]{m.p,m.n}){buf.put(a[j+1]);buf.put(a[j+2]);buf.put(a[j]);}buf.put(m.c,j,3);buf.put(m.atlas==null?0:m.atlas.u(i/3,i%3));buf.put(m.atlas==null?0:m.atlas.v(i/3,i%3));}buf.flip();upload();camera.reset();
  }
  void upload(){
   if(current==null||current.atlas==null||program==0)return;
   PhotoProjection.Atlas a=current.atlas;int[] id=new int[1];GLES20.glGenTextures(1,id,0);tex=id[0];GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,tex);
   GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
   GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
   Bitmap bmp=Bitmap.createBitmap(a.pixels,a.side,a.side,Bitmap.Config.ARGB_8888);try{GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bmp,0);}finally{bmp.recycle();}
   if(GLES20.glGetError()!=GLES20.GL_NO_ERROR){GLES20.glDeleteTextures(1,new int[]{tex},0);tex=0;}
  }
  int shader(int kind,String src){int s=GLES20.glCreateShader(kind);GLES20.glShaderSource(s,src);GLES20.glCompileShader(s);int[] ok=new int[1];GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new RuntimeException(GLES20.glGetShaderInfoLog(s));return s;}
  public void onSurfaceCreated(GL10 g,EGLConfig c){GLES20.glClearColor(.035f,.075f,.068f,1);GLES20.glEnable(GLES20.GL_DEPTH_TEST);
   int v=shader(GLES20.GL_VERTEX_SHADER,"attribute vec3 p;attribute vec3 n;attribute vec3 c;attribute vec2 uv;varying vec2 texcoord;uniform mat4 mvp;uniform mat4 rot;varying vec3 col;varying vec3 nor;void main(){gl_Position=mvp*vec4(p,1.0);nor=normalize((rot*vec4(n,0.0)).xyz);col=c;texcoord=uv;}");
   int f=shader(GLES20.GL_FRAGMENT_SHADER,"precision highp float;varying vec3 col;varying vec3 nor;uniform float clay;uniform float bright;uniform float hasTex;uniform sampler2D tex;varying vec2 texcoord;void main(){vec3 normal=normalize(nor);float light=mix(0.85,0.52,clay)+mix(0.15,0.48,clay)*max(dot(normal,normalize(vec3(-0.4,0.7,1.0))),0.0);light=mix(light,0.85+0.15*max(dot(normal,vec3(0.0,0.0,1.0)),0.0),bright);vec3 source=col;if(hasTex>0.5)source=texture2D(tex,texcoord).rgb;vec3 base=mix(source,vec3(0.82,0.77,0.63),clay);gl_FragColor=vec4(base*light,1.0);}");
   program=GLES20.glCreateProgram();GLES20.glAttachShader(program,v);GLES20.glAttachShader(program,f);GLES20.glLinkProgram(program);GLES20.glDeleteShader(v);GLES20.glDeleteShader(f);aP=GLES20.glGetAttribLocation(program,"p");aN=GLES20.glGetAttribLocation(program,"n");aC=GLES20.glGetAttribLocation(program,"c");uM=GLES20.glGetUniformLocation(program,"mvp");uR=GLES20.glGetUniformLocation(program,"rot");uClay=GLES20.glGetUniformLocation(program,"clay");uBright=GLES20.glGetUniformLocation(program,"bright");aUV=GLES20.glGetAttribLocation(program,"uv");uTex=GLES20.glGetUniformLocation(program,"tex");uHasTex=GLES20.glGetUniformLocation(program,"hasTex");tex=0;upload();}
  public void onSurfaceChanged(GL10 g,int w,int h){GLES20.glViewport(0,0,w,h);camera.resize(w,h);Matrix.perspectiveM(projection,0,ViewCamera.FOV,w/(float)Math.max(1,h),.05f,50);}
  public void onDrawFrame(GL10 g){GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);if(buf==null||program==0)return;
   Matrix.setLookAtM(view,0,camera.panX,camera.panY,camera.dist,camera.panX,camera.panY,0,0,1,0);Matrix.setIdentityM(model,0);Matrix.rotateM(model,0,camera.pitch,1,0,0);Matrix.rotateM(model,0,camera.yaw,0,1,0);Matrix.scaleM(model,0,scale,scale,scale);Matrix.translateM(model,0,-cx,-cy,-cz);
   Matrix.multiplyMM(mv,0,view,0,model,0);Matrix.multiplyMM(mvp,0,projection,0,mv,0);GLES20.glUseProgram(program);GLES20.glUniformMatrix4fv(uM,1,false,mvp,0);GLES20.glUniformMatrix4fv(uR,1,false,model,0);GLES20.glUniform1f(uClay,clay?1:0);GLES20.glUniform1f(uBright,bright?1:0);GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,tex);GLES20.glUniform1i(uTex,0);GLES20.glUniform1f(uHasTex,tex!=0?1:0);
   buf.position(0);GLES20.glVertexAttribPointer(aP,3,GLES20.GL_FLOAT,false,44,buf);buf.position(3);GLES20.glVertexAttribPointer(aN,3,GLES20.GL_FLOAT,false,44,buf);buf.position(6);GLES20.glVertexAttribPointer(aC,3,GLES20.GL_FLOAT,false,44,buf);
   buf.position(9);GLES20.glVertexAttribPointer(aUV,2,GLES20.GL_FLOAT,false,44,buf);GLES20.glEnableVertexAttribArray(aUV);GLES20.glEnableVertexAttribArray(aP);GLES20.glEnableVertexAttribArray(aN);GLES20.glEnableVertexAttribArray(aC);GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,count);
  }
 }
}
