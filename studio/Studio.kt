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

/** The patch source is part of this APK. Spotify packages never leave the device for patching. */
class Studio : ComponentActivity() {
    private val bundles: PatchBundleRepository by inject()
    private lateinit var body: LinearLayout
    private lateinit var status: TextView
    private lateinit var installed: TextView
    private lateinit var choose: Button
    private lateinit var tools: Button
    private lateinit var launch: Button
    private var ready = false
    private val mint = 0xff67f5ac.toInt()
    private val dim = 0xffb5c5bd.toInt()
    private val ink = 0xff0a100f.toInt()
    private val supported = Build.SUPPORTED_ABIS.contains("arm64-v8a")
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val name = runCatching {
            contentResolver.query(uri, arrayOf("_display_name"), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull().orEmpty()
        if (uri.scheme != "content" || name.substringAfterLast('.').lowercase() !in setOf("apk","apkm","apks","xapk","zip")) {
            message("Select a Spotify APK or split archive")
            return@registerForActivityResult
        }
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        startActivity(Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_SEND
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
    }

    private fun dp(value:Int) = (value * resources.displayMetrics.density).toInt()
    private fun message(text:String) = Toast.makeText(this,text,Toast.LENGTH_LONG).show()
    private fun gap(h:Int) { body.addView(Space(this),-1,dp(h)) }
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
        gap(10)
        return Button(this).also {
            it.isAllCaps=false
            it.text=title
            it.textSize=16f
            it.typeface=Typeface.DEFAULT_BOLD
            it.setTextColor(if(primary) ink else Color.WHITE)
            it.background=GradientDrawable().apply {
                setColor(if(primary) mint else 0xff222c29.toInt())
                cornerRadius=dp(26).toFloat()
            }
            it.setOnClickListener { run() }
            body.addView(it,-1,dp(54))
        }
    }
    private fun info() {
        AlertDialog.Builder(this).setTitle("Setting up Spotify")
            .setMessage("1. Choose your stock Spotify 9.2.4.2644 ARM64 APK or matching split archive.\n\n2. In the patcher, check the package and version. Keep Spicetify extensions and your preferred theme and visual ad options. Audio ads remain.\n\n3. Build, then confirm installation in Android. If Android requires you to remove Spotify first, that deletes its local data and downloads. Save the patcher signing key for future updates.\n\n4. Open Spotify settings → Spicetify → Marketplace → Extensions. Enable Verse. Use a song’s menu → Spicetify → Synced lyrics to paste your own timed LRC text.")
            .setPositiveButton("Got it",null).show()
    }
    private fun notices() {
        val files=arrayOf("manager-NOTICE","manager-LICENSE","verse-NOTICE","verse-LICENSE","verse-credits.md")
        AlertDialog.Builder(this).setTitle("Credits & licenses").setItems(files) { _, i ->
            val text=assets.open(files[i]).bufferedReader().use { it.readText() }
            AlertDialog.Builder(this).setTitle(files[i]).setMessage(text).setPositiveButton("Close",null).show()
        }.show()
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll=ScrollView(this)
        scroll.setBackgroundColor(ink)
        scroll.isFillViewport=true
        body=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(22),dp(26),dp(22),dp(32))
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xff173829.toInt(),0xff0c1513.toInt(),ink))
        }
        scroll.addView(body)
        scroll.setOnApplyWindowInsetsListener { v,i->
            v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            i
        }
        setContentView(scroll)
        label("VEYRION   /   ANDROID",12,mint,true).letterSpacing=0.16f
        gap(10)
        label("Spicetify Studio",33,Color.WHITE,true).letterSpacing=-0.04f
        gap(14)
        body.addView(object:View(this){
            private val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap=Paint.Cap.ROUND }
            override fun onDraw(canvas:Canvas){
                val step=width/49f
                brush.strokeWidth=step*.55f
                for(i in 0..48) {
                    val x=step*(i+.5f)
                    val scale=(.26+.73*kotlin.math.abs(kotlin.math.sin(i*.108)))*(.33+.65*kotlin.math.abs(kotlin.math.cos(i*.38)))
                    val h=(scale*height*.46).toFloat()
                    brush.color=if(i<32)mint else 0xff426155.toInt()
                    canvas.drawLine(x,height/2f-h,x,height/2f+h,brush)
                }
            }
        },-1,dp(88))
        gap(12)
        label("Spotify for Android",21,Color.WHITE,true)
        gap(5)
        installed=label("",14,dim)
        status=label("Preparing Verse…",14,mint)
        gap(4)
        choose=button("Choose Spotify APK",true) {
            if(!ready) prepare()
            else runCatching { pick.launch(arrayOf("*/*")) }.onFailure { message("File picker unavailable") }
        }
        launch=button("Open Spotify") {
            val intent=packageManager.getLaunchIntentForPackage("com.spotify.music")
            if(intent!=null) startActivity(intent) else message("Spotify is not installed")
        }
        tools=button("Patcher & signing keys") { startActivity(Intent(this,MainActivity::class.java)) }
        gap(8)
        label("How to install  ›",15,mint,true).apply {
            setPadding(0,dp(10),0,dp(10));setOnClickListener { info() }
        }
        gap(14)
        label("Web player",21,Color.WHITE,true)
        gap(5)
        label("Use the built-in player and JS plugins without a Spotify APK. Native extensions are separate.",14,dim)
        button("Open web player") { startActivity(Intent(this,com.veyrion.spice.Main::class.java)) }
        gap(24)
        label("Independent build with a modified Morphe Manager and Spicetify patches. Unaffiliated with Spotify, Morphe or Spicetify.",12,dim)
        label("Credits & licenses",14,mint,true).apply {
            setPadding(0,dp(16),0,dp(12));setOnClickListener { notices() }
        }
        prepare()
    }
    override fun onResume(){
        super.onResume()
        val version=runCatching { packageManager.getPackageInfo("com.spotify.music",0).versionName }.getOrNull()
        installed.text = when {
            !supported -> "Native mode needs an ARM64 phone. You can still use the web player."
            version==null -> "Use your own Spotify 9.2.4.2644 ARM64 file."
            version=="9.2.4.2644" -> "Spotify $version installed · ARM64"
            else -> "Installed $version · Native patches require 9.2.4.2644 ARM64."
        }
        launch.visibility=if(version==null) View.GONE else View.VISIBLE
    }
    private fun prepare() {
        choose.isEnabled=false
        tools.isEnabled=false
        choose.alpha=.55f
        status.text="Preparing Verse…"
        lifecycleScope.launch {
            try {
                val count=withContext(Dispatchers.IO) {
                    withTimeout(90000L) {
                        val repo=bundles
                        val bytes=assets.open("verse.mpp").use { it.readBytes() }
                        val hash=MessageDigest.getInstance("SHA-256")
                        val uid=ByteBuffer.wrap(hash.digest(hash.digest(bytes))).int
                        val existing=repo.awaitReady().sources[uid]
                        if(existing==null || repo.awaitReady().info[uid]?.patches.isNullOrEmpty()){
                            checkNotNull(repo.createLocal { bytes.inputStream() })
                        } else if (!existing.enabled) repo.disable(existing)
                        val info=repo.allBundlesInfoFlow.first { it[uid]?.enabled == true }[uid]!!
                        check(!info.requiresNewerPatcher && "com.spotify.music" in info.listedApps)
                        info.patches.size
                    }
                }
                ready=true
                status.text="Verse ready · $count patches built in"
                choose.text="Choose Spotify APK"
            } catch(e:Exception) {
                if(e is CancellationException && e !is TimeoutCancellationException) throw e
                android.util.Log.e("SpiceStudio","Bundle load failed",e)
                status.text="Verse could not load. Retry or check the patcher."
                choose.text="Retry setup"
            } finally {
                tools.isEnabled=true
                choose.isEnabled=supported || !ready
                choose.alpha=if(choose.isEnabled)1f else .45f
            }
        }
    }
}
