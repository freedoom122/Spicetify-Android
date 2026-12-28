package com.veyrion.spice;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.net.ssl.HttpsURLConnection;
import android.util.Base64;
import org.json.*;

final class Net {
 static String read(InputStream stream,int cap) throws Exception {
  try(InputStream in=stream; ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] buf=new byte[8192]; int n;
   while((n=in.read(buf))!=-1){
    if(out.size()+n>cap)throw new IOException("File too large");
    out.write(buf,0,n);
   }
   return out.toString("UTF-8");
  }
 }
 static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
 static String random(){
  byte[] b=new byte[32];new SecureRandom().nextBytes(b);return url64(b);
 }
 static String url64(byte[] b){return Base64.encodeToString(b,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);}
 static byte[] hash(String s)throws Exception{return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));}
 static String request(String url,String method,String token,String body,int cap)throws Exception{
  HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
  try{
   c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);
   c.setUseCaches(false);c.setRequestMethod(method);c.setRequestProperty("User-Agent","Veyrion-Spicetify/2");
   if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
   if(body!=null){
    c.setRequestProperty("Content-Type",token==null?"application/x-www-form-urlencoded":"application/json");
    c.setDoOutput(true);
    try(OutputStream out=c.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}
   }
   int code=c.getResponseCode();
   if(code<200||code>=300)throw new IOException("HTTP "+code);
   return code==204?"":read(c.getInputStream(),cap);
  }finally{c.disconnect();}
 }
 static String get(String url)throws Exception{return request(url,"GET",null,null,1500000);}
 static JSONObject plugin(String link)throws Exception{
  URI uri=new URI(link.trim());
  if(!"https".equals(uri.getScheme())||!"github.com".equals(uri.getRawAuthority()))throw new IOException();
  String[] p=uri.getPath().split("/");
  if(p.length<3||!p[1].matches("[a-zA-Z0-9-]+")||!p[2].matches("[a-zA-Z0-9_.-]+"))throw new IOException();
  for(int i=1;i<p.length;i++)if(p[i].equals("..")||p[i].equals("."))throw new IOException();
  String repo=p[1]+"/"+p[2].replaceFirst("\\.git$","");
  String api="https://api.github.com/repos/"+repo;
  if(p.length!=3 && (p.length<6||!p[3].equals("blob")))throw new IOException();
  String ref=p.length==3?"HEAD":p[4];
  JSONObject commit=new JSONObject(get(api+"/commits/"+enc(ref)));
  String sha=commit.getString("sha");
  if(!sha.matches("[0-9a-f]{40}"))throw new IOException();
  String path="";
  if(p.length>3)path=String.join("/",java.util.Arrays.copyOfRange(p,5,p.length));
  else{
   JSONArray tree=new JSONObject(get(api+"/git/trees/"+sha+"?recursive=1")).getJSONArray("tree");
   int count=0;
   for(int i=0;i<tree.length();i++){
    String f=tree.getJSONObject(i).getString("path");
    if(f.equals("plugin.js")){path=f;count=1;break;}
    if(f.endsWith(".js")&&!f.contains("node_modules/")){count++;path=f;}
   }
   if(count!=1){
    try{
     String m=get("https://raw.githubusercontent.com/"+repo+"/"+sha+"/manifest.json").trim();
     JSONObject obj=m.startsWith("[")?new JSONArray(m).getJSONObject(0):new JSONObject(m);
     path=obj.getString("main").replaceFirst("^\\./","");
    }catch(Exception e){throw new IOException("Paste a GitHub file link ending in .js");}
   }
  }
  if(!path.matches("[A-Za-z0-9_./ -]+\\.js")||path.contains("..")||path.startsWith("/"))throw new IOException();
  String src=request("https://raw.githubusercontent.com/"+repo+"/"+sha+"/"+path.replace(" ","%20"),"GET",null,null,262144);
  return descriptor(repo+" / "+path,src,sha);
 }
 static JSONObject descriptor(String name,String src,String sha)throws Exception{
  if(src.trim().isEmpty()||src.trim().startsWith("<"))throw new IOException();
  return new JSONObject().put("name",name).put("src",src).put("sha",sha).put("id",url64(hash(src)));
 }
}
