// v40:
// 1) Namaz bildirimi: Android'e ~2 aylık vakit takvimi gönderilir (uygulama günlerce açılmasa da vakitler güncel kalır).
//    Bildirim açılınca pil kısıtlaması varsa kaldırılması önerilir (bazı telefonlar alarmları geciktiriyor).
// 2) Tema: açık = "Gündüz" (beyaz + lacivert + altın), koyu = "Gece" (lacivert + altın); widget da aynı temaya geçer.
// 3) Kur'an dinleme çubuğu: altta sabit; "5/30" ayet sayacı, oynat/duraklat ve tek dokunuşla okuma ayarları.
(function(){
const $id=id=>document.getElementById(id);
const native=()=>window.Capacitor?.Plugins?.IslamNative||(typeof nativeIslam==='function'?nativeIslam():null);

// ---------- 1) Namaz vakti takvimi ----------
const pad=n=>String(n).padStart(2,'0');
const ymd=d=>`${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}`;
const clean=t=>String(t||'').trim().split(' ')[0];
const ORDER=['Fajr','Sunrise','Dhuhr','Asr','Maghrib','Isha'];
async function monthCalendar(year,month,c){
 const key=`prayer-cal:v40:${c.latitude.toFixed(2)}:${c.longitude.toFixed(2)}:${year}-${pad(month)}`;
 const cached=JSON.parse(localStorage.getItem(key)||'null');if(cached)return cached;
 const r=await fetch(`https://api.aladhan.com/v1/calendar/${year}/${month}?latitude=${encodeURIComponent(c.latitude)}&longitude=${encodeURIComponent(c.longitude)}&method=13&school=0`);
 if(!r.ok)throw Error('takvim '+r.status);
 const j=await r.json();if(j.code!==200||!Array.isArray(j.data))throw Error('takvim verisi');
 const out={};
 for(const day of j.data){const [d,m,y]=String(day.date?.gregorian?.date||'').split('-');if(!y)continue;const times=ORDER.map(k=>clean(day.timings?.[k]));if(times.every(Boolean))out[`${y}-${m}-${d}`]=times}
 localStorage.setItem(key,JSON.stringify(out));
 return out;
}
async function buildSchedule(){
 const c=appState?.location;if(!c)return '';
 const now=new Date(),next=new Date(now.getFullYear(),now.getMonth()+1,1);
 const [a,b]=await Promise.all([monthCalendar(now.getFullYear(),now.getMonth()+1,c),monthCalendar(next.getFullYear(),next.getMonth()+1,c).catch(()=>({}))]);
 const all={...a,...b},today=ymd(now),out={};
 // Uygulamada gösterilen bugünün vakitleri esas alınır (aynı kaynak, aynı ayar).
 if(appState?.prayers?.timings)all[today]=ORDER.map(k=>clean(appState.prayers.timings[k]));
 Object.keys(all).sort().filter(k=>k>=today).slice(0,45).forEach(k=>out[k]=all[k]);
 return JSON.stringify(out);
}
if(typeof syncPrayerNotification==='function'){
 syncPrayerNotification=async function(){
  const n=native();if(!n?.setPrayerNotification)return;
  const enabled=$id('notify-enabled'),mode=$id('notify-mode');
  if(!enabled?.checked){await n.stopPrayerNotification();return}
  if(!appState.prayers)return;
  let schedule='';try{schedule=await buildSchedule()}catch(_){}
  const times=prayerMap.map(([k,l])=>`${l} ${appState.prayers.timings[k]}`).join(' · ');
  await n.setPrayerNotification({mode:mode?.value||'next',times,schedule});
 };
}
// Bildirimin uygulama kapalıyken de güncel kalması için tek seferlik izin rehberi
function waitReturn(){return new Promise(r=>{const f=()=>{if(document.visibilityState==='visible'){document.removeEventListener('visibilitychange',f);setTimeout(r,600)}};document.addEventListener('visibilitychange',f);setTimeout(()=>{document.removeEventListener('visibilitychange',f);r()},90000)})}
async function notifSetup(){
 const n=native();if(!n?.getBatteryStatus)return;
 try{
  const {ignoring}=await n.getBatteryStatus();
  if(!ignoring&&confirm('1/2 · Pil kısıtlaması\n\nVakit bildiriminin her dakika güncellenmesi ve ezanın tam vaktinde gelmesi için İslam Rehberi\'nin pil kısıtlaması kaldırılmalı.\n\nAçılan pencerede "İzin ver"e basın.\n\nŞimdi açılsın mı?')){await n.requestBatteryExemption();await waitReturn()}
 }catch(_){}
 try{
  if(!n.getAutostartInfo)return;
  const {available}=await n.getAutostartInfo();
  if(available&&confirm('2/2 · Otomatik başlatma\n\nTelefonunuz kapalı uygulamaların arka planda çalışmasını engelliyor. Bu yüzden bildirim güncellenmiyor ve telefon kapanıp açılınca kayboluyor.\n\nAçılacak ekranda listeden İslam Rehberi\'ni bulup anahtarını AÇIN, sonra geri gelin.\n\nŞimdi açılsın mı?'))await n.openAutostartSettings();
 }catch(_){}
}
window.notifSetup=notifSetup;
$id('notify-enabled')?.addEventListener('change',e=>{if(e.target.checked)setTimeout(()=>{localStorage.setItem('notif-setup-v42','1');notifSetup()},1200)});
setTimeout(()=>{if($id('notify-enabled')?.checked&&native()?.getAutostartInfo&&!localStorage.getItem('notif-setup-v42')){localStorage.setItem('notif-setup-v42','1');notifSetup()}},3000);

// ---------- 2) Tema ----------
function themeName(){return document.documentElement.classList.contains('dark')?'gece':'gunduz'}
function applyThemeExtras(){
 const night=themeName()==='gece';
 document.querySelector('meta[name="theme-color"]')?.setAttribute('content',night?'#0A1220':'#13233D');
 const btn=$id('theme');if(btn){btn.setAttribute('aria-label',night?'Gündüz temasına geç':'Gece temasına geç');btn.title=night?'Gündüz teması':'Gece teması'}
 native()?.setAppTheme?.({theme:themeName()}).catch?.(()=>{});
}
$id('theme')?.addEventListener('click',()=>setTimeout(applyThemeExtras,0));
applyThemeExtras();

// ---------- 3) Kur'an dinleme çubuğu ----------
const player=$id('quran-audio');
const ICON={
 play:'<svg viewBox="0 0 24 24" fill="currentColor"><path d="M8 5.5v13a1 1 0 0 0 1.5.86l10.4-6.5a1 1 0 0 0 0-1.72L9.5 4.64A1 1 0 0 0 8 5.5Z"/></svg>',
 pause:'<svg viewBox="0 0 24 24" fill="currentColor"><rect x="6.5" y="5" width="4" height="14" rx="1.2"/><rect x="13.5" y="5" width="4" height="14" rx="1.2"/></svg>',
 gear:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 7h10M18 7h2M4 17h4M12 17h8"/><circle cx="16" cy="7" r="2"/><circle cx="10" cy="17" r="2"/></svg>'
};
const bar=document.createElement('div');bar.id='listen-bar';bar.setAttribute('role','region');bar.setAttribute('aria-label','Kur’an dinleme çubuğu');
bar.innerHTML=`<button type="button" class="lb-settings" aria-label="Okuma ayarlarını aç">${ICON.gear}<span>Ayarlar</span></button>
<div class="lb-info"><b class="lb-title">—</b><small><span class="lb-count">—</span> <span class="lb-state"></span></small><div class="lb-progress"><i></i></div></div>
<button type="button" class="lb-play" aria-label="Oynat">${ICON.play}</button>`;
document.body.append(bar);
function surah(){const n=Number($id('v19-surah-select')?.value||state?.selected||0);return state?.corpus?.surahs?.[n-1]}
function playing(){
 const t=document.querySelector('#verses .v17-player.active .v17-toggle')?.textContent;
 return t==='❚❚'||(player&&!player.paused&&!player.ended&&player.currentTime>0);
}
let shownState='';
function update(){
 const onQuran=$id('page-quran')?.classList.contains('active');
 document.body.classList.toggle('on-quran',!!onQuran);
 const s=surah();bar.classList.toggle('ready',!!(onQuran&&s&&document.querySelector('#verses .verse')));
 if(!s)return;
 const total=s.ayahs.length,cur=document.querySelector('#verses .is-playing');
 const n=cur?.classList.contains('basmala-card')?0:Number(cur?.id?.split('-')[1]||0);
 const on=playing();
 bar.querySelector('.lb-title').textContent=`${s.number}. ${s.name} Suresi`;
 bar.querySelector('.lb-count').textContent=cur?(n?`${n}/${total}`:`Besmele`):`${total} ayet`;
 bar.querySelector('.lb-state').textContent=cur?(on?'· okunuyor':'· duraklatıldı'):'';
 bar.querySelector('.lb-progress i').style.width=cur&&n?`${n/total*100}%`:'0%';
 const st=on?'pause':'play';
 if(st!==shownState){shownState=st;const b=bar.querySelector('.lb-play');b.innerHTML=ICON[st];b.setAttribute('aria-label',on?'Duraklat':'Oynat')}
}
bar.querySelector('.lb-play').addEventListener('click',()=>{
 const tg=document.querySelector('#verses .v17-player.active .v17-toggle');
 if(tg){tg.click()}else if(player&&player.src&&!player.ended&&player.currentTime>0&&document.querySelector('#verses .is-playing')){player.paused?player.play().catch(()=>{}):player.pause()}
 else $id('play-arabic')?.click();
 setTimeout(update,150);
});
bar.querySelector('.lb-settings').addEventListener('click',()=>{
 const setup=document.querySelector('.quran-setup');if(!setup)return;
 setup.classList.add('open');
 const top=setup.getBoundingClientRect().top+scrollY-(document.querySelector('header.topbar')?.offsetHeight||0)-12;
 scrollTo({top:Math.max(0,top),behavior:'smooth'});
});
// Okuma ayarları açık ve ekrandayken, yeni ayete geçince sayfa ayete kaydırılmasın (kullanıcı ayar yapıyor).
const baseScroll=Element.prototype.scrollIntoView;
Element.prototype.scrollIntoView=function(...a){
 if(this.closest?.('#verses')){const setup=document.querySelector('.quran-setup.open');if(setup){const r=setup.getBoundingClientRect();if(r.bottom>60&&r.top<innerHeight)return}}
 return baseScroll.apply(this,a);
};
setInterval(update,500);
['play','pause','ended'].forEach(ev=>player?.addEventListener(ev,()=>setTimeout(update,50)));
document.addEventListener('click',()=>setTimeout(update,200));
update();

// Durum satırına da "(5/30)" eklenir.
if(typeof setStatus==='function'){
 const base=setStatus;
 setStatus=function(msg,...rest){
  const m=/Suresi (\d+)\. ayet/.exec(String(msg||''));const s=surah();
  if(m&&s&&!/\(\d+\/\d+\)/.test(msg))msg=`${msg} (${m[1]}/${s.ayahs.length})`;
  return base.call(this,msg,...rest);
 };
}
})();
