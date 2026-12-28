'use strict';
const $=q=>document.querySelector(q), view=$('#view'),pending=new Map(),workers=new Map();
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const paths={
 Player:'M3 4h18v13H3z M9 21h6 M10 8l5 2.5L10 13z',
 Search:'M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0 M15 15l6 6',
 Library:'M4 3v18 M10 3v18 M15 4l5 16',
 Settings:'M4 6h6m4 0h6M4 12h10m4 0h2M4 18h2m4 0h10 M14 6a2 2 0 1 1-4 0 2 2 0 1 1 4 0M18 12a2 2 0 1 1-4 0 2 2 0 1 1 4 0M10 18a2 2 0 1 1-4 0 2 2 0 1 1 4 0',
 play:'M6 3l14 9L6 21z',pause:'M6 4h4v16H6z M14 4h4v16h-4z',
 next:'M5 5l11 7-11 7z M18 5v14',previous:'M19 5L8 12l11 7z M6 5v14'
};
function icon(k){return '<svg viewBox="0 0 24 24" stroke="currentColor" stroke-width="2" stroke-linejoin="round" stroke-linecap="round" fill="'+(['play','pause','next','previous'].includes(k)?'currentColor':'none')+'"><path d="'+paths[k]+'"/></svg>'}
let seq=0,tab='Player',cloud=false,profile='',current=null,mods=[],timer,ready=false,busy=false,issue='',lastSearch='',artKey='',art='',nextPoll=0,epoch=0;
function call(op,arg=''){return new Promise((resolve,reject)=>{pending.set(++seq,{resolve,reject});Device.call(seq,op,arg)})}
function receive(id,result,error){const p=pending.get(id);if(!p)return;pending.delete(id);error?p.reject(new Error(error)):p.resolve(result)}
function toast(t){clearTimeout(timer);$('#toast').textContent=String(t).slice(0,200);$('#toast').hidden=false;timer=setTimeout(()=>$('#toast').hidden=true,4200)}
function explain(e){return ({'HTTP 403':'Spotify denied access. Check Premium and the app’s user list.','HTTP 401':'Session expired. Reconnect in Settings.','HTTP 404':'Open Spotify and start playback on a device.','HTTP 429':'Spotify request limit reached. Try later.'})[e.message]||e.message}
function button(act,title,style='full'){return '<button class="'+style+'" data-act="'+act+'">'+title+'</button>'}
function control(cmd){return '<button aria-label="'+cmd+'" data-act="'+cmd+'" class="'+(['play','pause'].includes(cmd)&&tab==='Player'?'round':'flat')+'">'+icon(cmd)+'</button>'}
function artist(t){return t.artist||t.artists?.map(a=>a.name).join(', ')||t.owner?.display_name||'Spotify'}
function time(n){return Math.floor(n/60000)+':'+String(Math.floor(n/1000)%60).padStart(2,'0')}
function artBox(){return '<div class="art">'+(art?'<img alt="Album cover" src="'+esc(art)+'">':'<b>Spicetify</b>')+'</div>'}
function drawPlayer(){
 const t=current?.item,cmd=current?.is_playing?'pause':'play';
 $('#mini').innerHTML=t&&tab!=='Player'?'<div class="mini row"><div class="grow" data-act="Player"><b class="clip">'+esc(t.name)+'</b><small class="clip">'+esc(artist(t))+'</small></div>'+control(cmd)+control('next')+'</div>':'';
 if(tab!=='Player')return;
 if(!t){
  view.innerHTML=artBox()+'<h1>'+(cloud?'Ready to play':'Your music, your way')+'</h1><p>'+esc(issue||'Connect your library or control the Spotify app on this phone.')+'</p>'+
   (cloud?button('Search','Find music','primary full'):button('Account','Connect Spotify','primary full'))+
   button('spotify','Open Spotify')+(!cloud?button('Access','Use phone playback','flat full'):'');return;
 }
 const duration=t.duration_ms||0,pos=Math.min(duration,Math.max(0,current.progress_ms||0));
 view.innerHTML='<div class="tag">Playing on '+esc(current.device?.name||'this phone')+'</div>'+artBox()+
 '<h2 style="margin:0" class="clip">'+esc(t.name)+'</h2><p class="clip">'+esc(artist(t))+'</p>'+
 '<div class="track"><div style="width:'+(duration?pos/duration*100:0)+'%"></div></div><div class="row spread"><small>'+time(pos)+'</small><small>'+time(duration)+'</small></div>'+
 '<div class="controls">'+control('previous')+control(cmd)+control('next')+'</div>'+button('spotify','Open Spotify','flat full');
}
async function poll(){
 if(!ready||busy||document.hidden||Date.now()<nextPoll)return;
 busy=true;const version=epoch;
 try{
  const data=JSON.parse(await call(cloud?'now':'local-now')||'{}');
  if(version!==epoch)return;
  current=data;issue=data.item?'':'Start a song in Spotify to activate playback.';
  const t=data.item,key=t?.album?.images?.[0]?.url||'';
  if(key!==artKey){artKey=key;art='';if(key)call('art',key).then(s=>{if(artKey===key){art=s;drawPlayer()}}).catch(()=>{})}
  if(!key)art=t?.cover||'';
  if(t)for(const w of workers.values())sendState(w);
 }catch(e){if(version!==epoch)return;issue=explain(e);current=null;if(e.message==='HTTP 429')nextPoll=Date.now()+60000}
 finally{busy=false;drawPlayer()}
}
async function transport(op,arg=''){
 try{await call(cloud?op:'local-'+op,arg);setTimeout(poll,650)}catch(e){toast(explain(e))}
}
function accessPage(){view.innerHTML='<h1>Phone playback</h1><p>Play a song in the Spotify app, then allow notification access for Spicetify. Android grants broad access to notifications. This app only queries Spotify media sessions for track info and controls.</p>'+button('access','Open Android settings','primary full')+button('spotify','Open Spotify')+button('Player','Return to player')}
function accountPage(){
 view.innerHTML='<h1>Spotify account</h1>'+(cloud?'<div class="panel"><h3>'+esc(profile||'Connected')+'</h3><p>Playback uses your active Spotify device.</p>'+button('logout','Disconnect')+'</div>':
 '<p>Sign in on Spotify’s website to see playlists, liked songs and search. Playback controls require Premium and an active device.</p><div class="panel"><h3>One-time setup</h3><p>Create a Web API app in your Spotify dashboard. Add this exact redirect URI and save it.</p><code>http://127.0.0.1:8000/callback</code>'+button('dashboard','Open dashboard')+
 '<input id="client" aria-label="Client ID" placeholder="Public client ID" maxlength="32" autocomplete="off" spellcheck="false"><small>Use the client ID only. Never enter a client secret or password here.</small>'+button('login','Continue with Spotify','primary full')+'</div>'+button('Access','Use phone playback instead','flat full'));
}
function settings(){
 view.innerHTML='<h1>Settings</h1>'+button('Account',cloud?'Account · '+esc(profile||'Connected'):'Connect Spotify')+button('Access','Phone playback')+
 '<h2>Plugins</h2><div class="panel"><h3>Install from GitHub</h3><input id="repo" placeholder="https://github.com/owner/repo" aria-label="GitHub URL" type="url" autocomplete="off">'+button('github','Install from link','primary full')+button('file','Choose a .js file')+
 '<p>Use a public repo or a link to a single file. New plugins start disabled.</p><small>Enabled plugins see the current track and can change colors, display messages or control playback. Only enable code you trust.</small></div>'+
 '<div id="mods"></div><details><summary>Customize the Spotify app</summary><p>Optional Morphe setup for in-app themes. Check patch compatibility before replacing Spotify. Uninstalling removes downloads.</p>'+button('manager','Get Morphe')+button('patch','Add Spicetify source')+'</details><p>Spicetify 2.0 · Independent Veyrion project</p>';showMods();
}
function showMods(){
 const box=$('#mods');if(!box)return;
 box.innerHTML=mods.map((m,i)=>'<div class="panel"><div class="row spread"><b class="grow" style="overflow-wrap:anywhere">'+esc(m.name)+'</b><button aria-label="Enable plugin '+i+'" role="switch" aria-checked="'+m.on+'" class="switch '+(m.on?'on':'')+'" data-act="toggle:'+i+'"></button></div><small>'+esc(m.error||(m.on?'Enabled':'Disabled'))+' · '+esc(m.sha.slice(0,10))+'</small><div>'+button('remove:'+i,'Remove','del')+'</div></div>').join('');
}
let list=[],listNo=0;
async function results(op,arg=''){
 const n=++listNo,box=$('#results');box.textContent='Loading…';
 try{
  const data=JSON.parse(await call(op,arg));if(n!==listNo||!box.isConnected)return;
  list=(data.tracks?.items||data.items||[]).map(x=>x?.track||x?.item||x).filter(t=>t?.uri);
  box.innerHTML=list.map((t,i)=>'<button class="row list" data-act="track:'+i+'"><span class="thumb">'+icon('play')+'</span><span class="grow"><b class="clip">'+esc(t.name)+'</b><small class="clip">'+esc(artist(t))+'</small></span></button>').join('')||'<p>Nothing found.</p>';
  const images=[...box.querySelectorAll('.thumb')];
  for(let i=0;i<list.length&&box.isConnected&&n===listNo;i++){
   const pics=list[i].album?.images||list[i].images;if(!pics?.length)continue;
   try{const img=document.createElement('img');img.className='thumb';img.alt='';img.src=await call('art',pics[pics.length-1].url);images[i].replaceWith(img)}catch{}
  }
 }catch(e){box.textContent=explain(e)}
}
function render(page){
 tab=page;window.scrollTo(0,0);
 $('nav').innerHTML=['Player','Search','Library','Settings'].map(k=>button(k,icon(k)+k,k===tab?'current':'')).join('');
 drawPlayer();
 if(tab==='Account')accountPage();
 if(tab==='Access')accessPage();
 if(tab==='Settings')settings();
 if(tab==='Search'||tab==='Library'){
  view.innerHTML='<h1>'+tab+'</h1>';
  if(!cloud){view.innerHTML+='<p>Connect Spotify to browse music.</p>'+button('Account','Connect Spotify','primary full');return}
  if(tab==='Search'){
   view.innerHTML+='<form><input type="search" maxlength="150" aria-label="Song or artist" placeholder="Song or artist" value="'+esc(lastSearch)+'"></form><div id="results"></div>';
   $('form').onsubmit=e=>{e.preventDefault();lastSearch=$('input').value.trim();$('input').blur();if(lastSearch)results('search',lastSearch)};
   if(lastSearch)results('search',lastSearch);
  }else{view.innerHTML+='<div class="row">'+button('lists','Playlists','')+button('liked','Liked songs','')+'</div><div id="results" style="margin-top:16px"></div>';results('lists')}
 }
}
function goBack(){if(tab==='Player')return false;render(tab==='Account'||tab==='Access'?'Settings':'Player');return true}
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
 document.documentElement.style.setProperty('--accent',colors.pop()||'#1ed760');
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
   if(a==='notice'&&typeof s==='string')toast('Plugin · '+s.slice(0,120));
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
 const link=$('#repo').value.trim();
 if(op==='github')toast('Reading repository…');
 const m=JSON.parse(await call(op,link));
 if(mods.some(x=>x.id===m.id))return toast('Already installed');
 if(mods.length>=20||JSON.stringify(mods).length+JSON.stringify(m).length>1900000)return toast('Remove a plugin to free space');
 m.on=false;mods.unshift(m);showMods();await save();toast('Installed · disabled');
}
async function sync(){
 epoch++;current=null;art='';artKey='';issue='';nextPoll=0;profile='';lastSearch='';list=[];
 cloud=await call('status')==='true';
 $('#profile').textContent=cloud?'Account':'Connect';
 if(cloud){
  const n=epoch;
  call('me').then(raw=>{if(n!==epoch)return;profile=JSON.parse(raw).display_name||'Account';$('#profile').textContent=profile.slice(0,16)}).catch(e=>toast(explain(e)));
 }
 ready=true;render('Player');poll();
}
$('#profile').onclick=()=>render('Account');
document.addEventListener('click',async e=>{
 const b=e.target.closest('[data-act]');if(!b)return;
 const [op,index]=b.dataset.act.split(':');b.disabled=true;
 try{
  if(['Player','Search','Library','Settings','Account','Access'].includes(op))render(op);
  else if(['play','pause','next','previous'].includes(op))await transport(op);
  else if(op==='track'){await transport('play',list[index].uri);render('Player')}
  else if(['lists','liked'].includes(op))await results(op);
  else if(op==='login'||op==='logout'){
   if(op==='logout')for(const m of mods)stop(m);
   await call(op,$('#client')?.value.trim()||'');await save();await sync();
  }
  else if(op==='file'||op==='github')await install(op);
  else if(op==='toggle'||op==='remove'){
   const m=mods[index];
   if(op==='remove'){stop(m);mods.splice(index,1)}
   else if(m.on)stop(m);else start(m);
   showMods();await save();
  }else if(['spotify','dashboard','access','patch','manager'].includes(op))await call(op);
 }catch(e){toast(explain(e))}finally{b.disabled=false}
});
function wake(){if(ready)poll()}
(async()=>{
 try{
  mods=JSON.parse(await call('read'));
  for(const m of mods)if(m.on)start(m);
  await sync();setInterval(()=>{if(!cloud||tab==='Player'||current)poll()},5000);
 }catch(e){toast(explain(e))}
})();
