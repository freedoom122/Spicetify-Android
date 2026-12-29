package com.veyrion.spice;
import android.app.*;
import android.content.*;
import android.widget.*;

import android.net.Uri;
import android.os.*;
import android.webkit.*;



import java.io.*;
import java.util.concurrent.*;
import org.json.*;

public final class Main extends Activity {
 static final String ORIGIN="https://spice.invalid/";
 private WebView web;
 private WebPlayer player;
 private boolean inPlayer;
 private final Handler ticker=new Handler(Looper.getMainLooper());
 private final Runnable tick=new Runnable(){
  @Override public void run(){
   if(gone||web==null)return;
   web.evaluateJavascript("window.wake && wake()",null);
   ticker.postDelayed(this,1500);
  }
 };
 private final ExecutorService io=Executors.newFixedThreadPool(3);
 private int picker=-1;
 private boolean pickingLyrics;
 private String pane="Settings";

 private volatile boolean gone;
 private SharedPreferences store;
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  getSharedPreferences("private",0).edit().clear().apply();

  store=getSharedPreferences("plugins",0);
  web=new WebView(this);web.setBackgroundColor(0xff101010);
  FrameLayout root=new FrameLayout(this);
  root.addView(web);
  setContentView(root);
  root.setOnApplyWindowInsetsListener((v,i)->{
   v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
   return i.consumeSystemWindowInsets();
  });
  WebSettings w=web.getSettings();w.setJavaScriptEnabled(true);
  w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setAllowUniversalAccessFromFileURLs(false);
  w.setAllowFileAccessFromFileURLs(false);w.setBlockNetworkLoads(true);
  w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  CookieManager.getInstance().setAcceptCookie(true);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
    return new WebResourceResponse("text/plain","utf-8",new ByteArrayInputStream(new byte[0]));
   }
  });
  web.addJavascriptInterface(new Bridge(),"Device");
  try{web.loadDataWithBaseURL(ORIGIN,Net.read(getAssets().open("index.html"),100000).replace("APP_SOURCE",Net.read(getAssets().open("app.js"),200000)),"text/html","UTF-8",null);}
  catch(Exception e){finish();return;}
  try{player=new WebPlayer(this,Net.read(getAssets().open("player.js"),32000));}
  catch(Exception e){finish();return;}
  root.addView(player);
  if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
   android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::navigateBack);
  String target=getIntent().getStringExtra("screen");
  if("Login".equals(target)||"Player".equals(target))player(target);
  else if("Plugins".equals(target)||!store.getBoolean("launch",true))settings();
  else player("Player");
 }
 void settings(){
  showPane("Settings");
 }
 void showPane(String target){
  inPlayer=false;pane=target;
  web.bringToFront();web.requestFocus();
  web.evaluateJavascript("window.openSettings && openSettings("+JSONObject.quote(target)+")",null);
 }
 private void player(String page){
  inPlayer=true;player.open(page);
 }
 @Override protected void onResume(){
  super.onResume();if(player!=null)player.resume();
  if(web!=null){web.onResume();ticker.removeCallbacks(tick);ticker.post(tick);}
 }
 @Override protected void onPause(){
  ticker.removeCallbacks(tick);if(player!=null)player.pause();if(web!=null)web.onPause();super.onPause();
 }
 @Override public void onBackPressed(){navigateBack();}
 private void navigateBack(){
  if(inPlayer&&player.back())return;
  if(!inPlayer&&"Verse".equals(pane)){settings();return;}
  if(!inPlayer&&player.started()){player("Player");return;}
  finish();
 }
 @Override protected void onDestroy(){
  gone=true;ticker.removeCallbacks(tick);io.shutdownNow();if(player!=null)player.destroy();web.destroy();super.onDestroy();
 }
 void reply(int id,String value,String error){
  runOnUiThread(()->{if(!gone)web.evaluateJavascript("receive("+id+","+JSONObject.quote(value)+","+JSONObject.quote(error)+")",null);});
 }
 private String action(String op,String arg)throws Exception{
  switch(op){
   case "preferences":return new JSONObject().put("launch",store.getBoolean("launch",true)).toString();
   case "verse-read":case "verse-write":{
    JSONObject req=new JSONObject(arg);
    String key=req.getString("key");
    if(key.isEmpty()||key.length()>1024)throw new IOException();
    String name=Net.url64(Net.hash(key));
    SharedPreferences lyrics=getSharedPreferences("verse",0);
    if(op.equals("verse-read"))return lyrics.getString(name,"{}");
    String text=req.getString("text");
    if(text.length()>65536)throw new IOException("File too large");
    int offset=Math.max(-30000,Math.min(30000,req.getInt("offset")));
    synchronized(lyrics){
     SharedPreferences.Editor change=lyrics.edit();
     if(text.isEmpty())change.remove(name);
     else{
      if(!lyrics.contains(name)&&lyrics.getAll().size()>=100)throw new IOException("Verse library is full");
      change.putString(name,new JSONObject().put("text",text).put("offset",offset).toString());
     }
     if(!change.commit())throw new IOException();
    }
    return "";
   }
   case "launch":store.edit().putBoolean(op,"true".equals(arg)).apply();return "";
   case "first":
    if(store.getBoolean("seeded",false))return "no";
    store.edit().putBoolean("seeded",true).apply();return "yes";
   case "github":return Net.plugin(arg).toString();
   case "read":return store.getString("data","[]");
   case "save":if(arg.length()>2000000)throw new IOException("Plugin storage is full");
    if(!store.edit().putString("data",arg).commit())throw new IOException();return "";
  }

  throw new IOException();
 }
 final class Bridge {
  @JavascriptInterface public void call(int id,String op,String arg){
   if(gone)return;
   if(op.startsWith("local-")||op.equals("spotify")||op.equals("accent")||op.equals("notice")||op.equals("exit")||op.equals("pane")||op.equals("reload")){
    runOnUiThread(()->{
     if(gone)return;
     if(op.startsWith("local-")){
      player.evaluate(op.substring(6),v->{
       if(op.equals("local-now"))reply(id,v!=null&&v.startsWith("{")&&v.length()<12000?v:"{}","");
       else reply(id,"","true".equals(v)?"":"This control isn’t available in the player.");
      });
      return;
     }
     if(op.equals("spotify"))player(arg);
     if(op.equals("exit")){reply(id,"","");finish();return;}
     if(op.equals("reload")){player.reload();player("Player");}
     if(op.equals("pane"))pane="Verse".equals(arg)?"Verse":"Settings";
     if(op.equals("accent"))player.color(arg);
     if(op.equals("notice")&&inPlayer)
      Toast.makeText(Main.this,"Plugin · "+arg.substring(0,Math.min(120,arg.length())),Toast.LENGTH_SHORT).show();
     reply(id,"","");
    });return;
   }
   if(op.equals("file")||op.equals("lrc")){
    runOnUiThread(()->{
     if(picker!=-1){reply(id,"","Picker already open");return;}
     picker=id;pickingLyrics=op.equals("lrc");
     try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),10);}
     catch(Exception e){picker=-1;reply(id,"","No file picker");}
    });return;
   }
   io.execute(()->{
    try{reply(id,action(op,arg),"");}
    catch(Exception e){
     String msg=e.getMessage();
     if(msg==null||!msg.matches("HTTP [0-9]{3}|File too large|Verse library is full|Plugin storage is full|Paste a GitHub file link ending in .js"))
      msg=op.equals("github")?"Check the public GitHub link or choose a .js file":"Couldn’t complete request. Try again.";
     reply(id,"",msg);
    }
   });
  }
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=10)return;
  int id=picker;boolean lyrics=pickingLyrics;picker=-1;
  if(id==-1)return;
  Uri uri=data==null?null:data.getData();
  if(result!=RESULT_OK||uri==null||!"content".equals(uri.getScheme())){reply(id,"","No file selected");return;}
  io.execute(()->{
   try{
    String name="local.js";
    try(android.database.Cursor cur=getContentResolver().query(uri,new String[]{"_display_name"},null,null,null)){
     if(cur!=null&&cur.moveToFirst())name=cur.getString(0);
    }
    if(lyrics){
     if(!name.toLowerCase(java.util.Locale.ROOT).endsWith(".lrc"))throw new IOException();
     reply(id,Net.read(getContentResolver().openInputStream(uri),65536),"");return;
    }
    if(!name.toLowerCase(java.util.Locale.ROOT).endsWith(".js"))throw new IOException();
    reply(id,Net.descriptor(name,Net.read(getContentResolver().openInputStream(uri),262144),"local").toString(),"");
   }catch(Exception e){reply(id,"",lyrics?"Choose a UTF-8 .lrc file under 64 KiB":"Choose a .js file under 256 KiB");}
  });
 }
}
