// v38: Afasi dışındaki kârîlerde kesintisiz ayet-ayet çalma (v37'nin yerine).
// - Ses yine everyayah.com ayet dosyalarından gelir; vurgu her zaman o an çalan dosyanın ayetidir (kayma olmaz).
// - İki gizli oynatıcı sırayla çalar: biri çalarken öteki sonraki ayeti tam yükleyip bekler, ayet bitince anında başlar.
// - Karttaki çubuk tek bir ayeti değil bütün sureyi gösterir: toplam süre, ilerleme ve sure içinde ileri/geri sarma.
(function(){
const $id=id=>document.getElementById(id),player=$id('quran-audio');
if(!player)return;
const folders={
 'ar.abdurrahmaansudais':'Abdurrahmaan_As-Sudais_192kbps',
 'ar.abdulbasitmurattal':'Abdul_Basit_Murattal_192kbps',
 'ar.husary':'Husary_128kbps',
 'ar.minshawi':'Minshawy_Murattal_128kbps',
 'yasser-surah':'Yasser_Ad-Dussary_128kbps'
};
// Toplam süreyi baştan gösterebilmek için tahmini ayet süreleri quran.com'dan alınır; çalarken gerçek sürelerle düzeltilir.
const chapterIds={'ar.abdurrahmaansudais':3,'ar.abdulbasitmurattal':2,'ar.husary':6,'ar.minshawi':9,'yasser-surah':97};
const pad=n=>String(n).padStart(3,'0');
const reciter=()=>$id('arabic-reciter')?.value||'ar.alafasy';
const usesAyahMode=()=>!!folders[reciter()];
const ayahUrl=(folder,s,a)=>`https://everyayah.com/data/${folder}/${pad(s)}${pad(a)}.mp3`;
const fmt=t=>{t=Math.max(0,Math.floor(Number(t)||0));const h=Math.floor(t/3600),m=Math.floor(t/60)%60,s=String(t%60).padStart(2,'0');return h?`${h}:${String(m).padStart(2,'0')}:${s}`:`${m}:${s}`};
function savedRate(){const n=Number(localStorage.getItem('quranPlaybackRate'));return [0.75,1,1.25,1.5,2].includes(n)?n:1}
function chosenSurah(){const n=Number($id('v19-surah-select')?.value||state.selected||0);return state.corpus?.surahs?.[n-1]}
function clearPlaying(){document.querySelectorAll('#verses .is-playing').forEach(x=>x.classList.remove('is-playing'))}
function markPlaying(item){
 clearPlaying();
 const card=item.basmala?(document.querySelector('#verses .basmala-card')||$id(`ayet-${item.n}`)):$id(`ayet-${item.n}`);
 card?.classList.add('is-playing');card?.scrollIntoView({behavior:'smooth',block:'center'});
}

const els=[new Audio(),new Audio()];
els.forEach(el=>{el.preload='auto';el.addEventListener('loadedmetadata',()=>{
 if(!S||!isFinite(el.duration))return;
 S.items.forEach(it=>{if(it.url===el.dataset.url)it.dur=el.duration});
})});
let S=null,token=0,timer=0,dragging=false;

function load(el,item){if(el.dataset.url!==item.url){el.dataset.url=item.url;el.src=item.url;el.load()}}
const itemDur=it=>it.dur??it.est??S.avg;
function total(){return S.items.reduce((a,it)=>a+itemDur(it),0)}
function elapsed(){let t=0;for(let i=0;i<S.idx;i++)t+=itemDur(S.items[i]);return t+(S.el?.currentTime||0)}
function locate(t){
 for(let i=0;i<S.items.length;i++){const d=itemDur(S.items[i]);if(t<d||i===S.items.length-1)return [i,Math.max(0,Math.min(t,d-0.05))];t-=d}
 return [0,0];
}

function begin(idx,offset=0){
 if(!S)return;const own=S.own;
 if(idx>=S.items.length){finish();return}
 const item=S.items[idx];
 const el=els.find(e=>e.dataset.url===item.url&&e!==S.el)||(S.el&&S.el.dataset.url===item.url?S.el:null)||els.find(e=>e!==S.el)||els[0];
 const other=els.find(e=>e!==el);
 other.pause();
 S.idx=idx;S.el=el;
 load(el,item);
 el.playbackRate=el.defaultPlaybackRate=savedRate();el.volume=S.vol;
 const seek=()=>{try{el.currentTime=offset}catch(_){}};
 if(offset>0||el.currentTime>0)el.readyState>=1?seek():el.addEventListener('loadedmetadata',seek,{once:true});
 el.onended=()=>{if(S&&S.own===own&&S.el===el)begin(S.idx+1)};
 el.onerror=()=>{if(!S||S.own!==own||S.el!==el)return;setStatus?.('Bir ayet sesi açılamadı, sonrakine geçiliyor.');setTimeout(()=>{if(S&&S.own===own&&S.el===el)begin(S.idx+1)},300)};
 other.onended=other.onerror=null;
 markPlaying(item);
 el.play().catch(()=>{if(S&&S.own===own)setStatus?.('Ses başlatılamadı. Bağlantıyı denetleyip yeniden deneyin.');ui()});
 const next=S.items[idx+1];if(next)load(other,next);
 setStatus?.(item.basmala?`${S.surah.name} Suresi: besmele okunuyor.`:`${S.surah.name} Suresi ${item.n}. ayet okunuyor.`);
 ui();
}
function finish(){
 const s=S;stop();
 setStatus?.(s.continuous?`${s.surah.name} suresi tamamlandı.`:'Seçili ayetin okuması tamamlandı.');
}
function stop(){
 S=null;clearInterval(timer);timer=0;
 els.forEach(el=>{el.onended=el.onerror=null;el.pause()});
 clearPlaying();resetBars();
}
function resetBars(){document.querySelectorAll('#verses .v17-player').forEach(b=>{b.classList.remove('active');const t=b.querySelector('.v17-toggle');if(t)t.textContent='▶'})}

function ui(){
 if(!S)return;
 if(chosenSurah()?.number!==S.surah.number){stop();return}
 const rate=savedRate();els.forEach(el=>{if(el.playbackRate!==rate){el.playbackRate=el.defaultPlaybackRate=rate}});
 const item=S.items[S.idx],card=$id(`ayet-${item.n}`),T=total(),t=Math.min(elapsed(),T);
 document.querySelectorAll('#verses .v17-player').forEach(b=>{
  const on=b.closest('.verse')===card;
  b.classList.toggle('active',on);
  const tg=b.querySelector('.v17-toggle');if(tg)tg.textContent=on&&!S.el.paused?'❚❚':'▶';
  if(!on||dragging)return;
  const tm=b.querySelector('.v17-time');if(tm)tm.textContent=`${fmt(t)} / ${fmt(T)}`;
  const sk=b.querySelector('.v17-seek');if(sk)sk.value=T?Math.round(t/T*1000):0;
 });
}

async function estimate(s,own){
 const id=chapterIds[reciter()];if(!id)return;
 try{
  const r=await fetch(`https://api.quran.com/api/v4/chapter_recitations/${id}/${s.number}?segments=true`);if(!r.ok)return;
  const ts=(await r.json())?.audio_file?.timestamps||[];
  if(!S||S.own!==own)return;
  const map=new Map(ts.map(x=>[Number(String(x.verse_key).split(':')[1]),(x.timestamp_to-x.timestamp_from)/1000]));
  S.items.forEach(it=>{if(!it.basmala&&map.has(it.n))it.est=map.get(it.n)});
  const known=[...map.values()];if(known.length)S.avg=known.reduce((a,b)=>a+b,0)/known.length;
  ui();
 }catch(_){}
}

function playAyahs(startAyah=1,continuous=true){
 const s=chosenSurah();if(!s)return;
 const folder=folders[reciter()];if(!folder)return;
 document.querySelector('.quran-setup')?.classList.remove('open');
 stop();
 player.pause();player.ontimeupdate=null;player.hidden=true;
 const count=s.ayahs.length;
 startAyah=Math.min(Math.max(1,Number(startAyah)||1),count);
 // Fatiha ve Tevbe dışında 1. ayetten başlarken önce besmele.
 const items=[];
 if(startAyah===1&&s.number!==1&&s.number!==9)items.push({n:1,basmala:true,url:ayahUrl(folder,1,1),est:5});
 const last=continuous?count:startAyah;
 for(let n=startAyah;n<=last;n++)items.push({n,url:ayahUrl(folder,s.number,n)});
 const own=++token;
 S={own,surah:s,items,idx:0,el:null,continuous,avg:10,vol:S?.vol??1};
 timer=setInterval(ui,250);
 estimate(s,own);
 begin(0);
}
function toggle(){
 if(!S?.el)return;
 if(S.el.paused)S.el.play().catch(()=>{});else S.el.pause();
 ui();
}

// Afasi için eski (kesintisiz tam sure) oynatıcı aynen kalır.
const previousFull=window.playFullSurahFromAyah;
window.playFullSurahFromAyah=start=>usesAyahMode()?playAyahs(start,true):(stop(),player.hidden=false,previousFull?.(start));

const playButton=$id('play-arabic');
if(playButton){const previousClick=playButton.onclick;playButton.onclick=e=>{if(usesAyahMode())return playAyahs(1,true);stop();player.hidden=false;return previousClick?.call(playButton,e)}}

// Ana oynatıcı (Afasi/Türkçe) başlarsa ayet oturumunu bitir.
player.addEventListener('play',()=>{if(S)stop()});

// Ayet kartlarındaki düğmeler ve çubuk: eski dinleyicilerden (v14/v21) önce yakala.
document.addEventListener('click',e=>{
 if(!usesAyahMode())return;
 const play=e.target.closest('#verses [data-v17-play], #verses [data-play-ayah]');
 const tg=e.target.closest('#verses .v17-toggle');
 if(!play&&!tg)return;
 e.preventDefault();e.stopImmediatePropagation();
 const auto=$id('ayah-play-mode')?.value!=='manual';
 if(tg){
  const card=tg.closest('.verse'),n=Number(card?.id.split('-')[1]);
  if(S&&S.items[S.idx]?.n===n){toggle();return}
  if(S&&S.items.some(it=>it.n===n&&!it.basmala)){begin(S.items.findIndex(it=>it.n===n&&!it.basmala));return}
  playAyahs(n,auto);return;
 }
 playAyahs(Number(play.dataset.v17Play||play.dataset.playAyah),auto);
},true);

// Sure çubuğunda sarma: sürüklerken yalnız süre yazısı değişir, bırakınca o noktadan çalar.
function seekValue(e){const T=total();return Number(e.target.value)/1000*T}
document.addEventListener('input',e=>{
 if(!S)return;
 if(e.target.matches?.('#verses .v17-seek')){
  e.stopImmediatePropagation();dragging=true;
  const tm=e.target.closest('.v17-player')?.querySelector('.v17-time');if(tm)tm.textContent=`${fmt(seekValue(e))} / ${fmt(total())}`;
  return;
 }
 if(e.target.matches?.('#verses .mini-volume input[type=range], #verses .v17-volume input[type=range]')){S.vol=Number(e.target.value);els.forEach(el=>el.volume=S.vol)}
},true);
document.addEventListener('change',e=>{
 if(!S||!e.target.matches?.('#verses .v17-seek'))return;
 e.stopImmediatePropagation();
 const [i,off]=locate(seekValue(e));dragging=false;
 if(i===S.idx&&S.el){try{S.el.currentTime=off}catch(_){}if(S.el.paused)S.el.play().catch(()=>{});ui()}else begin(i,off);
},true);
document.addEventListener('pointerup',()=>{if(dragging)setTimeout(()=>{dragging=false},400)},true);

// Kârî değişince çalan oynatmayı durdur, karışıklık olmasın.
$id('arabic-reciter')?.addEventListener('change',()=>{token++;stop();player.pause();player.ontimeupdate=null});
})();
