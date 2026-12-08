// v37: Afasi dışındaki kârîlerde ayet ayet çalma.
// Tam sure MP3'ü + zaman damgası yöntemi bazı cihazlarda (özellikle Sudeys) birikerek kayıyordu.
// Her ayet ayrı dosyadan çalındığında ekrandaki vurgu her zaman çalan ayetle birebir eşleşir.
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
const pad=n=>String(n).padStart(3,'0');
const reciter=()=>$id('arabic-reciter')?.value||'ar.alafasy';
const usesAyahMode=()=>!!folders[reciter()];
const ayahUrl=(folder,s,a)=>`https://everyayah.com/data/${folder}/${pad(s)}${pad(a)}.mp3`;
function chosenSurah(){const n=Number($id('v19-surah-select')?.value||state.selected||0);return state.corpus?.surahs?.[n-1]}
function clearPlaying(){document.querySelectorAll('#verses .is-playing').forEach(x=>x.classList.remove('is-playing'))}
function markPlaying(n){clearPlaying();const card=$id(`ayet-${n}`);card?.classList.add('is-playing');card?.scrollIntoView({behavior:'smooth',block:'center'})}
let token=0,preloader=null;
function preload(url){try{preloader=new Audio();preloader.preload='auto';preloader.src=url}catch(_){}}

async function playAyahs(startAyah=1,continuous=true){
 const s=chosenSurah();if(!s)return;
 const folder=folders[reciter()];if(!folder)return;
 document.querySelector('.quran-setup')?.classList.remove('open');
 const own=++token,total=s.ayahs.length;
 startAyah=Math.min(Math.max(1,Number(startAyah)||1),total);
 // Kuyruk: [ayetNo, url]. Fatiha ve Tevbe dışında 1. ayetten başlarken önce besmele.
 const queue=[];
 if(startAyah===1&&s.number!==1&&s.number!==9)queue.push([1,ayahUrl(folder,1,1)]);
 const last=continuous?total:startAyah;
 for(let n=startAyah;n<=last;n++)queue.push([n,ayahUrl(folder,s.number,n)]);
 let i=0;
 player.ontimeupdate=null;player.hidden=false;
 const step=()=>{
  if(own!==token)return;
  if(i>=queue.length){clearPlaying();setStatus?.(continuous?`${s.name} suresi tamamlandı.`:'Seçili ayetin okuması tamamlandı.');return}
  const [n,url]=queue[i++];
  markPlaying(n);
  player.src=url;player.load();
  player.play().catch(()=>{if(own===token)setStatus?.('Ses başlatılamadı. Bağlantıyı denetleyip yeniden deneyin.')});
  if(queue[i])preload(queue[i][1]);
  setStatus?.(`${s.name} Suresi ${n}. ayet okunuyor.`);
 };
 player.onended=()=>{if(own===token)step()};
 player.onerror=()=>{if(own!==token)return;setStatus?.('Bir ayet sesi açılamadı, sonrakine geçiliyor.');setTimeout(step,300)};
 step();
}

// Afasi için eski (kesintisiz) oynatıcı aynen kalır.
const previousFull=window.playFullSurahFromAyah;
window.playFullSurahFromAyah=start=>usesAyahMode()?playAyahs(start,true):previousFull?.(start);

const playButton=$id('play-arabic');
if(playButton){const previousClick=playButton.onclick;playButton.onclick=e=>usesAyahMode()?playAyahs(1,true):previousClick?.call(playButton,e)}

// Ayet kartlarındaki oynat düğmeleri: eski dinleyicilerden (v14/v21) önce yakala.
document.addEventListener('click',e=>{
 if(!usesAyahMode())return;
 const play=e.target.closest('#verses [data-v17-play], #verses [data-play-ayah]');
 const toggle=e.target.closest('#verses .v17-toggle');
 if(!play&&!toggle)return;
 e.preventDefault();e.stopImmediatePropagation();
 const auto=$id('ayah-play-mode')?.value!=='manual';
 if(toggle){
  const card=toggle.closest('.verse'),n=Number(card?.id.split('-')[1]);
  if(card?.classList.contains('is-playing')&&player.src){player.paused?player.play():player.pause();return}
  playAyahs(n,auto);return;
 }
 playAyahs(Number(play.dataset.v17Play||play.dataset.playAyah),auto);
},true);

// Kârî değişince çalan oynatmayı durdur, karışıklık olmasın.
$id('arabic-reciter')?.addEventListener('change',()=>{token++;player.pause();player.ontimeupdate=null;clearPlaying()});
})();
