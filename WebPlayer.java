package com.veyrion.spice;

import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import java.util.*;

final class WebPlayer {
 private static final String EXTRA="android.support.customtabs.extra.";
 private static final String KEY="android.support.customtabs.customaction.";
 static final String SETTINGS="com.veyrion.spice.PLUGINS";
 static final List<String> BROWSERS=Arrays.asList(
  "com.android.chrome","com.sec.android.app.sbrowser","org.mozilla.firefox","com.brave.browser","com.microsoft.emmx");
 static String path(String page){
  switch(page){
   case "Search":return "search";
   case "Library":return "collection/playlists";
   default:return "";
  }
 }
 static boolean open(Activity host,String page){
  Uri url=Uri.parse("https://open.spotify.com/"+path(page));
  Intent settings=new Intent(host,Main.class).setAction(SETTINGS)
    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  PendingIntent callback=PendingIntent.getActivity(host,1,settings,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Bundle options=new Bundle();
  options.putBinder(EXTRA+"SESSION",null);
  options.putInt(EXTRA+"TOOLBAR_COLOR",0xff101010);
  options.putBoolean(EXTRA+"EXTRA_ENABLE_INSTANT_APPS",false);
  Bundle action=new Bundle();
  action.putParcelable(KEY+"PENDING_INTENT",callback);
  action.putString(KEY+"DESCRIPTION","Spicetify settings");
  action.putInt(KEY+"ID",0);
  Bitmap icon=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(icon);
  Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  paint.setColor(0xff1ed760);paint.setStrokeWidth(6);paint.setStrokeCap(Paint.Cap.ROUND);
  for(int j=0;j<3;j++){
   int y=16+j*20;
   canvas.drawLine(9,y,63,y,paint);
   canvas.drawCircle(j==1?47:23,y,8,paint);
  }
  action.putParcelable(KEY+"ICON",icon);
  options.putBundle(EXTRA+"ACTION_BUTTON_BUNDLE",action);
  Bundle menu=new Bundle();
  menu.putParcelable(KEY+"PENDING_INTENT",callback);
  menu.putString(KEY+"MENU_ITEM_TITLE","Spicetify settings");
  options.putParcelableArrayList(EXTRA+"MENU_ITEMS",new ArrayList<>(Collections.singletonList(menu)));
  List<String> order=new ArrayList<>(BROWSERS);
  ResolveInfo preferred=host.getPackageManager().resolveActivity(
    new Intent(Intent.ACTION_VIEW,Uri.parse("https://example.org/")).addCategory(Intent.CATEGORY_BROWSABLE),
    android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
  if(preferred!=null&&preferred.activityInfo!=null&&order.remove(preferred.activityInfo.packageName))
   order.add(0,preferred.activityInfo.packageName);
  for(String pkg:order){
   Intent tab=new Intent(Intent.ACTION_VIEW,url).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(pkg).putExtras(options);
   try{
    host.startActivity(tab);
    host.getSharedPreferences("plugins",0).edit().putString("browser",pkg).apply();
    return true;
   }catch(ActivityNotFoundException|SecurityException ignored){}
  }
  return false;
 }
}
