"""Build the Spicetify Studio fork against exactly the pinned upstream tree."""
from pathlib import Path
import hashlib, shutil, sys, re

base = Path(sys.argv[1])
bundle = Path(sys.argv[2])
root = base / "app/src/main"
manager = root / "java/app/morphe/manager"
web = root / "java/com/veyrion/spice"
assets = root / "assets"
for directory in [assets,web]:
    directory.mkdir(exist_ok=True, parents=True)

def edit(path, old, new):
    s = path.read_text()
    if s.count(old) != 1:
        raise ValueError(f"{path}: expected one occurrence of {old!r}")
    path.write_text(s.replace(old, new))

digest = hashlib.sha256(bundle.read_bytes()).hexdigest()
if digest != "73e183bec0fcc9f79e0ba6da1fb8580ff946580f328db0e05bcc6bfd8f633efc":
    raise ValueError("Unrecognized Verse bundle")
shutil.copyfile(bundle, assets / "verse.mpp")
for file in ["Main.java", "WebPlayer.java", "Net.java"]:
    shutil.copyfile(file, web / file)
for file in ["index.html","app.js","player.js"]:
    shutil.copyfile(Path("assets")/file,assets/file)
for file in ["LICENSE","NOTICE"]:
    shutil.copyfile(base / file,assets / ("manager-" + file))
    shutil.copyfile(Path("native") / file,assets / ("verse-" + file))
shutil.copyfile("native/THIRD_PARTY_NOTICES.md",assets/"verse-credits.md")
shutil.copyfile("studio/Studio.kt", manager/"Studio.kt")

build = base / "app/build.gradle.kts"
edit(build, 'applicationId = "app.morphe.manager"', 'applicationId = "com.veyrion.spice.studio"')
edit(build, 'versionName = version.toString()', 'versionName = "5.0.0"')
edit(build, '    alias(libs.plugins.google.services)', '    // The Studio fork has no Firebase project.')
edit(manager/"notification/UpdateNotificationDelivery.kt", 'val messaging = FirebaseMessaging.getInstance()', 'val messaging = runCatching { FirebaseMessaging.getInstance() }.getOrNull() ?: return')
prefs = manager/"domain/manager/PreferencesManager.kt"
edit(prefs, '"first_launch", true', '"first_launch", false')
edit(prefs, '"auto_updates", AutoUpdates.DOWNLOAD', '"auto_updates", AutoUpdates.OFF')
edit(prefs, '"use_expert_mode", false', '"use_expert_mode", true')
repo = manager/"domain/repository/PatchBundleRepository.kt"
edit(repo, "source = Source.API,\n            enabled = true,", "source = Source.API,\n            enabled = false,")
manifest = root / "AndroidManifest.xml"
edit(manifest,'android:allowBackup="true"','android:allowBackup="false"')
edit(manifest,'        <!-- Main Activity without launcher.', '''        <activity android:name="app.morphe.manager.Studio"
            android:exported="false" android:theme="@android:style/Theme.Material.NoActionBar" />
        <activity android:name="com.veyrion.spice.Main" android:exported="false"
            android:theme="@android:style/Theme.Material.NoActionBar"
            android:enableOnBackInvokedCallback="false"
            android:configChanges="orientation|screenSize|keyboardHidden" />
        <!-- Main Activity without launcher.''')
# Keep the patcher behind our explicit in-app route. No exported file handlers.
s=manifest.read_text()
a=s.index('android:exported="true"',s.index('android:name="app.morphe.manager.MainActivity"'))
b=s.index('</activity>',a)
s=s[:a]+s[a:s.index('<intent-filter',a)].replace('android:exported="true"','android:exported="false"')+s[b:]
s=re.sub(r'    <uses-permission\s+android:name="android.permission.(?:MANAGE_EXTERNAL_STORAGE|READ_EXTERNAL_STORAGE|WRITE_EXTERNAL_STORAGE|UPDATE_PACKAGES_WITHOUT_USER_ACTION|ENFORCE_UPDATE_OWNERSHIP)"[^>]+/>','',s)
manifest.write_text(s)
edit(base/"buildSrc/src/main/kotlin/GenerateLauncherIconsTask.kt",
    'android:targetActivity="app.morphe.manager.MainActivity"', 'android:targetActivity="app.morphe.manager.Studio"')
edit(root/'res/values/strings.xml','name="app_name" translatable="false">Morphe<','name="app_name" translatable="false">Spicetify Studio<')
# Remove upstream branded artwork. Draw the studio bars at adaptive-icon safe sizes.
for p in (root/"res/drawable").glob('*.xml'):
    if "morphe-branding" not in p.read_text(): continue
    color="#45EDA0" if p.stem=="ic_launcher_foreground" else ("#151815" if "black" in p.stem else "#FFFFFF")
    p.write_text(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
<path android:strokeColor="{color}" android:strokeWidth="6.8" android:strokeLineCap="round"
 android:pathData="M30,50v10 M42,39v30 M54,27v54 M66,42v24 M78,50v8"/>
</vector>''')
