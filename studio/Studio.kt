// SPDX-License-Identifier: GPL-3.0-only
package app.morphe.manager

import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import app.morphe.manager.domain.repository.PatchBundleRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.koin.android.ext.android.inject
import java.nio.ByteBuffer
import java.security.MessageDigest

/** Launches only private, explicit activities. External intents never choose a patch or file. */
class Studio : ComponentActivity() {
    companion object {
        const val SPOTIFY = "com.spotify.music"
        const val VERSION = "9.2.4.2644"
        const val SETUP = "com.veyrion.spice.studio.SETUP"
    }

    private val bundles: PatchBundleRepository by inject()
    private lateinit var body: LinearLayout
    private lateinit var status: TextView
    private lateinit var installed: TextView
    private lateinit var choose: Button
    private lateinit var tools: Button
    private lateinit var setup: Button
    private lateinit var launch: Button
    private lateinit var review: Button
    private var setupJob: Job? = null
    private var disabled = false
    private var ready = false
    private var patches = emptyList<Pair<String,String>>()
    private val mint = 0xff66f3ac.toInt()
    private val dim = 0xffb7c6bf.toInt()
    private val ink = 0xff090e0c.toInt()
    private val supported = "arm64-v8a" in Build.SUPPORTED_ABIS

    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        if (uri.scheme != "content" || !ready || !supported) {
            message("Choose a local Spotify package")
            return@registerForActivityResult
        }
        // The manager parses the actual package, including split archives. Never route
        // a selected file through the generic share handler that also accepts code bundles.
        startActivity(Intent(this, MainActivity::class.java).apply {
            action = SETUP
            data = uri
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }

    private fun dp(value:Int) = (value * resources.displayMetrics.density).toInt()
    private fun message(text:String) = Toast.makeText(this,text,Toast.LENGTH_LONG).show()
    private fun gap(h:Int) { body.addView(Space(this),-1,dp(h)) }
    private fun surface(radius:Int, vararg colors:Int) =
        GradientDrawable(GradientDrawable.Orientation.TL_BR,colors).apply { cornerRadius=dp(radius).toFloat() }
    private fun label(words:String, size:Int, color:Int=Color.WHITE, bold:Boolean=false): TextView =
        TextView(this).also {
            it.text=words
            it.textSize=size.toFloat()
            it.setTextColor(color)
            it.setLineSpacing(dp(2).toFloat(),1f)
            if (bold) it.typeface=Typeface.DEFAULT_BOLD
            body.addView(it,-1,-2)
        }
    private fun button(title:String,primary:Boolean=false,run:()->Unit): Button {
        if(body.orientation==LinearLayout.VERTICAL) gap(9)
        return Button(this).also {
            it.isAllCaps=false
            it.text=title
            it.textSize=15f
            it.typeface=Typeface.DEFAULT_BOLD
            it.setTextColor(if(primary) ink else Color.WHITE)
            it.background=if(primary)surface(28,mint,0xff51e6a3.toInt())
                else surface(28,0xff23352d.toInt(),0xff1e2b26.toInt())
            it.setPadding(dp(13),dp(10),dp(13),dp(10))
            it.minHeight=dp(49)
            it.setOnClickListener { run() }
            body.addView(it,-1,-2)
        }
    }
    private fun panel(content:()->Unit) {
        val outer=body
        body=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            background=surface(23,0xff17251f.toInt(),0xff111a16.toInt())
            setPadding(dp(17),dp(17),dp(17),dp(17))
        }
        outer.addView(body,-1,-2)
        content()
        body=outer
    }
    private fun row(left:String,right:String,onLeft:()->Unit,onRight:()->Unit) {
        val outer=body
        gap(9)
        body=LinearLayout(this)
        outer.addView(body,-1,-2)
        val a=button(left,run=onLeft)
        val b=button(right,run=onRight)
        a.layoutParams=LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(4)}
        b.layoutParams=LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(4)}
        body=outer
    }
    private fun details(title:String,text:String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(text).setPositiveButton("Close",null).show()
    }
    private fun info() = details("Set up native Spotify",
        "1. Use your own stock Spotify $VERSION ARM64 APK or matching split archive. If the matching version is installed, check the available sources in Set up Spotify.\n\n"+
        "2. Check the package and version. Select Spicetify extensions and your preferred visual patches. Audio ads remain.\n\n"+
        "3. Build, review and confirm installation in Android. Removing an existing Spotify installation deletes its local data and downloads. Back up your patcher signing key for future updates.\n\n"+
        "4. In Spotify, open Settings → Spicetify → Marketplace → Extensions. Enable Verse. Use a song’s menu → Spicetify → Synced lyrics to paste your own timed LRC text.")
    private fun notices() {
        val files=arrayOf("manager-NOTICE","manager-LICENSE","verse-NOTICE","verse-LICENSE","verse-credits.md")
        AlertDialog.Builder(this).setTitle("Credits & licenses").setItems(files) { _, i ->
            details(files[i],assets.open(files[i]).bufferedReader().use { it.readText() })
        }.show()
    }
    private fun showPatches() {
        val entries = patches
        AlertDialog.Builder(this).setTitle("Included patches")
            .setItems(entries.map { it.first }.toTypedArray()) { _,i ->
                AlertDialog.Builder(this).setTitle(entries[i].first).setMessage(entries[i].second)
                    .setPositiveButton("Back to patches") { _,_ -> showPatches() }
                    .setNegativeButton("Close",null).show()
            }.setNegativeButton("Close",null).show()
    }
    private fun web(dest:String) {
        startActivity(Intent(this,com.veyrion.spice.Main::class.java).putExtra("screen",dest))
    }
    private fun waveform() {
        body.addView(object:View(this){
            private val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap=Paint.Cap.ROUND }
            override fun onDraw(canvas:Canvas){
                val step=width/63f
                brush.strokeWidth=step*.54f
                for(i in 0..62) {
                    val x=step*(i+.5f)
                    val scale=(.16+.84*kotlin.math.abs(kotlin.math.sin(i*.112)))*(.25+.75*kotlin.math.abs(kotlin.math.cos(i*.33)))
                    val h=(scale*height*.44).toFloat()
                    brush.color=if(i<41)mint else 0xff387058.toInt()
                    canvas.drawLine(x,height/2f-h,x,height/2f+h,brush)
                }
            }
        },-1,dp(54))
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll=ScrollView(this).apply { setBackgroundColor(ink);isFillViewport=true }
        body=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(18),dp(20),dp(18),dp(32))
            background=surface(0,0xff123627.toInt(),0xff0a120e.toInt(),ink)
        }
        scroll.addView(body)
        scroll.setOnApplyWindowInsetsListener { v,i->
            v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            i
        }
        setContentView(scroll)
        label("VEYRION   /   5.1",11,mint,true).letterSpacing=.18f
        gap(4)
        label("Spicetify Studio",31,Color.WHITE,true).letterSpacing=-.04f
        gap(6)
        waveform()
        gap(4)
        button("Open web player",true){web("Player")}
        row("Sign in","Plugins",{web("Login")},{web("Plugins")})
        gap(18)
        panel {
            label("Spotify for Android",21,Color.WHITE,true)
            gap(5)
            installed=label("",14,dim)
            gap(5)
            status=label("Preparing Verse…",14,mint,true)
            gap(3)
            choose=button("Choose Spotify APK") {
                if(!ready) prepare(enable=disabled)
                else runCatching { pick.launch(arrayOf("*/*")) }.onFailure { message("File picker unavailable") }
            }
            setup=button("Set up installed version") {
                startActivity(Intent(this,MainActivity::class.java).setAction(SETUP))
            }
            launch=button("Open Spotify") {
                val intent=packageManager.getLaunchIntentForPackage(SPOTIFY)
                if(intent!=null) startActivity(intent) else message("Spotify is not installed")
            }
            review=button("Included patches") { showPatches() }
            tools=button("Patcher & signing keys") { startActivity(Intent(this,MainActivity::class.java)) }
        }
        row("Setup guide","Credits",{info()},{notices()})
        gap(15)
        label("Web playback depends on Spotify and Android WebView. Native mode installs Spotify separately. Independent build based on Morphe Manager and Spicetify patches.",12,dim)
    }
    override fun onResume(){
        super.onResume()
        val version=runCatching { packageManager.getPackageInfo(SPOTIFY,0).versionName }.getOrNull()
        installed.text = when {
            !supported -> "Native mode needs an ARM64 phone. You can still use the web player."
            version==null -> "Use your own Spotify $VERSION ARM64 file."
            version==VERSION -> "Spotify $version installed · Check sources in the patcher."
            else -> "Installed $version · Native patches require $VERSION ARM64."
        }
        setup.visibility=if(version==VERSION && supported) View.VISIBLE else View.GONE
        launch.visibility=if(version==null) View.GONE else View.VISIBLE
        prepare()
    }
    private fun prepare(enable:Boolean=false) {
        if(setupJob?.isActive==true)return
        ready=false
        setup.isEnabled=false
        choose.isEnabled=false
        review.visibility=View.GONE
        tools.isEnabled=false
        choose.alpha=.55f
        status.text="Preparing Verse…"
        setupJob=lifecycleScope.launch {
            try {
                val entries=withContext(Dispatchers.IO) {
                    withTimeout(90000L) {
                        val repo=bundles
                        val bytes=assets.open("verse.mpp").use { it.readBytes() }
                        val hash=MessageDigest.getInstance("SHA-256")
                        val uid=ByteBuffer.wrap(hash.digest(hash.digest(bytes))).int
                        val existing=repo.awaitReady().sources[uid]
                        when {
                            existing==null -> check(repo.createLocal { bytes.inputStream() }==uid)
                            !existing.enabled && !enable -> return@withTimeout null
                            !existing.enabled -> repo.disable(existing) // upstream toggles
                        }
                        val info=repo.enabledBundlesInfoFlow.first { it.containsKey(uid) }.getValue(uid)
                        check(!info.requiresNewerPatcher && SPOTIFY in info.listedApps && info.patches.isNotEmpty())
                        info.patches.map { it.name to (it.description ?: "Select this option when building Spotify.") }.sortedBy { it.first }
                    }
                }
                disabled=entries==null
                patches=entries.orEmpty()
                ready=!disabled
                status.text=if(ready)"Verse ready · ${patches.size} patches built in" else "Verse is disabled in Sources."
                choose.text=if(ready)"Choose Spotify APK" else "Enable Verse"
                if(ready) review.visibility=View.VISIBLE
            } catch(e:Exception) {
                if(e is CancellationException && e !is TimeoutCancellationException) throw e
                android.util.Log.e("SpiceStudio","Bundle load failed",e)
                status.text="Verse could not load. Retry or check the patcher."
                choose.text="Retry setup"
            } finally {
                tools.isEnabled=true
                setup.isEnabled=ready && supported
                choose.isEnabled=supported || !ready
                choose.alpha=if(choose.isEnabled)1f else .45f
            }
        }
    }
}
