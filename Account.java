package com.veyrion.spice;
import android.content.*;
import android.net.Uri;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

final class Account {
 static final String DASH="https://developer.spotify.com/dashboard";
 static final String REDIRECT="http://127.0.0.1:8000/callback";
 private static final String ALIAS="spice.account.v2";
 private final SharedPreferences prefs;
 private String bearer="";
 private long expires;
 private volatile ServerSocket waiting;
 Account(Context app){prefs=app.getSharedPreferences("private",0);}
 private SecretKey key()throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
  KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
  gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
  return gen.generateKey();
 }
 private String refresh()throws Exception{
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
  c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(prefs.getString("iv",""),2)));
  return new String(c.doFinal(Base64.decode(prefs.getString("token",""),2)),"UTF-8");
 }
 synchronized void logout(){
  prefs.edit().clear().commit();bearer="";expires=0;cancel();
 }
 void cancel(){ServerSocket s=waiting;if(s!=null)try{s.close();}catch(Exception ignored){}}
 boolean connected(){return prefs.contains("token");}
 private synchronized void exchange(String id,String data)throws Exception{
  JSONObject o=new JSONObject(Net.request("https://accounts.spotify.com/api/token","POST",null,"client_id="+id+"&"+data,32768));
  if(o.has("refresh_token")){
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
   byte[] encrypted=c.doFinal(o.getString("refresh_token").getBytes("UTF-8"));
   prefs.edit().putString("client",id).putString("iv",Base64.encodeToString(c.getIV(),2))
    .putString("token",Base64.encodeToString(encrypted,2)).commit();
  }
  bearer=o.getString("access_token");expires=System.currentTimeMillis()+1000L*(o.getInt("expires_in")-90);
 }
 void login(Main activity,String id)throws Exception{
  if(!id.matches("[A-Za-z0-9]{32}"))throw new IOException("Enter your 32-character client ID");
  String verifier=Net.random(),state=Net.random();
  try(ServerSocket s=new ServerSocket(8000,4,InetAddress.getByName("127.0.0.1"))){
   waiting=s;
   String link="https://accounts.spotify.com/authorize?response_type=code&client_id="+id+"&state="+state+
    "&redirect_uri="+Net.enc(REDIRECT)+"&code_challenge_method=S256&code_challenge="+Net.url64(Net.hash(verifier))+
    "&scope="+Net.enc("user-read-private playlist-read-private user-library-read user-read-playback-state user-modify-playback-state");
   activity.open(link);
   long end=android.os.SystemClock.elapsedRealtime()+180000;
   while(android.os.SystemClock.elapsedRealtime()<end){
    s.setSoTimeout((int)Math.max(1,end-android.os.SystemClock.elapsedRealtime()));
    String code;
    try(Socket sock=s.accept()){
     sock.setSoTimeout(2500);InputStream in=sock.getInputStream();StringBuilder line=new StringBuilder();
     for(int i=0;i<8192;i++){int b=in.read();if(b==-1||b==10)break;line.append((char)b);}
     String[] parts=line.toString().split(" ");
     if(parts.length!=3||!parts[0].equals("GET")||!parts[1].startsWith("/callback?"))continue;
     Uri u=Uri.parse(REDIRECT+parts[1].substring(9));
     if(!state.equals(u.getQueryParameter("state")))continue;
     code=u.getQueryParameter("code");
     sock.getOutputStream().write(("HTTP/1.1 200 OK\r\nCache-Control: no-store\r\nContent-Type: text/plain\r\nConnection: close\r\n\r\nReturn to Spicetify to finish.").getBytes("UTF-8"));
    }
    if(code==null)throw new IOException("Sign-in cancelled");
    exchange(id,"grant_type=authorization_code&redirect_uri="+Net.enc(REDIRECT)+"&code_verifier="+verifier+"&code="+Net.enc(code));
    return;
   }
   throw new IOException("Sign-in timed out");
  }finally{waiting=null;}
 }
 synchronized String api(String op,String arg)throws Exception{
  String path,method="GET",body=null;
  switch(op){
   case "me":path="/me";break;
   case "now":path="/me/player";break;
   case "lists":path="/me/playlists?limit=40";break;
   case "liked":path="/me/tracks?limit=40";break;
   case "search":path="/search?type=track&limit=10&q="+Net.enc(arg);break;
   case "pause":case "play":path="/me/player/"+op;method="PUT";
    if(op.equals("play")&&!arg.isEmpty()){
     if(!arg.matches("spotify:(track|playlist):[a-zA-Z0-9]{22}"))throw new IOException();
     body=arg.startsWith("spotify:track:")?new JSONObject().put("uris",new JSONArray().put(arg)).toString():new JSONObject().put("context_uri",arg).toString();
    }break;
   case "next":case "previous":path="/me/player/"+op;method="POST";break;
   default:throw new IOException();
  }
  if(!connected())throw new IOException("Connect your account first");
  if(System.currentTimeMillis()>=expires)exchange(prefs.getString("client",""),"grant_type=refresh_token&refresh_token="+Net.enc(refresh()));
  try{return Net.request("https://api.spotify.com/v1"+path,method,bearer,body,3000000);}
  catch(IOException e){if("HTTP 401".equals(e.getMessage()))expires=0;throw e;}
 }
}
