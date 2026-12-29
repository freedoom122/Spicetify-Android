"""Build the Spicetify Studio fork against exactly the pinned upstream tree."""
from pathlib import Path
import hashlib, shutil, sys, re, zipfile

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
if sys.argv[3:] == ["--built-from-source"]:
    if bundle != Path("upstream/patches/build/libs/patches-1.4.0.mpp"):
        raise ValueError("Expected a fresh build of the pinned patch project")
    with zipfile.ZipFile(bundle) as z:
        if "classes.dex" not in z.namelist() or b"Name: Veyrion Verse for Spicetify" not in z.read("META-INF/MANIFEST.MF"):
            raise ValueError("Unexpected patch build")
    print("New source build SHA-256", digest)
elif digest != "73e183bec0fcc9f79e0ba6da1fb8580ff946580f328db0e05bcc6bfd8f633efc":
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
edit(build, 'versionName = version.toString()', 'versionName = "5.1.0"')
edit(build, '    alias(libs.plugins.google.services)', '    // The Studio fork has no Firebase project.')
edit(manager/"notification/UpdateNotificationDelivery.kt", 'val messaging = FirebaseMessaging.getInstance()', 'val messaging = runCatching { FirebaseMessaging.getInstance() }.getOrNull() ?: return')
prefs = manager/"domain/manager/PreferencesManager.kt"
edit(prefs, '"first_launch", true', '"first_launch", false')
edit(prefs, '"auto_updates", AutoUpdates.DOWNLOAD', '"auto_updates", AutoUpdates.OFF')
edit(prefs, '"use_expert_mode", false', '"use_expert_mode", true')
for key in ["seasonal_themes", "show_greeting_phrases", "show_more_apps_card", "show_games_button"]:
    edit(prefs, f'"{key}", true', f'"{key}", false')
edit(prefs, '"theme", Theme.SYSTEM', '"theme", Theme.DARK')
edit(prefs, '"custom_accent_color", ""', '"custom_accent_color", "#66F3AC"')
repo = manager/"domain/repository/PatchBundleRepository.kt"
edit(repo, "source = Source.API,\n            enabled = true,", "source = Source.API,\n            enabled = false,")
manifest = root / "AndroidManifest.xml"
edit(manifest,'android:allowBackup="true"','android:allowBackup="false"')
edit(manifest,'        <!-- Main Activity without launcher.', '''        <activity android:name="app.morphe.manager.Studio"
            android:exported="false" android:theme="@android:style/Theme.Material.NoActionBar" />
        <activity android:name="com.veyrion.spice.Main" android:exported="false"
            android:theme="@android:style/Theme.Material.NoActionBar"
            android:enableOnBackInvokedCallback="true"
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

# The Spotify picker can hand over APKs only. Leave source management in the manager.
vm = manager/'ui/viewmodel'
edit(vm/'MainViewModel.kt','    var pendingIncomingFile: IncomingFile? by mutableStateOf(null)',
    '''    var pendingIncomingFile: IncomingFile? by mutableStateOf(null)
    var studioSelection: android.net.Uri? by mutableStateOf(null)''')
edit(manager/'MainActivity.kt','        reportShortcutUsage(intent)','''        reportShortcutUsage(intent)
        if (intent?.action == Studio.SETUP) {
            vm.studioSelection = intent.data ?: android.net.Uri.EMPTY
            return
        }''')
edit(manager/'MainActivity.kt','    // File opened with or shared to the app','''    LaunchedEffect(vm.studioSelection) {
        vm.studioSelection?.let { uri ->
            navController.popBackStack(HomeScreen, false)
            vm.studioSelection = null
            homeViewModel.startStudioSelection(uri)
        }
    }

    // File opened with or shared to the app''')
edit(vm/'HomeViewModel.kt','    fun openIncomingFile(uri: Uri, shared: Boolean) {','''    fun startStudioSelection(uri: Uri) {
        viewModelScope.launch {
            withTimeoutOrNull(30000L) { loadedVersions.first { it != null } }
            if (!canStartPatching()) return@launch
            if (uri == Uri.EMPTY) {
                patchFlow.showPatchDialog("com.spotify.music")
            } else if (uri.scheme == "content") {
                patchFlow.openStudioFile(uri)
            }
        }
    }

    fun openIncomingFile(uri: Uri, shared: Boolean) {''')
edit(vm/'PatchFlow.kt','    fun handleApkSelection(uri: Uri?) {','''    fun openStudioFile(uri: Uri) {
        session = sessionFor("com.spotify.music")
        handleApkSelection(uri)
    }

    fun handleApkSelection(uri: Uri?) {''')
edit(vm/'PatchFlow.kt','        // Native code the device cannot run fails the install only after the whole run, so it is',
    '''        if (expectedPackage == "com.spotify.music" && selectedApp.version != "9.2.4.2644") {
            selectedApp.discard()
            endRun()
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(app, "Choose Spotify 9.2.4.2644 ARM64. This version is unsupported.",
                    android.widget.Toast.LENGTH_LONG).show()
            }
            return
        }

        // Native code the device cannot run fails the install only after the whole run, so it is''')
