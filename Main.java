package com.veyrion.spice;
import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.webkit.*;
import android.provider.Settings;

import android.graphics.*;
import java.io.*;
import java.util.concurrent.*;
import org.json.*;

public final class Main extends Activity {
 static final String PKG="com.spotify.music", ORIGIN="https://spice.invalid/";
 private WebView web;
 private volatile boolean showSettings;
 private final ExecutorService io=Executors.newFixedThreadPool(3);
 private int picker=-1;

 private volatile boolean gone;
 private SharedPreferences store;
 @Override public void onCreate(Bundle b){
  super.onCreate(b);
  getSharedPreferences("private",0).edit().clear().apply();
  showSettings=WebPlayer.SETTINGS.equals(getIntent().getAction());
  store=getSharedPreferences("plugins",0);
  web=new WebView(this);web.setBackgroundColor(0xff101010);
  setContentView(web);
  web.setOnApplyWindowInsetsListener((v,i)->{
   v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
   return i.consumeSystemWindowInsets();
  });
  WebSettings w=web.getSettings();w.setJavaScriptEnabled(true);
  w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setAllowUniversalAccessFromFileURLs(false);
  w.setAllowFileAccessFromFileURLs(false);w.setBlockNetworkLoads(true);
  w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  CookieManager.getInstance().setAcceptCookie(false);
  web.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
    return new WebResourceResponse("text/plain","utf-8",new ByteArrayInputStream(new byte[0]));
   }
  });
  web.addJavascriptInterface(new Bridge(),"Device");
  try{web.loadDataWithBaseURL(ORIGIN,Net.read(getAssets().open("index.html"),100000).replace("APP_SOURCE",Net.read(getAssets().open("app.js"),200000)),"text/html","UTF-8",null);}
  catch(Exception e){finish();return;}
  if(b==null&&!showSettings&&store.getBoolean("launch",true))player("Player");
 }
 @Override protected void onNewIntent(Intent intent){
  super.onNewIntent(intent);
  if(WebPlayer.SETTINGS.equals(intent.getAction())){
   showSettings=true;
   web.evaluateJavascript("window.openSettings && openSettings()",null);
  }else if(Intent.ACTION_MAIN.equals(intent.getAction())&&store.getBoolean("launch",true))player("Player");
 }
 private void player(String page){
  if(!WebPlayer.open(this,page))
   android.widget.Toast.makeText(this,"Install Chrome, Samsung Internet or Firefox to use the web player.",1).show();
 }
 @Override protected void onResume(){super.onResume();if(web!=null){web.onResume();web.evaluateJavascript("window.wake && wake()",null);}}
 @Override protected void onPause(){if(web!=null)web.onPause();super.onPause();}
 @Override public void onBackPressed(){web.evaluateJavascript("window.goBack && goBack()",v->{if(!"true".equals(v))moveTaskToBack(true);});}
 @Override protected void onDestroy(){gone=true;io.shutdownNow();web.destroy();super.onDestroy();}
 void reply(int id,String value,String error){
  runOnUiThread(()->{if(!gone)web.evaluateJavascript("receive("+id+","+JSONObject.quote(value)+","+JSONObject.quote(error)+")",null);});
 }
 private boolean matches(String pkg){
  if(store.getBoolean("browserControls",false))
   return WebPlayer.BROWSERS.contains(pkg)&&pkg.equals(store.getString("browser",""));
  return PKG.equals(pkg);
 }
 MediaController controller(){
  MediaSessionManager m=getSystemService(MediaSessionManager.class);
  for(MediaController c:m.getActiveSessions(new ComponentName(this,Sessions.class)))
   if(matches(c.getPackageName()))return c;
  return null;
 }
 String local(String op)throws Exception{
  MediaController c;
  try{c=controller();}catch(SecurityException ex){throw new IOException("Enable playback access in Settings");}
  if(c==null)throw new IOException("Start a song in Spotify first");
  MediaController.TransportControls t=c.getTransportControls();
  switch(op){
   case "play":t.play();break;
   case "pause":t.pause();break;
   case "next":t.skipToNext();break;
   case "previous":t.skipToPrevious();break;
   case "now":
    MediaMetadata m=c.getMetadata();PlaybackState p=c.getPlaybackState();
    if(m==null||p==null)return "{}";
    JSONObject track=new JSONObject().put("name",m.getString(MediaMetadata.METADATA_KEY_TITLE))
     .put("artist",m.getString(MediaMetadata.METADATA_KEY_ARTIST)).put("uri",m.getString(MediaMetadata.METADATA_KEY_MEDIA_ID))
     .put("duration_ms",m.getLong(MediaMetadata.METADATA_KEY_DURATION));
    Bitmap cover=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
    if(cover==null)cover=m.getBitmap(MediaMetadata.METADATA_KEY_ART);
    if(cover!=null){
     ByteArrayOutputStream buf=new ByteArrayOutputStream();
     Bitmap.createScaledBitmap(cover,320,320,true).compress(Bitmap.CompressFormat.JPEG,85,buf);
     track.put("cover","data:image/jpeg;base64,"+android.util.Base64.encodeToString(buf.toByteArray(),2));
    }
    boolean active=p.getState()==PlaybackState.STATE_PLAYING;
    return new JSONObject().put("item",track).put("is_playing",active).put("progress_ms",p.getPosition()+
     (active&&p.getLastPositionUpdateTime()>0?SystemClock.elapsedRealtime()-p.getLastPositionUpdateTime():0)).toString();
   default:throw new IOException();
  }
  return "";
 }
 private String action(String op,String arg)throws Exception{
  switch(op){
   case "spotify":runOnUiThread(()->player(arg));return "";
   case "preferences":
    boolean startSettings=showSettings;showSettings=false;
    return new JSONObject().put("launch",store.getBoolean("launch",true))
     .put("browserControls",store.getBoolean("browserControls",false)).put("settings",startSettings).toString();
   case "launch":case "browserControls":
    store.edit().putBoolean(op,"true".equals(arg)).apply();return "";
   case "access":startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));return "";
   case "github":return Net.plugin(arg).toString();
   case "read":return store.getString("data","[]");
   case "save":if(arg.length()>2000000)throw new IOException("Plugin storage is full");
    if(!store.edit().putString("data",arg).commit())throw new IOException();return "";
  }
  if(op.startsWith("local-"))return local(op.substring(6));
  throw new IOException();
 }
 final class Bridge {
  @JavascriptInterface public void call(int id,String op,String arg){
   if(gone)return;
   if(op.equals("file")){
    runOnUiThread(()->{
     if(picker!=-1){reply(id,"","Picker already open");return;}
     picker=id;
     try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),10);}
     catch(Exception e){picker=-1;reply(id,"","No file picker");}
    });return;
   }
   io.execute(()->{
    try{reply(id,action(op,arg),"");}
    catch(Exception e){
     String msg=e.getMessage();
     if(msg==null||!msg.matches("HTTP [0-9]{3}|Start a song in Spotify first|Enable playback access in Settings|File too large|Plugin storage is full|Paste a GitHub file link ending in .js"))
      msg=op.equals("github")?"Check the public GitHub link or choose a .js file":"Couldn’t complete request. Try again.";
     reply(id,"",msg);
    }
   });
  }
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=10)return;
  int id=picker;picker=-1;
  Uri uri=data==null?null:data.getData();
  if(result!=RESULT_OK||uri==null||!"content".equals(uri.getScheme())){reply(id,"","No file selected");return;}
  io.execute(()->{
   try{
    String name="local.js";
    try(android.database.Cursor cur=getContentResolver().query(uri,new String[]{"_display_name"},null,null,null)){
     if(cur!=null&&cur.moveToFirst())name=cur.getString(0);
    }
    if(!name.toLowerCase(java.util.Locale.ROOT).endsWith(".js"))throw new IOException();
    reply(id,Net.descriptor(name,Net.read(getContentResolver().openInputStream(uri),262144),"local").toString(),"");
   }catch(Exception e){reply(id,"","Choose a .js file under 256 KiB");}
  });
 }
}
