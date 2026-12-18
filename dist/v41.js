// v41: Okuma ayarları paneli ve saatlik ayet kartı yeniden düzenlendi.
// Var olan seçim kutuları (id'leri aynı) yeni düzene TAŞINIR; böylece onlara bağlı eski kodlar çalışmaya devam eder.
(function(){
const $id=id=>document.getElementById(id);
const CHEV='<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M5.5 7.5 10 12l4.5-4.5" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"/></svg>';
const PLAY='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 5.5v13a1 1 0 0 0 1.5.86l10.4-6.5a1 1 0 0 0 0-1.72L9.5 4.64A1 1 0 0 0 8 5.5Z" fill="currentColor"/></svg>';
const SPEAK='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 9.5h3.5L12 5.5v13l-4.5-4H4z" fill="currentColor"/><path d="M15.5 9a4 4 0 0 1 0 6M18 6.5a7.5 7.5 0 0 1 0 11" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>';

// ---------- Okuma ayarları ----------
function selectWrap(sel){
 if(!sel||sel.parentElement?.classList.contains('qs-select'))return sel?.parentElement;
 const w=document.createElement('span');w.className='qs-select';sel.before(w);w.append(sel);w.insertAdjacentHTML('beforeend',CHEV);return w;
}
function field(label,content,wide){
 const f=document.createElement('div');f.className='qs-field'+(wide?' qs-wide':'');
 const l=document.createElement('span');l.className='qs-label';l.textContent=label;f.append(l);
 [].concat(content).forEach(c=>c&&f.append(c));return f;
}
function buildSetup(){
 const setup=document.querySelector('.quran-setup'),surah=$id('v19-surah-select'),meal=$id('meal-edition'),reciter=$id('arabic-reciter'),mode=$id('ayah-play-mode'),pa=$id('play-arabic'),pt=$id('play-turkish');
 if(!setup||!surah||!meal||!reciter||!mode||!pa)return false;
 if(setup.dataset.v41)return true;
 setup.dataset.v41='1';setup.classList.add('qs');
 const head=setup.querySelector('.quran-setup-head'),body=setup.querySelector('.quran-setup-body');
 head.innerHTML='<span class="qs-title"><b>Okuma ayarları</b><small class="qs-summary"></small></span><span class="qs-edit"></span>';
 const photo=setup.querySelector('.reciter-photo');
 const recBox=document.createElement('div');recBox.className='qs-reciter';if(photo)recBox.append(photo);recBox.append(selectWrap(reciter));
 // İlerleme: iki seçenekli düğme grubu (asıl select gizli kalır, değeri ona yazılır).
 const seg=document.createElement('div');seg.className='qs-seg';seg.setAttribute('role','radiogroup');
 seg.innerHTML='<button type="button" role="radio" data-v="auto">Otomatik<small>Sure boyunca devam</small></button><button type="button" role="radio" data-v="manual">Tek ayet<small>Yalnız seçilen ayet</small></button>';
 const modeBox=document.createElement('span');modeBox.className='qs-hidden';modeBox.append(mode);
 seg.addEventListener('click',e=>{const b=e.target.closest('button[data-v]');if(!b)return;mode.value=b.dataset.v;mode.dispatchEvent(new Event('change',{bubbles:true}));paint()});
 const grid=document.createElement('div');grid.className='qs-grid';
 grid.append(field('Sure',selectWrap(surah),true),field('Arapça kârî',recBox),field('Türkçe meal',selectWrap(meal)),field('İlerleme',[seg,modeBox],true));
 pa.innerHTML=PLAY+'<span>Arapça dinle</span>';pa.className='qs-primary';
 if(pt){pt.innerHTML=SPEAK+'<span>Türkçe dinle</span>';pt.className='qs-secondary'}
 const actions=document.createElement('div');actions.className='qs-actions';actions.append(pa);if(pt)actions.append(pt);
 const note=setup.querySelector('.meal-source-note');
 body.replaceChildren(grid,actions);
 if(note){note.classList.add('qs-hidden');body.append(note)}
 const paint=()=>{
  const s=surah.selectedOptions[0]?.textContent?.split('·')[0]?.trim()||'Sure seçin';
  const r=reciter.selectedOptions[0]?.textContent?.trim()||'';
  setup.querySelector('.qs-summary').textContent=[s,r,mode.value==='manual'?'Tek ayet':'Otomatik'].filter(Boolean).join(' · ');
  setup.querySelector('.qs-edit').textContent=setup.classList.contains('open')?'Kapat':'Düzenle';
  seg.querySelectorAll('button').forEach(b=>b.setAttribute('aria-checked',String(b.dataset.v===(mode.value==='manual'?'manual':'auto'))));
 };
 [surah,meal,reciter,mode].forEach(el=>el.addEventListener('change',()=>setTimeout(paint,0)));
 new MutationObserver(paint).observe(setup,{attributes:true,attributeFilter:['class']});
 setInterval(paint,1500);
 paint();
 return true;
}

// ---------- Saatlik ayet ----------
function buildHourly(){
 const card=document.querySelector('.hourly-verse');if(!card)return false;
 if(card.dataset.v41)return true;card.dataset.v41='1';
 const head=card.firstElementChild,toggle=card.querySelector('.hourly-toggle');
 if(head&&!head.querySelector('.hv-mark')){const m=document.createElement('span');m.className='hv-mark';m.setAttribute('aria-hidden','true');m.textContent='۞';head.prepend(m)}
 head?.addEventListener('click',e=>{if(e.target.closest('.hourly-toggle'))return;toggle?.click()});
 return true;
}

let tries=0;
const t=setInterval(()=>{const a=buildSetup(),b=buildHourly();if((a&&b)||++tries>80)clearInterval(t)},250);
})();
