package com.veyrion.spice.test;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Disposable test device only. Feed the signed test harness itself to the Spotify-only route. */
final class StudioCheck {
 static void wrongPackage(Instrumentation probe) throws Exception {
  Context app=probe.getTargetContext();
  File folder=new File(app.getCacheDir(),"installer_share");
  if(!folder.isDirectory()&&!folder.mkdirs())throw new Exception("Test folder unavailable");
  File fixture=new File(folder,"probe.apk");
  Files.copy(new File(probe.getContext().getPackageCodePath()).toPath(),fixture.toPath(),StandardCopyOption.REPLACE_EXISTING);
  UiAutomation ui=probe.getUiAutomation();
  Intent i=new Intent("com.veyrion.spice.studio.SETUP")
   .setClassName(app.getPackageName(),"app.morphe.manager.MainActivity")
   .setData(new Uri.Builder().scheme("content").authority(app.getPackageName()+".installerfileprovider").appendPath("probe.apk").build())
   .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{
   app.startActivity(i);
   long until=SystemClock.elapsedRealtime()+45000;
   while(SystemClock.elapsedRealtime()<until){
    SystemClock.sleep(650);
    AccessibilityNodeInfo root=ui.getRootInActiveWindow();
    if(root!=null&&!root.findAccessibilityNodeInfosByText("Wrong package selected").isEmpty())return;
   }
   throw new Exception("Spotify APK picker did not report a package mismatch");
  }finally{fixture.delete();}
 }
}
