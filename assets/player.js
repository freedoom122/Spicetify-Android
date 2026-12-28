function spotifyAdapter(op,color){
 if(location.origin!=='https://open.spotify.com'||window.top!==window||document.querySelector('input[type=password]'))return null;
 const q=selector=>document.querySelector(selector);
 const test=name=>q('[data-testid="'+name+'"]');
 const text=node=>(node?.textContent||'').trim().slice(0,320);
 if(op==='accent'){
  const id='veyrion-player-accent';
  let style=document.getElementById(id);
  if(!color){style?.remove();return true}
  if(!/^#[a-f0-9]{6}$/i.test(color)||!document.head)return false;
  if(!style){style=document.createElement('style');style.id=id;document.head.appendChild(style)}
  style.textContent=':root,body,body *{--background-bright-accent:'+color+'!important;--text-bright-accent:'+color+'!important;--essential-bright-accent:'+color+'!important;--spice-button:'+color+'!important}'+
   '[data-testid="control-button-playpause"],[data-testid="play-button"]{background-color:'+color+'!important;color:#111!important}'+
   '[data-testid="now-playing-bar"],[data-testid="now-playing-widget"]{box-shadow:inset 0 2px '+color+'!important}';
  return true;
 }
 const bar=test('now-playing-widget')||test('now-playing-bar')||test('now-playing-view')||test('player-bar');
 const song=test('context-item-link')||bar?.querySelector('a[href*="/track/"]');
 const meta=navigator.mediaSession?.metadata;
 const media=Array.from(document.querySelectorAll('audio,video')).find(m=>!m.paused)||q('audio');
 const toggle=test('control-button-playpause')||test('play-pause-button')||bar?.querySelector('button[aria-label="Play"],button[aria-label="Pause"]');
 const state=navigator.mediaSession?.playbackState;
 const playing=state==='playing'?true:state==='paused'?false:media?!media.paused:toggle?.getAttribute('aria-label')==='Pause';
 if(op!=='now'){
  const btn=op==='next'?test('control-button-skip-forward')||test('skip-forward-button'):
   op==='previous'?test('control-button-skip-back')||test('skip-back-button'):toggle;
  if(!btn||btn.disabled||btn.getAttribute('aria-disabled')==='true'||!btn.getClientRects().length)return false;
  if((op==='play'&&playing)||(op==='pause'&&!playing))return true;
  btn.click();return true;
 }
 const name=text(song)||(meta?.title||'').slice(0,320);
 if(!name)return {};
 const artist=text(test('context-item-info-artist')||bar?.querySelector('a[href*="/artist/"]'))||(meta?.artist||'').slice(0,320);
 const id=song?.getAttribute('href')?.match(/\/track\/([a-zA-Z0-9]{22})/);
 const ms=(selector,fallback)=>{
  const raw=text(test(selector));
  const n=/^\d+(:\d\d){1,2}$/.test(raw)?raw.split(':').reduce((a,b)=>a*60+Number(b),0):fallback;
  return Number.isFinite(n)?Math.round(n*1000):0;
 };
 return {item:{name,artist,uri:id?'spotify:track:'+id[1]:'',album:{name:(meta?.album||'').slice(0,320)},duration_ms:ms('playback-duration',media?.duration)},
  progress_ms:ms('playback-position',media?.currentTime),is_playing:playing};
}
