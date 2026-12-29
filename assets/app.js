'use strict';
const $=q=>document.querySelector(q), view=$('#view'),pending=new Map(),workers=new Map();
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const paths={
 Player:'M3 4h18v13H3z M9 21h6 M10 8l5 2.5L10 13z',
 Search:'M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0 M15 15l6 6',
 Library:'M4 3v18 M10 3v18 M15 4l5 16',
 Verse:'M4 5h16M4 10h10M4 15h13M4 20h8',
 Settings:'M4 6h6m4 0h6M4 12h10m4 0h2M4 18h2m4 0h10 M14 6a2 2 0 1 1-4 0 2 2 0 1 1 4 0M18 12a2 2 0 1 1-4 0 2 2 0 1 1 4 0M10 18a2 2 0 1 1-4 0 2 2 0 1 1 4 0',
 play:'M6 3l14 9L6 21z',pause:'M6 4h4v16H6z M14 4h4v16h-4z',
 next:'M5 5l11 7-11 7z M18 5v14',previous:'M19 5L8 12l11 7z M6 5v14'
};
function icon(k){return '<svg viewBox="0 0 24 24" stroke="currentColor" stroke-width="2" stroke-linejoin="round" stroke-linecap="round" fill="'+(['play','pause','next','previous'].includes(k)?'currentColor':'none')+'"><path d="'+paths[k]+'"/></svg>'}
let seq=0,tab='Settings',current=null,mods=[],timer,ready=false,busy=false,issue='',art='',epoch=0;
let settingsRequested='Settings';
function call(op,arg=''){return new Promise((resolve,reject)=>{pending.set(++seq,{resolve,reject});Device.call(seq,op,arg)})}
function receive(id,result,error){const p=pending.get(id);if(!p)return;pending.delete(id);error?p.reject(new Error(error)):p.resolve(result)}
function toast(t){clearTimeout(timer);$('#toast').textContent=String(t).slice(0,200);$('#toast').hidden=false;timer=setTimeout(()=>$('#toast').hidden=true,4200)}
function explain(e){return e.message}
function button(act,title,style='full'){return '<button class="'+style+'" data-act="'+act+'">'+title+'</button>'}
function control(cmd){return '<button aria-label="'+cmd+'" data-act="'+cmd+'" class="'+(['play','pause'].includes(cmd)&&tab==='Player'?'round':'flat')+'">'+icon(cmd)+'</button>'}
function artist(t){return t.artist||t.artists?.map(a=>a.name).join(', ')||t.owner?.display_name||'Spotify'}
function drawPlayer(){
 const t=current?.item,cmd=current?.is_playing?'pause':'play';
 $('#mini').innerHTML=t?'<div class="mini row"><div class="grow" data-act="Player"><b class="clip">'+esc(t.name)+'</b><small class="clip">'+esc(artist(t))+'</small></div>'+control(cmd)+control('next')+'</div>':'';
}
async function poll(){
 if(!ready||busy)return;
 busy=true;const version=epoch;
 try{
  const data=JSON.parse(await call('local-now')||'{}');
  if(version!==epoch)return;
  current=data;issue=data.item?'':'Start a song in the web player.';
  art=data.item?.cover||'';
  if(data.item)for(const w of workers.values())sendState(w);
 }catch(e){if(version!==epoch)return;issue=explain(e);current=null;art=''}
 finally{busy=false;drawPlayer();samplePosition()}
}
async function transport(op){
 try{await call('local-'+op);setTimeout(poll,650)}catch(e){toast(explain(e))}
}
// Verse keeps user-supplied LRC in app-private storage. It never posts text to plugins.
let verse={key:'',text:'',offset:0,lines:[],editing:false,active:-2};
let verseRequest=0,writeQueue=Promise.resolve(),clock=0,position=0,lastTrack='';
function trackKey(){
 const t=current?.item;
 return t?(t.uri||JSON.stringify([t.name,artist(t),t.album?.name||'']).slice(0,1000)):'';
}
function parseLines(raw){
 const lines=[];
 for(const line of raw.split(/\r?\n/)){
  const tags=[...line.matchAll(/\[(\d{1,3}):([0-5]\d)(?:[.:](\d{1,3}))?\]/g)];
  if(!tags.length)continue;
  const words=line.slice(tags[tags.length-1].index+tags[tags.length-1][0].length).trim().slice(0,500);
  if(!words)continue;
  for(const [,min,sec,fraction=''] of tags){
   lines.push({time:(+min*60 + +sec)*1000+Number(fraction.padEnd(3,'0')),words});
   if(lines.length>1500)throw new Error('Use up to 1,500 timed lines.');
  }
 }
 return lines.sort((a,b)=>a.time-b.time);
}
function displayTime(n){
 n=Math.floor(Math.max(0,n)/1000);
 return Math.floor(n/60)+':'+String(n%60).padStart(2,'0');
}
function samplePosition(){
 const id=trackKey(),pos=Math.max(0,Number(current?.progress_ms)||0),now=performance.now();
 if(id!==lastTrack||pos!==position||!current?.is_playing){clock=now;position=pos;lastTrack=id}
 if(tab==='Verse'&&verse.key!==id&&!verse.editing)loadVerse();
}
function highlight(){
 if(tab!=='Verse'||verse.editing||!verse.lines.length||verse.key!==trackKey())return;
 const t=position+(current?.is_playing?Math.min(performance.now()-clock,1650):0);
 const info=$('#verseTime');if(!info)return;
 info.textContent=displayTime(t)+' / '+displayTime(current.item.duration_ms||0);
 let lo=0,hi=verse.lines.length;
 while(lo<hi){const mid=(lo+hi)>>1;if(verse.lines[mid].time<=t+verse.offset)lo=mid+1;else hi=mid}
 const selected=lo-1;
 if(selected===verse.active)return;
 verse.active=selected;
 const list=$('#lines');
 list.querySelector('.active')?.classList.remove('active');
 const row=list.children[selected];
 if(row){row.classList.add('active');list.scrollTo({top:row.offsetTop-(list.clientHeight-row.clientHeight)/2,behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'})}
 else list.scrollTop=0;
}
async function loadVerse(){
 const request=++verseRequest,key=trackKey(),item=current?.item;
 verse={key,lines:[],offset:0,text:'',active:-2,editing:false,title:item?.name,artist:item?artist(item):''};
 if(!key){
  view.innerHTML='<h1>Verse</h1><div class="panel"><h3>Play a track first</h3><p>When the player shows a track, you can add your own synced lyrics here.</p>'+button('Player','Open player','primary full')+'</div>';
  return;
 }
 view.innerHTML='<h1>Verse</h1><p>Loading saved lyrics…</p>';
 try{
  await writeQueue.catch(()=>{});
  const result=JSON.parse(await call('verse-read',JSON.stringify({key})));
  if(request!==verseRequest||tab!=='Verse')return;
  verse.text=result.text||'';verse.offset=result.offset||0;
  verse.lines=parseLines(verse.text);
  drawVerse(false);
 }catch(e){if(request===verseRequest&&tab==='Verse'){drawVerse(false);toast(explain(e))}}
}
function drawVerse(edit){
 const v=verse;v.editing=edit;v.active=-2;
 const title='<div class="tag">Verse · synced lyrics</div><h1 class="song">'+esc(v.title)+'</h1><p>'+esc(v.artist)+'</p>';
 if(edit){
  view.innerHTML=title+'<div class="panel"><label for="lrcText">Your timed lyrics</label><textarea id="lrcText" maxlength="65536" placeholder="[00:01.50] Your first line" spellcheck="false"></textarea><small>Saved on this device for this track only.</small>'+button('lrc','Import .lrc')+button('saveVerse','Save lyrics','primary full')+button('cancelVerse','Cancel')+(v.text?button('clearVerse','Delete saved lyrics','del'):'')+'</div>';
  $('#lrcText').value=v.text;return;
 }
 if(!v.lines.length){
  view.innerHTML=title+'<div class="panel"><h3>Add synced lyrics</h3><p>Import a timed LRC file or paste your own lines. Verse follows the player’s reported position.</p>'+button('editVerse','Add lyrics','primary full')+'</div>';return;
 }
 view.innerHTML=title+'<div id="lines" tabindex="0">'+v.lines.map(l=>'<div>'+esc(l.words)+'</div>').join('')+'</div><div class="row spread"><small id="verseTime"></small>'+button('editVerse','Edit lyrics','flat')+'</div><div class="row spread">'+button('later','−250 ms','timing')+'<b id="offset"></b>'+button('earlier','+250 ms','timing')+'</div><small>Positive timing shows lines earlier.</small>';
 updateOffset();highlight();
}
function updateOffset(){
 $('#offset').textContent=(verse.offset>0?'+':'')+(verse.offset/1000).toFixed(2)+' s';
}
function writeVerse(text,offset){
 const data=JSON.stringify({key:verse.key,text,offset});
 writeQueue=writeQueue.catch(()=>{}).then(()=>call('verse-write',data));
 return writeQueue;
}
async function verseAction(op){
 const v=verse;
 if(op==='editVerse')return drawVerse(true);
 if(op==='cancelVerse')return loadVerse();
 if(op==='lrc'){
  const file=await call('lrc');
  if(verse===v&&$('#lrcText'))$('#lrcText').value=file;
  return;
 }
 if(op==='earlier'||op==='later'){
  const next=Math.max(-30000,Math.min(30000,v.offset+(op==='earlier'?250:-250)));
  await writeVerse(v.text,next);
  if(verse===v&&$('#offset')){v.offset=next;updateOffset();highlight()}
  return;
 }
 if(op==='clearVerse'){
  $('#lrcText').value='';
  $('[data-act=clearVerse]').textContent='Confirm deletion';
  $('[data-act=clearVerse]').dataset.act='deleteVerse';return;
 }
 const text=op==='deleteVerse'?'':$('#lrcText').value.trim();
 if(op!=='deleteVerse'&&!parseLines(text).length)throw new Error('Add timestamps like [00:01.50] before each line.');
 await writeVerse(text,text?v.offset:0);
 if(verse===v&&tab==='Verse'){toast(text?'Lyrics saved':'Lyrics deleted');await loadVerse()}
}
setInterval(highlight,220);
function settings(){
 const on=mods.filter(m=>m.on).length;
 view.innerHTML='<div class="tag" id="modCount">'+on+' active · '+mods.length+' installed</div><h1>Plugins</h1>'+
 '<div class="row tools">'+button('spotify','Open player','primary grow')+button('Login','Sign in with Spotify','grow')+'</div>'+
 '<div class="panel install"><h3>Install a plugin</h3><input id="repo" placeholder="github.com/owner/repo" aria-label="GitHub URL" type="url" autocomplete="off" autocapitalize="off">'+
 '<div class="row">'+button('github','Install from link','primary grow')+button('file','Local .js','grow')+'</div><small>Use a public repository or a single JS file. New plugins start disabled.</small></div>'+
 '<h2>Installed</h2><div id="mods"></div>'+
 '<h2>Player</h2><div class="panel"><p>Use your email to sign in. Spotify may limit playback in Android WebView.</p>'+button('Verse','Verse · synced lyrics')+
 button('reload','Reload player')+button('exit','Back to Studio')+'</div>'+
 '<p>Only enable trusted scripts. Plugins can see the track, control playback and show messages. Desktop scripts requiring direct page access are unsupported.</p>';
 showMods();
}
function showMods(){
 const box=$('#mods');if(!box)return;
 $('#modCount').textContent=mods.filter(m=>m.on).length+' active · '+mods.length+' installed';
 box.innerHTML=mods.map((m,i)=>'<div class="panel mod"><div class="row spread"><b class="grow" style="overflow-wrap:anywhere">'+esc(m.name)+'</b><button aria-label="Enable '+esc(m.name)+'" role="switch" aria-checked="'+m.on+'" class="switch '+(m.on?'on':'')+'" data-act="toggle:'+i+'"></button></div><div class="row spread"><small>'+esc(m.error||(m.on?'Enabled':'Disabled'))+' · '+esc(m.sha.slice(0,10))+'</small>'+button('remove:'+i,'Remove','del')+'</div></div>').join('')||'<p>No plugins yet. Use a link or a file to install one.</p>';
}
function render(page){
 ++verseRequest;tab=page;window.scrollTo(0,0);
 call('pane',page);
 $('nav').innerHTML=['Player','Search','Library','Verse','Settings'].map(k=>button(k,icon(k)+(k==='Settings'?'Plugins':k),k===tab?'current':'')).join('');
 drawPlayer();
 if(tab==='Verse')loadVerse();else settings();
}
function openSettings(page='Settings'){settingsRequested=page;if(ready)render(page)}
// The plugin gets a worker global only. No account data or native bridge is posted.
function runtime(){
 const events=new EventTarget();
 const Player={
  data:{},isPlaying:()=>!!Player.active,getProgress:()=>Player.progress||0,
  getDuration:()=>Player.data.item?.duration||0,
  addEventListener:(...a)=>events.addEventListener(...a),removeEventListener:(...a)=>events.removeEventListener(...a)
 };
 for(const action of ['next','previous','play','pause'])Player[action]=()=>postMessage({action});
 Player.togglePlay=()=>Player.isPlaying()?Player.pause():Player.play();
 self.Spicetify={Player,showNotification:text=>postMessage({action:'notice',text:String(text).slice(0,120)}),setAccent:text=>postMessage({action:'accent',text})};
 self.addEventListener('message',e=>{
  if(e.data.ping){postMessage({action:'alive'});return}
  const {item,playing,progress}=e.data,old=Player.data.item,was=Player.active;
  Player.data={item};Player.active=playing;Player.progress=progress;
  function emit(name){const ev=new Event(name);ev.data=Player.data;events.dispatchEvent(ev)}
  if(!old||item.uri!==old.uri||item.name!==old.name)emit('songchange');
  if(was!==playing)emit('onplaypause');
  emit('onprogress');
 });
}
function sendState(w){
 const t=current?.item;if(!t)return;
 w.worker.postMessage({item:{name:t.name,uri:t.uri,duration:t.duration_ms,artists:t.artists?.map(a=>({name:a.name}))||[{name:artist(t)}],isExplicit:!!t.explicit,metadata:{title:t.name,artist_name:artist(t),album_title:t.album?.name||''}},playing:!!current.is_playing,progress:current.progress_ms});
}
function recolor(){
 const colors=[...workers.values()].map(w=>w.color).filter(Boolean);
 const color=colors.pop()||'';document.documentElement.style.setProperty('--accent',color||'#1ed760');
 call('accent',color);
}
function stop(m){
 const w=workers.get(m.id);if(w){clearInterval(w.timer);w.worker.terminate();workers.delete(m.id)}
 m.on=false;recolor();
}
let chain=Promise.resolve();
function save(){
 const json=JSON.stringify(mods);
 chain=chain.catch(()=>{}).then(()=>call('save',json));return chain;
}
function fail(m,message){
 stop(m);m.error=message;showMods();save().catch(e=>toast(e.message));toast(message);
}
let lastCommand=0;
function start(m){
 m.error='';m.on=true;
 try{
  const blob=new Blob(['(' +runtime.toString()+')();\n',m.src,'\n;postMessage({action:"alive"});'],{type:'text/javascript'});
  const url=URL.createObjectURL(blob);
  const w={worker:new Worker(url),alive:true,count:0};
  URL.revokeObjectURL(url);workers.set(m.id,w);
  w.worker.onerror=e=>{e.preventDefault();if(workers.get(m.id)===w)fail(m,'Plugin error. Check mobile compatibility.')};
  w.worker.onmessage=e=>{
   if(workers.get(m.id)!==w)return;
   if(++w.count>40){fail(m,'Plugin sent too many messages');return}
   const a=e.data?.action,s=e.data?.text;
   if(a==='alive')w.alive=true;
   if(a==='accent'&&typeof s==='string'&&/^#[a-f0-9]{6}$/i.test(s)){w.color=s;recolor()}
   if(a==='notice'&&typeof s==='string'&&Date.now()-(w.noticed||0)>2000){w.noticed=Date.now();toast('Plugin · '+s.slice(0,120));call('notice',s.slice(0,120))}
   if(['pause','play','next','previous'].includes(a)&&current?.item&&Date.now()-lastCommand>2500){
    lastCommand=Date.now();transport(a);
   }
  };
  w.timer=setInterval(()=>{
   if(document.hidden){w.alive=true;return}
   if(!w.alive){fail(m,'Unresponsive plugin disabled');return}
   w.alive=false;w.count=0;w.worker.postMessage({ping:true});
  },3000);
  sendState(w);
 }catch{fail(m,'Worker unavailable. Update Android System WebView.')}
}
async function install(op){
 const link=$('#repo').value.trim().replace(/^(?:www[.])?github[.]com\//i,'https://github.com/');
 if(op==='github')toast('Reading repository…');
 const m=JSON.parse(await call(op,link));
 if(mods.some(x=>x.id===m.id))return toast('Already installed');
 if(mods.length>=20||JSON.stringify(mods).length+JSON.stringify(m).length>1900000)return toast('Remove a plugin to free space');
 m.on=false;mods.unshift(m);showMods();await save();toast('Installed · disabled');
}
$('#profile').onclick=()=>call('exit');
document.addEventListener('click',async e=>{
 const b=e.target.closest('[data-act]');if(!b)return;
 const [op,index]=b.dataset.act.split(':');b.disabled=true;
 try{
  if(op==='Settings'||op==='Verse')render(op);
  else if(op==='exit'||op==='reload')await call(op);
  else if(['editVerse','cancelVerse','clearVerse','deleteVerse','saveVerse','lrc','earlier','later'].includes(op))await verseAction(op);
  else if(['spotify','Login','Player','Search','Library'].includes(op))await call('spotify',op);
  else if(['play','pause','next','previous'].includes(op))await transport(op);
  else if(op==='file'||op==='github')await install(op);
  else if(op==='toggle'||op==='remove'||op==='confirm'){
   const m=mods[index];
   if(op==='remove'){
    b.textContent='Confirm removal';b.dataset.act='confirm:'+index;
    setTimeout(()=>{if(b.isConnected){b.textContent='Remove';b.dataset.act='remove:'+index}},4000);return;
   }
   if(op==='confirm'){stop(m);mods.splice(index,1)}
   else if(m.on)stop(m);else start(m);
   showMods();await save();
  }
 }catch(e){toast(explain(e))}finally{b.disabled=false}
});
function wake(){if(ready)poll()}
(async()=>{
 try{
  const saved=await call('read');
  mods=JSON.parse(saved);
  if(saved==='[]'&&await call('first')==='yes'){
   mods=[{name:'Glacier · cyan player',id:'glacier',sha:'built-in',src:'Spicetify.setAccent("#8be9fd");',on:false},
    {name:'Now playing alerts',id:'alerts',sha:'built-in',src:'Spicetify.Player.addEventListener("songchange",()=>Spicetify.showNotification(Spicetify.Player.data.item.name));',on:false}];
   await save();
  }
  for(const m of mods)if(m.on)start(m);
  ready=true;render(settingsRequested);poll();
 }catch(e){toast(explain(e))}
})();
