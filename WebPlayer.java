package com.veyrion.spice;

import android.app.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.util.Arrays;

final class WebPlayer extends LinearLayout {
 private final WebView page;
 private final Main host;
 private final TextView address;
 private final String adapter;
 private String accent="";
 private PermissionRequest pending;
 private AlertDialog prompt;
 private boolean failed;

 WebPlayer(Main activity,String source){
  super(activity);
  host=activity;
  adapter=source;
  setOrientation(VERTICAL);
  setBackgroundColor(0xff101010);
  LinearLayout toolbar=new LinearLayout(host);
  toolbar.setGravity(Gravity.CENTER_VERTICAL);
  address=new TextView(host);
  address.setTextColor(0xffeeeeee);
  address.setTextSize(13);
  address.setSingleLine(true);
  address.setPadding(16,0,0,0);
  toolbar.addView(address,new LayoutParams(0,-2,1));
  page=new WebView(host);
  toolbar.addView(button("Lyrics",v->host.showPane("Verse")));
  toolbar.addView(button("Plugins",v->host.settings()));
  address.setContentDescription("Player address. Tap to reload.");
  address.setOnClickListener(v->reload());
  addView(toolbar,new LayoutParams(-1,-2));
  addView(page,new LayoutParams(-1,0,1));
  page.setBackgroundColor(0xff101010);
  WebSettings w=page.getSettings();
  w.setJavaScriptEnabled(true);
  w.setDomStorageEnabled(true);
  w.setAllowFileAccess(false);
  w.setAllowContentAccess(false);
  w.setGeolocationEnabled(false);
  w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  w.setJavaScriptCanOpenWindowsAutomatically(false);
  w.setMediaPlaybackRequiresUserGesture(true);
  CookieManager.getInstance().setAcceptThirdPartyCookies(page,false);
  page.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    if(!r.isForMainFrame())return !"https".equals(r.getUrl().getScheme())&&!"about".equals(r.getUrl().getScheme())&&!"blob".equals(r.getUrl().getScheme());
    if(allowed(r.getUrl()))return false;
    message("Stay in the app by using Spotify’s email login.");
    return true;
   }
   @Override public void onPageStarted(WebView v,String url,Bitmap icon){
    failed=false;
    dismissPermission();
    Uri u=Uri.parse(url);
    if(!allowed(u)){v.stopLoading();address.setText("Page blocked");return;}
    address.setText(u.getHost());
   }
   @Override public void onPageFinished(WebView v,String url){
    if(!failed&&allowed(Uri.parse(url)))address.setText(Uri.parse(url).getHost());
    CookieManager.getInstance().flush();
    applyColor();
   }
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
    if(r.isForMainFrame()){failed=true;address.setText("Page unavailable");}
   }
  });
  page.setWebChromeClient(new WebChromeClient(){
   @Override public void onPermissionRequest(PermissionRequest r){
    if(!playerOrigin(r.getOrigin())||!onPlayer()||pending!=null||
      !Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)){
     r.deny();return;
    }
    pending=r;
    prompt=new AlertDialog.Builder(host).setTitle("Protected playback")
     .setMessage("Allow open.spotify.com to use a protected media identifier to play licensed audio?")
     .setPositiveButton("Allow",(d,b)->{
      if(pending!=r)return;
      pending=null;
      if(onPlayer())r.grant(new String[]{PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID});else r.deny();
     }).setNegativeButton("Cancel",(d,b)->dismissPermission())
     .setOnCancelListener(d->dismissPermission()).show();
   }
   @Override public void onPermissionRequestCanceled(PermissionRequest r){
    if(pending==r){pending=null;if(prompt!=null)prompt.dismiss();}
   }
  });
 }
 private Button button(String text,View.OnClickListener listener){
  Button b=new Button(host,null,android.R.attr.borderlessButtonStyle);
  b.setText(text);b.setTextSize(13);b.setAllCaps(false);b.setTextColor(0xff1ed760);
  b.setMinWidth(0);b.setMinimumWidth(0);b.setOnClickListener(listener);return b;
 }
 private void dismissPermission(){
  PermissionRequest r=pending;pending=null;
  if(r!=null)r.deny();
  if(prompt!=null)prompt.dismiss();
 }
 private static boolean allowed(Uri u){
  if(!"https".equals(u.getScheme())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))return false;
  String h=u.getHost();
  return "open.spotify.com".equals(h)||"accounts.spotify.com".equals(h)||"www.spotify.com".equals(h)||"spotify.com".equals(h);
 }
 private static boolean playerOrigin(Uri u){return allowed(u)&&"open.spotify.com".equals(u.getHost());}
 private boolean onPlayer(){String url=page.getUrl();return url!=null&&playerOrigin(Uri.parse(url));}
 private void message(String s){Toast.makeText(host,s,Toast.LENGTH_SHORT).show();}
 void open(String dest){
  if("Login".equals(dest)){
   page.loadUrl("https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F");
   bringToFront();page.requestFocus();return;
  }
  String path=dest.equals("Search")?"search":dest.equals("Library")?"collection/playlists":"";
  if(page.getUrl()==null||!path.isEmpty())page.loadUrl("https://open.spotify.com/"+path);
  bringToFront();page.requestFocus();
 }
 void reload(){if(page.getUrl()==null||!allowed(Uri.parse(page.getUrl())))page.loadUrl("https://open.spotify.com/");else page.reload();}
 boolean started(){return page.getUrl()!=null;}
 boolean back(){if(!page.canGoBack())return false;page.goBack();return true;}
 void destroy(){dismissPermission();page.stopLoading();removeView(page);page.destroy();}
 void resume(){page.onResume();}
 void pause(){page.onPause();CookieManager.getInstance().flush();}
 void color(String value){
  if(!value.isEmpty()&&!value.matches("#[0-9a-fA-F]{6}"))return;
  accent=value;applyColor();
 }
 private void applyColor(){if(onPlayer())evaluate("accent",null);}
 void evaluate(String op,ValueCallback<String> callback){
  if(!onPlayer()||!Arrays.asList("now","accent","next","previous","play","pause").contains(op)){
   if(callback!=null)callback.onReceiveValue("null");return;
  }
  // Only fixed operations and validated colors cross into the player.
  page.evaluateJavascript("("+adapter+")("+JSONObject.quote(op)+","+JSONObject.quote(accent)+")",callback);
 }
}
