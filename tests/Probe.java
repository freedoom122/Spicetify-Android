package com.veyrion.spice.test;

import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.*;
import android.view.*;
import java.util.concurrent.*;
import java.util.*;
import java.io.*;

/** Run only on a fresh test emulator. No login, music, or real account data required. */
public class Probe extends Instrumentation {
 private final List<WebView> views=new ArrayList<>();
 private String report="";
 private void note(String s){
  report+=s+"\n";
  android.util.Log.i("SpiceProbe",s);
  Bundle b=new Bundle();b.putString("stream",s+"\n");sendStatus(1,b);
 }
 private void collect(View v){
  if(v instanceof WebView)views.add((WebView)v);
  else if(v instanceof ViewGroup){
   ViewGroup group=(ViewGroup)v;
   for(int i=0;i<group.getChildCount();i++)collect(group.getChildAt(i));
  }
 }
 private String js(WebView v,String source)throws Exception{
  BlockingQueue<String> q=new LinkedBlockingQueue<>();
  runOnMainSync(()->v.evaluateJavascript(source,r->q.offer(String.valueOf(r))));
  String s=q.poll(60,TimeUnit.SECONDS);
  if(s==null)throw new Exception("WebView timed out");
  return s;
 }
 private void check(WebView v,String expr,String label)throws Exception{
  long until=SystemClock.elapsedRealtime()+45000;
  do{
   if("true".equals(js(v,"Boolean("+expr+")"))){note("PASS "+label);return;}
   Thread.sleep(800);
  }while(SystemClock.elapsedRealtime()<until);
  throw new Exception(label);
 }
 private void live(WebView player,WebView local)throws Exception{
  long until=SystemClock.elapsedRealtime()+30000;
  while(SystemClock.elapsedRealtime()<until){
   if("true".equals(js(player,"document.readyState==='complete' && document.links.length>0")))break;
   Thread.sleep(1000);
  }
  note("Landing diagnostic: "+js(player,"JSON.stringify({origin:location.origin,links:document.links.length,unsupported:/browser.{0,30}not supported|unsupported browser/i.test(document.body?.innerText),signIn:!!document.querySelector('[data-testid=login-button],a[href*=login]'),security:window.isSecureContext,eme:typeof navigator.requestMediaKeySystemAccess,error:document.body?.innerText.match(/ERR_[A-Z_]+/)?.[0]})"));
  js(local,"document.querySelector('[data-act=Login]').click()");
  until=SystemClock.elapsedRealtime()+30000;
  while(SystemClock.elapsedRealtime()<until){
   if("true".equals(js(player,"location.hostname==='accounts.spotify.com' && !!document.querySelector('input[type=email],input[name=username],input[autocomplete=username],#login-username')"))){
    note("PASS live Spotify sign-in field rendered (no credentials submitted)");return;
   }
   Thread.sleep(1200);
  }
  note("INCONCLUSIVE sign-in field not found: "+js(player,"JSON.stringify({origin:location.origin,inputs:document.querySelectorAll('input').length,error:document.body?.innerText.match(/ERR_[A-Z_]+/)?.[0]})"));
 }
 private void tone(WebView player)throws Exception{
  js(player,"document.body.addEventListener('click',async()=>{const ctx=new AudioContext(),o=ctx.createOscillator(),g=ctx.createGain(),a=ctx.createAnalyser();g.gain.value=0.03;o.connect(g).connect(a).connect(ctx.destination);await ctx.resume();o.start();o.stop(ctx.currentTime+3);const id=setInterval(()=>{let data=new Float32Array(a.fftSize);a.getFloatTimeDomainData(data);if(data.some(v=>Math.abs(v)>0.001)&&ctx.currentTime>0.15){window.toneOK=true;clearInterval(id);ctx.close()}},100);},{once:true});document.body.style.height='95vh'");
  int[] xy=new int[2];
  runOnMainSync(()->{player.getLocationOnScreen(xy);xy[0]+=player.getWidth()/2;xy[1]+=player.getHeight()/2;});
  long now=SystemClock.uptimeMillis();
  for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
   MotionEvent event=MotionEvent.obtain(now,SystemClock.uptimeMillis(),action,xy[0],xy[1],0);
   event.setSource(InputDevice.SOURCE_TOUCHSCREEN);sendPointerSync(event);event.recycle();
   Thread.sleep(100);
  }
  for(int i=0;i<12;i++){
   if("true".equals(js(player,"window.toneOK===true"))){note("PASS Web Audio internal test tone (no Spotify stream)");return;}
   Thread.sleep(500);
  }
  note("INCONCLUSIVE no test signal measured");
 }
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){
  int result=Activity.RESULT_CANCELED;
  try{
   Intent launch=new Intent(Intent.ACTION_MAIN).setClassName("com.veyrion.spice","com.veyrion.spice.Main").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   Activity a=startActivitySync(launch);
   runOnMainSync(()->collect(a.getWindow().getDecorView()));
   if(views.size()!=2)throw new Exception("expected two WebViews");
   WebView local=views.get(0),player=views.get(1);
   check(local,"window.Device && document.querySelectorAll('#mods .switch').length>=2","two plugin toggles loaded");
   live(player,local);
   note("Player status: "+js(player,"JSON.stringify({origin:location.origin,loaded:document.readyState,links:document.links.length,eme:typeof navigator.requestMediaKeySystemAccess,networkError:document.body?.innerText.match(/ERR_[A-Z_]+/)?.[0]})"));
   check(player,"typeof Device==='undefined'","no native interface in remote page");
   String fixture="<html><body><div data-testid='now-playing-bar'><a href='/track/0123456789012345678901'>Test title</a><a href='/artist/test'>Test artist</a></div>"+
    "<button data-testid='control-button-playpause' aria-label='Play' onclick='this.setAttribute(&quot;aria-label&quot;,&quot;Pause&quot;)'>Play</button>"+
    "<button data-testid='control-button-skip-forward' onclick='document.querySelector(&quot;a&quot;).textContent=&quot;Second title&quot;'>Next</button>"+
    "<span data-testid='playback-duration'>3:20</span><span data-testid='playback-position'>1:14</span></body></html>";
   // Serve a local response at a test URL so the page has an HTTPS origin.
   // loadDataWithBaseURL can report an opaque origin in Android WebView.
   runOnMainSync(()->{
    player.stopLoading();
    player.setWebViewClient(new WebViewClient(){
     @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
      String body="open.spotify.com".equals(r.getUrl().getHost())?fixture:"<input type=password>";
      return new WebResourceResponse("text/html","UTF-8",new ByteArrayInputStream(body.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
     }
    });
    player.loadUrl("https://open.spotify.com/spice-fixture");
   });
   check(player,"document.body?.innerText.includes('Test title')","local fixture loaded");
   tone(player);
   Thread.sleep(3500);
   note("Fixture origin: "+js(player,"location.origin"));
   note("Panel diagnostic: "+js(local,"JSON.stringify({ready,busy,hidden:document.hidden,pending:pending.size,hasItem:!!current?.item,issue})"));
   String adapter;
   try(InputStream in=getTargetContext().getAssets().open("player.js");Scanner scanner=new Scanner(in,"UTF-8")){
    adapter=scanner.useDelimiter("\\A").next();
   }
   note("Adapter result: "+js(player,"("+adapter+")('now','')"));
   check(local,"document.querySelector('#mini')?.textContent.includes('Test title')","Android player-to-plugin metadata");
   js(local,"render('Verse')");
   check(local,"document.querySelector('[data-act=editVerse]')","Verse opens for active track");
   js(local,"document.querySelector('[data-act=editVerse]').click();document.querySelector('#lrcText').value='[00:02.30]one\\n[01:14.00]two\\n[01:14.25]three';document.querySelector('[data-act=saveVerse]').click()");
   check(local,"document.querySelector('#lines .active')?.textContent==='two'","Verse follows playback position");
   js(local,"document.querySelector('[data-act=earlier]').click()");
   check(local,"document.querySelector('#lines .active')?.textContent==='three'","Verse timing adjustment");
   js(local,"render('Settings');render('Verse')");
   check(local,"document.querySelector('#lines .active')?.textContent==='three'","Verse restored from app storage");
   js(local,"render('Settings')");
   js(local,"document.querySelector('#mods .switch').click()");
   check(player,"document.querySelector('#veyrion-player-accent')?.textContent.includes('#8be9fd')","worker color applied");
   js(local,"document.querySelector('#mods .switch').click()");
   check(player,"!document.querySelector('#veyrion-player-accent')","theme removed");
   js(local,"document.querySelectorAll('#mods .switch')[1].click()");
   check(local,"document.querySelector('#toast').textContent.includes('Test title')","song change event delivered");
   Thread.sleep(2200); // Keep the second notice outside the per-plugin throttle.
   js(local,"document.querySelector('[data-act=next]').click()");
   check(player,"document.querySelector('a').textContent==='Second title'","next command reached enabled button");
   check(local,"document.querySelector('#toast').textContent.includes('Second title')","second song change notification");
   runOnMainSync(()->player.loadUrl("https://accounts.spotify.com/spice-fixture"));
   check(local,"document.querySelector('#mini').textContent===''","player metadata cleared on login origin");
   result=Activity.RESULT_OK;
  }catch(Throwable e){note("FAIL "+e.toString());}
  Bundle b=new Bundle();b.putString("stream",report);finish(result,b);
 }
}
