package com.nate.oneimage3d;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
public class MainActivity extends Activity {
 static final int BG=0xff081513,PANEL=0xff102521,JADE=0xff39d6a2,GOLD=0xffe5cc8e,INK=0xfff2f6ed,MUTE=0xffa3b7ad;
 static final int PHOTO=101,NETWORK=102,EXPORT=103,BODY=104;
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 static final int EXTRA=105;
 Bitmap rear;Button addRear,clearRear;CheckBox contours;SeekBar lean,width,crown,depth,posture,chest,abdomen,spacing,drop,registration,pelvic,creaseLength,rearDimple;CheckBox shell,fit,roundFit;
 SeekBar slider(LinearLayout card,String title,int min,int max,int initial,String units){
  TextView value=text(title+"  "+initial+units,14,INK,false);add(card,value,-2,9);
  SeekBar bar=new SeekBar(this);bar.setMax(max-min);bar.setProgress(initial-min);add(card,bar,40,1);
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar b,int n,boolean user){value.setText(title+"  "+(n+min)+units);}
   public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
  });return bar;
 }
 Bitmap photo;MeshCore.Mesh mesh;MeshView viewer;ImageView preview;TextView modelStatus,sourceLabel,progress,stats;Button download,importBtn,importBody,pick,generate,save,cancel,reset,discard,panButton,upperButton;CheckBox background,clay,project,bright;ProgressBar spinner;ScrollView scroll;
 volatile boolean cancelled,busy;File modelDir;String filename="model";boolean destroyed=false,panEnabled=false;
 int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 GradientDrawable box(int color,int border,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));if(border!=0)g.setStroke(dp(1),border);return g;}
 TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);t.setIncludeFontPadding(true);return t;}
 LinearLayout vertical(){LinearLayout v=new LinearLayout(this);v.setOrientation(1);return v;}
 LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setOrientation(0);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
 void add(LinearLayout p,View v,int height,int top){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));lp.topMargin=dp(top);p.addView(v,lp);}
 void half(LinearLayout r,View v,boolean second){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(49),1);if(second)lp.leftMargin=dp(8);r.addView(v,lp);}
 Button button(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTypeface(android.graphics.Typeface.DEFAULT,1);b.setTextColor(primary?BG:INK);b.setBackground(box(primary?JADE:0xff1b3731,primary?0:0xff426258,10));b.setPadding(dp(8),0,dp(8),0);b.setStateListAnimator(null);return b;}
 LinearLayout card(LinearLayout root,String title){LinearLayout c=vertical();c.setPadding(dp(16),dp(15),dp(16),dp(16));c.setBackground(box(PANEL,0xff35544a,16));add(root,c,-2,14);add(c,text(title,18,GOLD,true),-2,0);return c;}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  File models=new File(getFilesDir(),"models");models.mkdirs();modelDir=models;
  scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);LinearLayout root=vertical();root.setPadding(dp(16),dp(19),dp(16),dp(22));scroll.addView(root);setContentView(scroll);
  add(root,text("OneImage3D Human",27,INK,true),-2,0);add(root,text("InstantHMR experiment • v0.8",14,JADE,false),-2,2);
  LinearLayout c=card(root,"Neural engine");modelStatus=text("",14,MUTE,false);add(c,modelStatus,-2,5);
  LinearLayout r=row();download=button("Download models • 96 MB",true);add(c,download,52,10);
  r=row();importBtn=button("Import pose ONNX",false);importBody=button("Import body ONNX",false);half(r,importBtn,false);half(r,importBody,true);add(c,r,-2,8);
  discard=button("Delete partial download",false);add(c,discard,44,8);
  download.setOnClickListener(v->license(()->startDownload()));
  importBtn.setOnClickListener(v->license(()->open(NETWORK,"*/*")));importBody.setOnClickListener(v->license(()->open(BODY,"*/*")));discard.setOnClickListener(v->{ModelDownload.clearPartial(modelDir);refresh();progress.setText("Partial download cleared.");});
  c=card(root,"Source image");sourceLabel=text("Choose a full-body picture of one consenting adult, with the entire figure visible.",14,MUTE,false);add(c,sourceLabel,-2,5);
  preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setBackground(box(0xff091b17,0xff315148,12));preview.setVisibility(View.GONE);add(c,preview,185,9);
  pick=button("Choose image",false);add(c,pick,48,10);pick.setOnClickListener(v->open(PHOTO,"image/*"));
  background=new CheckBox(this);background.setText("Detect person bounds automatically");background.setTextColor(INK);background.setChecked(true);add(c,background,-2,8);
  addRear=button("Add back photo (optional)",false);add(c,addRear,50,8);
  clearRear=button("Remove back photo",false);add(c,clearRear,46,6);
  addRear.setOnClickListener(v->open(EXTRA,"image/*"));clearRear.setOnClickListener(v->{if(rear!=null)rear.recycle();rear=null;invalidatePreview();refresh();});
  c=card(root,"Human reconstruction");add(c,text("Use a standing figure for shape controls. Changes apply when you generate. Unseen colors are estimated.",13,MUTE,false),-2,8);
  project=new CheckBox(this);project.setText("2K photo texture and blended back color");project.setTextColor(INK);project.setChecked(true);add(c,project,-2,8);
  contours=new CheckBox(this);contours.setText("Enhance existing contours");contours.setChecked(true);contours.setTextColor(INK);add(c,contours,-2,4);
  posture=slider(c,"Straighten head and shoulders",0,100,80,"%");
  roundFit=new CheckBox(this);roundFit.setText("Round chest contours");roundFit.setChecked(true);roundFit.setTextColor(INK);add(c,roundFit,-2,4);
  chest=slider(c,"Chest projection",0,60,32," mm");
  spacing=slider(c,"Chest spacing per side",0,18,11," mm");
  drop=slider(c,"Lower chest curve",0,30,16," mm");
  registration=slider(c,"Center chest texture",0,180,130,"%");
  abdomen=slider(c,"Flatten abdomen",0,45,24," mm");
  add(c,text("Turn off rounding and set these six controls to zero for the previous profile. Generate again after changes.",13,MUTE,false),-2,4);
  lean=slider(c,"Move upper body back",-10,15,0," cm");
  width=slider(c,"Overall width",85,115,100,"%");
  crown=slider(c,"Crown volume",0,18,0," mm");
  fit=new CheckBox(this);fit.setText("Fit hips to back photo");fit.setChecked(true);fit.setTextColor(INK);add(c,fit,-2,4);
  depth=slider(c,"Rear depth adjustment",-20,45,18," mm");
  shell=new CheckBox(this);shell.setText("Build 3D hair from back photo");shell.setChecked(true);shell.setTextColor(INK);add(c,shell,-2,4);
  pelvic=slider(c,"Center crease depth",0,100,0,"%");
  creaseLength=slider(c,"Center crease length",0,100,90,"%");
  rearDimple=slider(c,"Rear indentation",0,100,0,"%");
  Button resetShape=button("Reset shape controls",false);add(c,resetShape,46,4);resetShape.setOnClickListener(v->{roundFit.setChecked(true);posture.setProgress(80);chest.setProgress(32);spacing.setProgress(11);drop.setProgress(16);registration.setProgress(130);pelvic.setProgress(0);creaseLength.setProgress(90);rearDimple.setProgress(0);abdomen.setProgress(24);lean.setProgress(10);width.setProgress(15);crown.setProgress(0);depth.setProgress(38);fit.setChecked(true);shell.setChecked(true);contours.setChecked(true);});
  generate=button("Generate human mesh",true);add(c,generate,54,12);generate.setOnClickListener(v->generate());
  spinner=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);spinner.setIndeterminate(true);spinner.setVisibility(View.GONE);add(c,spinner,8,9);progress=text("Ready when a model and image are selected.",14,MUTE,false);progress.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);add(c,progress,-2,9);cancel=button("Cancel operation",false);cancel.setVisibility(View.GONE);add(c,cancel,44,8);cancel.setOnClickListener(v->{cancelled=true;progress.setText("Cancelling at the next safe checkpoint…");});
  c=card(root,"3D preview");stats=text("No generated mesh yet.",13,MUTE,false);add(c,stats,-2,5);
  viewer=new MeshView(this);
  r=row();panButton=button("Switch to pan",false);upperButton=button("Upper close-up",false);half(r,panButton,false);half(r,upperButton,true);add(c,r,-2,7);panButton.setOnClickListener(v->{panEnabled=!panEnabled;viewer.panMode(panEnabled);panButton.setText(panEnabled?"Switch to orbit":"Switch to pan");});upperButton.setOnClickListener(v->viewer.upper());
  add(c,viewer,310,10);add(c,text("One finger: orbit or pan • two fingers: pan and pinch to zoom",13,MUTE,false),-2,5);
  r=row();reset=button("Reset view",false);half(r,reset,false);clay=new CheckBox(this);clay.setText("Clay view");clay.setTextColor(INK);clay.setChecked(true);viewer.clay(true);half(r,clay,true);add(c,r,-2,7);reset.setOnClickListener(v->viewer.reset());clay.setOnCheckedChangeListener((v,on)->viewer.clay(on));
  bright=new CheckBox(this);bright.setText("Bright inspection light (preview only)");bright.setTextColor(INK);add(c,bright,-2,7);bright.setOnCheckedChangeListener((v,on)->viewer.bright(on));
  r=row();String[] viewNames={"Front","Left","Back","Right"};float[] angles={0,90,180,-90};
  for(int i=0;i<viewNames.length;i++){Button view=button(viewNames[i],false);final float angle=angles[i];half(r,view,i>0);view.setOnClickListener(v->viewer.angle(angle));}add(c,r,-2,7);
  save=button("Export GLB",true);add(c,save,52,10);save.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("model/gltf-binary").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,filename+".glb");startActivityForResult(i,EXPORT);});
  add(root,text("On-device InstantHMR medium-fit1 • MHR • Non-commercial research prototype",12,MUTE,false),-2,16);
  TextView credits=text("Model credits & SAM License",13,JADE,true);add(root,credits,-2,8);credits.setOnClickListener(v->showLicense(null));

  refresh();
 }
 void open(int code,String type){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,code);}catch(Exception e){progress.setText("No file picker available.");}}
 void refresh(){boolean ready=ModelDownload.ready(modelDir);boolean pose=ModelDownload.ready(modelDir,ModelDownload.NETWORK),body=ModelDownload.ready(modelDir,ModelDownload.BODY);
  modelStatus.setText(ready?"●  Both models installed — ready offline":"Pose model "+(pose?"✓":"missing")+" • Body model "+(body?"✓":"missing"));modelStatus.setTextColor(ready?JADE:MUTE);
  addRear.setEnabled(!busy&&photo!=null);addRear.setText(rear==null?"Add back photo (optional)":"Back photo loaded • Replace");clearRear.setVisibility(rear==null?View.GONE:View.VISIBLE);clearRear.setEnabled(!busy);
  contours.setEnabled(!busy);roundFit.setEnabled(!busy);posture.setEnabled(!busy);chest.setEnabled(!busy);spacing.setEnabled(!busy);drop.setEnabled(!busy);registration.setEnabled(!busy);pelvic.setEnabled(!busy);creaseLength.setEnabled(!busy);rearDimple.setEnabled(!busy);abdomen.setEnabled(!busy);lean.setEnabled(!busy);width.setEnabled(!busy);crown.setEnabled(!busy);depth.setEnabled(!busy);fit.setEnabled(!busy);shell.setEnabled(!busy);
  importBtn.setVisibility(pose?View.GONE:View.VISIBLE);importBody.setVisibility(body?View.GONE:View.VISIBLE);
  download.setText(ready?"Models installed":ModelDownload.partial(modelDir)?"Resume model download":"Download models • 96 MB");download.setEnabled(!busy&&!ready);importBtn.setEnabled(!busy&&!pose);importBody.setEnabled(!busy&&!body);
  discard.setVisibility(!busy&&ModelDownload.partial(modelDir)?View.VISIBLE:View.GONE);pick.setEnabled(!busy);background.setEnabled(!busy);project.setEnabled(!busy);generate.setEnabled(!busy&&ready&&photo!=null);save.setEnabled(!busy&&mesh!=null);
  spinner.setVisibility(busy?View.VISIBLE:View.GONE);cancel.setVisibility(busy?View.VISIBLE:View.GONE);reset.setEnabled(mesh!=null);panButton.setEnabled(mesh!=null);upperButton.setEnabled(mesh!=null);clay.setEnabled(mesh!=null);bright.setEnabled(mesh!=null);generate.setAlpha(generate.isEnabled()?1:.45f);save.setAlpha(save.isEnabled()?1:.55f);download.setAlpha(download.isEnabled()?1:.55f);
 }
 void license(Runnable action){
  new AlertDialog.Builder(this).setTitle("Model setup • 96 MB").setMessage("This downloads (or imports) two third-party models for non-commercial research use under the SAM License. Allow at least 250 MB of free storage on this phone. Photos are processed locally.").setNeutralButton("Read license",(d,w)->showLicense(action)).setPositiveButton("Agree and continue",(d,w)->action.run()).setNegativeButton("Cancel",null).show();
 }
 void showLicense(Runnable action){
  String terms="InstantHMR: NaturalPad Studio / Mohamed Adjel, Kahina Chalabi and Vincent Bonnet. Momentum Human Rig and SAM materials: Meta. Medium weights are non-commercial only. ";
  try(InputStream in=getAssets().open("licenses/InstantHMR-SAM.txt");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);terms+="\n\n"+out.toString("UTF-8");}catch(IOException e){terms+="Full license: https://huggingface.co/momolesang/InstantHMR/blob/main/LICENSE";}
  AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle("Model terms").setMessage(terms);
  if(action==null)d.setPositiveButton("Close",null);else d.setPositiveButton("Agree and continue",(dialog,w)->action.run()).setNegativeButton("Cancel",null);
  d.show();
 }
 interface Task{void run()throws Exception;}
 void start(String label,Task t){if(busy)return;busy=true;cancelled=false;progress.setText(label);refresh();worker.execute(()->{try{t.run();}catch(InterruptedException e){post("Cancelled.");}catch(OutOfMemoryError e){post("Out of memory. Close other apps and try again.");}catch(Throwable e){String m=e.getMessage();post("Error: "+(m==null?e.getClass().getSimpleName():m));}finally{runOnUiThread(()->{if(!destroyed){busy=false;refresh();}});}});}
 void post(String s){runOnUiThread(()->{if(!destroyed)progress.setText(s);});}
 boolean stop(){return cancelled||destroyed;}
 void startDownload(){start("Preparing download…",()->{ModelDownload.download(modelDir,this::post,this::stop);post("Both models verified and installed; ready for offline use.");});}
 void invalidatePreview(){mesh=null;viewer.setMesh(null);stats.setText("Photo changed. Generate a new mesh.");}
 void generate(){
  if(photo==null||!ModelDownload.ready(modelDir))return;boolean round=roundFit.isChecked(),frame=background.isChecked(),color=project.isChecked();Bitmap input=photo,extra=rear;float length=creaseLength.getProgress()*.01f,indentation=rearDimple.getProgress()*.01f,detail=pelvic.getProgress()*.01f,alignment=registration.getProgress()*.01f,spread=spacing.getProgress()*.001f,lower=drop.getProgress()*.001f;float straighten=posture.getProgress()*.01f,projection=chest.getProgress()*.001f,flatten=abdomen.getProgress()*.001f;boolean createHair=shell.isChecked(),fitRear=fit.isChecked();float rearDepth=(depth.getProgress()-20)*.001f;boolean sharp=contours.isChecked();float back=(lean.getProgress()-10)*.01f,wide=(width.getProgress()+85)/100f,hair=crown.getProgress()*.001f;
  start("Preparing single-person crop…",()->{
   PhotoProjection.Photo source=HumanInput.prepare(this,input,frame,this::post,this::stop);
   MeshCore.Mesh raw=HumanNetwork.run(source,ModelDownload.NETWORK.file(modelDir),ModelDownload.BODY.file(modelDir),color,this::post,this::stop);
   MeshCore.Mesh view2=null;PhotoProjection.Photo other=null;
   if(extra!=null){
    post("Fitting the second view…");other=HumanInput.prepare(this,extra,frame,this::post,this::stop);
    if(color)view2=HumanNetwork.run(other,ModelDownload.NETWORK.file(modelDir),ModelDownload.BODY.file(modelDir),true,this::post,this::stop);
   }
   MeshCore.Mesh m=HumanDetail.apply(raw,view2,source,other,fitRear,rearDepth,createHair,straighten,projection,flatten,spread,lower,alignment,detail,length,indentation,round,sharp,back,wide,hair,this::post,this::stop);
   MeshCore.check(this::stop);
   runOnUiThread(()->{if(destroyed)return;mesh=m;viewer.setMesh(m);clay.setChecked(!color);viewer.clay(!color);stats.setText(String.format(java.util.Locale.US,"%,d vertices • %,d triangles\n%s",m.p.length/3,m.ix.length/3,m.geometryMode));progress.setText("Generated. Inspect the geometry, then export GLB.");refresh();});
  });
 }
 String displayName(Uri uri){try(android.database.Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return "model";}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
  if(request==PHOTO||request==EXTRA){start("Opening photo…",()->{Bitmap image;
    if(Build.VERSION.SDK_INT>=28){image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);int w=info.getSize().getWidth(),h=info.getSize().getHeight();float factor=Math.min(1,2048f/Math.max(w,h));decoder.setTargetSize(Math.max(1,(int)(w*factor)),Math.max(1,(int)(h*factor)));});}
    else{BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opt);}opt.inJustDecodeBounds=false;opt.inSampleSize=1;while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>2048)opt.inSampleSize*=2;try(InputStream in=getContentResolver().openInputStream(uri)){image=BitmapFactory.decodeStream(in,null,opt);}}
    if(image==null)throw new IOException("Could not decode image.");String name=displayName(uri);runOnUiThread(()->{if(destroyed){image.recycle();return;}if(request==EXTRA){if(rear!=null)rear.recycle();rear=image;invalidatePreview();project.setChecked(true);progress.setText("Back photo loaded. Generate to combine views.");refresh();return;}if(rear!=null){rear.recycle();rear=null;}Bitmap prev=photo;photo=image;filename=name.replaceFirst("\\.[^.]+$","").replaceAll("[^A-Za-z0-9_-]","_");if(filename.isEmpty())filename="model";preview.setImageBitmap(image);preview.setVisibility(View.VISIBLE);sourceLabel.setText(name);if(prev!=null)prev.recycle();mesh=null;viewer.setMesh(null);stats.setText("No generated mesh yet.");progress.setText("Image loaded.");refresh();});});}
  else if(request==NETWORK||request==BODY){ModelDownload.Spec spec=request==NETWORK?ModelDownload.NETWORK:ModelDownload.BODY;start("Importing model…",()->{InputStream in=getContentResolver().openInputStream(uri);if(in==null)throw new IOException("Cannot open model.");ModelDownload.importModel(in,modelDir,spec,this::post,this::stop);post("Model verified and installed.");});}
  else if(request==EXPORT&&mesh!=null){MeshCore.Mesh m=mesh;start("Writing GLB…",()->{try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Cannot create file.");writeTextured(m,out);}post("GLB saved: "+displayName(uri));});}
 }
 static void writeTextured(MeshCore.Mesh m,OutputStream out)throws IOException{
  if(m.atlas==null){MeshCore.glb(m,out);return;}
  Bitmap bmp=Bitmap.createBitmap(m.atlas.pixels,m.atlas.side,m.atlas.side,Bitmap.Config.ARGB_8888);ByteArrayOutputStream png=new ByteArrayOutputStream();
  try{if(!bmp.compress(Bitmap.CompressFormat.PNG,100,png))throw new IOException("Cannot encode texture.");}finally{bmp.recycle();}
  TexturedGlb.writePng(m,png.toByteArray(),out);
 }
 @Override protected void onResume(){super.onResume();if(viewer!=null)viewer.onResume();}
 @Override protected void onPause(){if(viewer!=null)viewer.onPause();super.onPause();}
 @Override protected void onDestroy(){destroyed=true;cancelled=true;worker.shutdownNow();super.onDestroy();}
}
