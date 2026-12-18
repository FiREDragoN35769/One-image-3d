package com.nate.oneimage3d;

/** Camera-space pan, orbit and zoom. World units scale with the viewport and zoom. */
final class ViewCamera {
 static final float FOV=40f, MIN=.55f, MAX=12f;
 float yaw,pitch,dist=3f,panX,panY;
 int height=1,width=1;
 void resize(int w,int h){width=Math.max(1,w);height=Math.max(1,h);}
 void reset(){yaw=pitch=panX=panY=0;dist=Math.min(MAX,Math.max(3f,3f*height/width));}
 void angle(float degrees){yaw=degrees;pitch=0;}
 void orbit(float dx,float dy){yaw=(yaw+dx*.5f)%360;pitch=Math.max(-89,Math.min(89,pitch+dy*.5f));}
 void zoom(float f){if(Float.isFinite(f)&&f>0)dist=Math.max(MIN,Math.min(MAX,dist/f));}
 void pan(float dx,float dy){float unit=(float)(2*dist*Math.tan(Math.toRadians(FOV/2))/height);panX=bound(panX-dx*unit);panY=bound(panY+dy*unit);}
 void upper(float top){yaw=pitch=panX=0;panY=top*.82f;dist=Math.max(1.15f,1.15f*height/width);}
 static float bound(float v){return Math.max(-4f,Math.min(4f,v));}
}
