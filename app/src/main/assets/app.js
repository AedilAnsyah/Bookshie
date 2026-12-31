const $=s=>document.querySelector(s)
const ic=(name,size=21)=>`<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">${icons[name]}</svg>`
const btn=(action,name,label,cls="circle")=>`<button class="${cls}" aria-label="${label}" onclick="${action}">${ic(name)}</button>`
const catIcons=['Feather','Fingerprint','Orbit','Landmark','Sprout','Brain','ScrollText','ChartNoAxesCombined','Telescope']
const shorts=['Fiksi','Misteri','Fantasi','Klasik','Motivasi','Psikologi','Filsafat','Bisnis','Sains']
const colors='abcdefghi'
let totals=groups.map((_,i)=>books.filter(b=>b.c===i).length)
const count=i=>totals[i]
const collator=new Intl.Collator('id',{numeric:true})
let ordered=books.slice().sort((a,b)=>collator.compare(a.t,b.t))
let reverse=ordered.slice().reverse()
books.forEach(b=>b.key=(b.t+' '+b.a).toLowerCase())
let s,view='home',stack=[],cat=-1,query='',sort=false,opened,minutes
const plain=value=>String(value).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;').replaceAll("'","&#39;")

groups.push('Tanpa kategori')
const artwork=new Map()
function redrawCatalog(){
 const incoming=JSON.parse(Baca.personalBooks())
 books.length=0
 for(const item of incoming){
  if(!/^[0-9a-f]{16}$/.test(item.id)||!['PDF','EPUB'].includes(item.y))continue
  const b={...item,rawTitle:item.t,rawAuthor:item.a,t:plain(item.t),a:plain(item.a)}
  b.key=(item.t+' '+item.a).toLowerCase()
  books.push(b)
 }
 totals=groups.map((_,i)=>books.filter(b=>b.c===i).length)
 ordered=books.slice().sort((a,b)=>collator.compare(a.t,b.t))
 reverse=ordered.slice().reverse()
}
const loadCover=new IntersectionObserver(changes=>{
 for(const change of changes)if(change.isIntersecting){
  const card=change.target,id=card.dataset.art
  loadCover.unobserve(card)
  if(!artwork.has(id)){
   if(artwork.size>=48)artwork.delete(artwork.keys().next().value)
   artwork.set(id,Baca.cover(id))
  }
  const content=artwork.get(id)
  if(content){const img=new Image();img.className='cover';img.alt='';img.src='data:image/jpeg;base64,'+content;card.replaceWith(img)}
 }
},{rootMargin:'100px'})
function art(){
 loadCover.disconnect()
 document.querySelectorAll('[data-art]').forEach(el=>loadCover.observe(el))
}
function myShelf(){
 return `<button class="box cell mine" onclick="go('list',9)">${ic('LibraryBig')}<span class="grow"><b>Tanpa kategori</b><span class="sub">${count(9)} buku</span></span>${ic('ChevronRight',17)}</button>`
}
function importPanel(){
 panel(`<div class="bar"><h2>Tambah buku</h2>${btn('dismiss()','X','Tutup')}</div>
 <div class="row" style="margin:23px 0;gap:15px"><div class="circle" style="background:var(--c)">${ic('BookOpen')}</div><b>PDF dan EPUB tanpa DRM</b></div>
 <p>Pilih satu atau beberapa file di HP. Salinannya akan tersimpan di <b>Semua buku</b> dan bisa dibaca tanpa internet.</p>
 <p class="sub" style="margin-top:10px">Simpan juga file asli. Salinan di aplikasi ikut terhapus jika aplikasi dihapus.</p>
 <button class="pill" onclick="dismiss();Baca.choose()">${ic('Plus')} Pilih file</button>`)
}
function importProgress(i,n){
 panel(`<h2>Mengimpor buku ${i} dari ${n}</h2><div class="progress" style="margin:22px 0"><div style="width:${100*i/n}%"></div></div><p class="sub">Buku yang sudah ada akan dilewati.</p>`)
}
function importDone(){dismiss();redrawCatalog();s=JSON.parse(Baca.state());go('list',-1,true)}
function editPersonal(id){
 const b=find(id)
 panel(`<div class="bar"><h2>Edit buku</h2>${btn("detail('"+id+"')",'X','Kembali')}</div>
 <label class="field">Judul<input maxlength="180" id="title" value="${b.t}"></label>
 <label class="field">Penulis<input maxlength="180" id="author" value="${b.a}"></label>
 <label class="field">Kategori<select id="group">${groups.map((g,i)=>'<option value="'+i+'" '+(b.c===i?'selected':'')+'>'+g+'</option>').join('')}</select></label>
 <label class="field">Sinopsis<textarea id="summary" maxlength="3000" placeholder="Tentang buku ini…">${plain(b.summary||'')}</textarea></label>
 <button class="pill" onclick="savePersonal('${id}')">Simpan</button>
 <div class="row"><button class="delete" onclick="Baca.pickCover('${id}')">Pilih sampul</button><button class="delete" onclick="Baca.resetCover('${id}');coverDone('${id}')">Sampul asli</button></div>
 <button class="delete" onclick="askRemoval('${id}')">Hapus dari aplikasi</button>`)
}
function savePersonal(id){
 if(!$('#title').value.trim()){$('#title').focus();return}
 Baca.editBook(id,$('#title').value,$('#author').value,Number($('#group').value),$('#summary').value.trim())
 redrawCatalog();render();detail(id)
}
function askRemoval(id){
 panel(`<h2>Hapus ${find(id).t}?</h2><p style="margin-top:20px">Salinan, progres, favorit, dan catatan buku di aplikasi akan dihapus. File asli di HP tetap ada.</p>
 <button class="pill" onclick="removePersonal('${id}')">Hapus salinan</button>
 <button class="delete" onclick="detail('${id}')">Batal</button>`)
}
function removePersonal(id){
 if(!Baca.deleteBook(id))return
 forget(id);artwork.delete(id);dismiss();redrawCatalog();s=JSON.parse(Baca.state());render()
}

const fav=b=>s['fav'+b.id], last=b=>s['last'+b.id]||0, pct=b=>last(b)?Math.min(100,Math.max(1,Math.round(((s['p'+b.id]||0)+(b.y==='EPUB'?(s['scroll'+b.id]||0):1))*100/b.n))):0
const find=id=>books.find(b=>b.id===id)
const image=b=>`<span class="cover personal" data-art="${b.id}"><small>${b.y}</small><strong class="clamp">${b.t}</strong>${ic('BookOpen',20)}</span>`
const book=(b,i)=>`<button class="book" onclick="detail('${b.id}')">${image(b,i>5)}<b class="line">${b.t}</b><div class="sub line">${b.a}</div></button>`
const section=(t,l,a)=>`<div class="section"><h2>${t}</h2><button class="link row" onclick="${a}">${l}${ic('ChevronRight',15)}</button></div>`
const search=()=>btn("go('search')","Search","Cari buku")
const mode=()=>btn("toggle()",s.dark?'Sun':'Moon','Ganti tema')
const header=(t,r=search())=>`<header>${btn('goBack()','ArrowLeft','Kembali')}<h2 class="grow">${t}</h2>${r}</header>`
const target=()=>`<button class="target box row" onclick="edit()">
<div class="ring" style="--pct:${Math.min(100,s.today/(600*s.goal))}%"><div class="center">${ic(s.today>=60000*s.goal?'Check':'Target',21)}</div></div>
<div class="grow"><h3>Target hari ini</h3><div class="sub"><b>${Math.floor(s.today/60000)}</b> dari ${s.goal} menit</div></div>
<div class="streak"><span class="fire">${ic('Flame',21)}</span><div><b>${s.streak} hari</b><div class="sub">Streak</div></div></div></button>`
function home(){
 const history=books.filter(last).sort((a,b)=>last(b)-last(a))
 const b=history.find(x=>statusOf(x)===1)||library.queue.map(find).find(Boolean)||recommend(null)[0]||history[0]||books[0]
 const ids=totals.slice(0,9).map((_,i)=>i).sort((a,b)=>count(b)-count(a)).slice(0,4)
 const picks=recommend(b)
 return `<header class="mast"><div class="row brand"><svg viewBox="0 0 48 48" width="38" height="38" aria-hidden="true"><rect width="48" height="48" rx="15" fill="#153e38"/><path d="M7 14Q15 11 23 16V37Q15 32 7 34" fill="#8be0ba"/><path d="M25 16Q33 11 41 14V34Q33 32 25 37" fill="#fff6dc"/><path d="M31 10L37 9V22L34 20L31 22Z" fill="#ff965e"/><path d="M12 24Q15 28 18 24" fill="none" stroke="#153e38" stroke-width="1.9" stroke-linecap="round"/></svg><h1>Bookshie</h1></div>
 <div class="row actions">${search()}${mode()}${btn('importPanel()','Plus','Tambah buku','circle plus')}</div></header>
 <div class="row hero"><svg class="land" viewBox="0 0 360 196" preserveAspectRatio="none" aria-hidden="true">
<circle cx="304" cy="62" r="47" fill="var(--sun)"/>
<path d="M154 135Q201 96 249 101T360 80V196H60Z" fill="var(--far)"/>
<path d="M25 196Q91 170 147 165C241 162 270 119 360 110V196Z" fill="var(--middle)"/>
<path d="M0 176Q76 162 163 181T360 136V196H0Z" fill="var(--near)"/>
<path d="M0 191Q132 172 221 196Z" fill="var(--near)"/>
<g fill="none" stroke="var(--leaf)" stroke-width="1.6" stroke-linecap="round">
<path d="M184 38q5 0 7 4q1 -5 7 -6M202 26q4 0 5 3q2 -4 6 -4M172 55q3 -1 5 2q1 -4 4 -4"/>
<path d="M333 177q6 -30 24 -56M185 194q-2 -21 -12 -33"/></g>
<g fill="var(--leaf)"><path d="M342 147Q330 127 341 118Q346 130 342 147M341 153Q355 132 364 138Q357 150 341 153M335 168Q349 153 367 156Q353 168 335 168M179 178Q164 175 162 167Q175 168 179 178M181 175Q179 160 187 154Q189 166 181 175M184 190Q168 188 165 180Q176 179 184 190M184 185Q187 174 196 172Q193 183 184 185"/></g>
<path fill="var(--far)" d="M191 196Q242 169 270 185L310 196Z"/></svg>
 ${!b?`<div class="grow"><div class="label row">${ic('LibraryBig',16)} Rak pribadi</div>
 <h1>Mulai membaca</h1><p style="max-width:72%;margin:8px 0 14px">Pilih PDF atau EPUB dari perangkatmu untuk dibaca offline.</p>
 <button class="pill" onclick="importPanel()">${ic('Plus',17)} Tambah buku</button></div>`:`
 <div class="grow"><div class="label row">${ic('BookOpen',15)}${last(b)?labels[statusOf(b)]:library.queue.includes(b.id)?'Dalam antrean':'Rekomendasi'}</div>
 <h1 class="clamp" style="${b.t.length>18?'font-size:22px':''}">${b.t}</h1><div class="line writer">${b.a}</div>
 ${last(b)?`<div class="row meter"><div class="progress grow"><div style="width:${pct(b)}%"></div></div>${pct(b)}%</div>`:''}
 <button class="pill" onclick="read('${b.id}')">${last(b)?'Lanjut baca':'Buka buku'} ${ic('ArrowRight',17)}</button></div>
 <button class="feature" onclick="detail('${b.id}')" aria-label="Detail buku">${image(b)}</button>`}</div>
 ${target()}
 ${section('Kategori','Semua 9',"switchTab(0);go('cats')")}
 <div class="tiles">${ids.map(i=>`<button class="tile" style="background:var(--${colors[i]})" onclick="go('list',${i})">${ic(catIcons[i],25)}${shorts[i]}</button>`).join('')}</div>
 ${picks.length?section('Pilihan untukmu',books.length+' buku',"go('list')")+'<div class="shelf">'+picks.map(book).join('')+'</div>':''}
 ${books.length?'<button class="box cell mine" onclick="go(\'list\')">'+ic('LibraryBig')+'<b class="grow">Semua buku</b>'+books.length+ic('ChevronRight')+'</button>':''}`
}
function categories(){
 return `<header><h1>Koleksi</h1><div class="row actions">${search()}${btn("importPanel()","Plus","Tambah buku","circle plus")}</div></header>
 ${tabs()}${tabIndex?extras():`
 <div class="shortcuts">${myShelf()}<button class="cell box" onclick="go('list')">${ic('BookOpen')}<span><b>Semua buku</b><span class="sub">${books.length} buku offline</span></span></button></div>
 ${books.length?`<button class="bar shuffle" onclick="randomBook()"><b>Pilih buku acak</b>${ic('ArrowRight',18)}</button>`:''}
 <div class="cats">${groups.slice(0,9).map((name,i)=>`<button class="tile" style="background:var(--${colors[i]})" onclick="go('list',${i})"><div class="bar" style="width:100%">${ic(catIcons[i],24)}<span class="tiny">${count(i)} buku</span></div><h3>${name}</h3></button>`).join('')}</div>`}`
}
let pendingSearch
function searchLater(value){
 query=value
 clearTimeout(pendingSearch)
 pendingSearch=setTimeout(results,75)
}
function results(){
 clearTimeout(pendingSearch)
 if(!$('#results'))return
 let needle=query.trim().toLowerCase()
 const source=sort?reverse:ordered
 let list=source.filter(b=>(cat<0||(cat===b.c))&&(view!=='fav'||fav(b))&&(view!=='recent'||last(b))&&matchesBook(b)&&b.key.includes(needle))
 if(view==='recent')list.sort((a,b)=>last(b)-last(a))
 const key=list.map(b=>b.id).join(',')+sort
 const root=$('#results')
 if(list.length&&root.dataset.key===key)return
 root.dataset.key=key
 root.innerHTML=`<div class="bar" style="margin:6px 0 15px"><b>${list.length} buku</b>${view==='recent'?'':`<button class="row tiny" onclick="sort=!sort;results()">${sort?'Z – A':'A – Z'} ${ic('SlidersHorizontal',16)}</button>`}</div>`+
 (!list.length&&!books.length&&view==="list"&&!query?'<div class="empty">'+ic('LibraryBig',46)+'<h2>Rak pribadimu</h2><p>Tambahkan PDF atau EPUB dari HP untuk dibaca kapan saja.</p><button class="pill" onclick="importPanel()">Tambah buku</button></div>':list.length?'<div class="grid">'+list.map(book).join('')+'</div>':Object.keys(filters).length?`<div class="empty"><h2>Tidak ada buku yang cocok</h2><button class="pill" onclick="resetFilters()">Atur ulang filter</button></div>`:`<div class="empty">${ic(view==='fav'?'Heart':'Search',46)}<h2>${view==='fav'&&!query?'Belum ada favorit':'Buku tidak ditemukan'}</h2><p>${view==='fav'?'Ketuk ikon hati pada detail buku untuk menyimpannya.':'Coba judul atau nama penulis lain.'}</p><button class="pill" onclick="go('list')">Lihat koleksi</button></div>`)
 art()
}
function collection(){
 let title={fav:'Favorit',list:cat>=0?groups[cat]:'Semua buku',search:'Cari buku',recent:'Riwayat baca'}[view]
 return header(title,btn("importPanel()","Plus","Tambah buku"))+`<label class="box row search">${ic('Search',19)}<input type="search" placeholder="Cari judul atau penulis" class="grow" oninput="searchLater(this.value)"></label>
 ${['list','search'].includes(view)?'<div class="chips">'+['Semua',...shorts,'Tanpa kategori'].map((t,i)=>`<button class="${cat===i-1?'selected':''}" onclick="cat=${i-1};render()">${t}</button>`).join('')+'</div>':''}
 ${filtersUI()}<div id="results"></div>`
}
const week=()=>'<div class="days">'+s.week.map(([d,n,win],i)=>`<div>${['Sen','Sel','Rab','Kam','Jum','Sab','Min'][d]}<div class="center day ${win?'won':''} ${i===6?'today':''}">${win?ic('Check',16):n}</div></div>`).join('')+'</div>'
function myData(){
 panel(`<div class="bar"><h2>Data saya</h2>${btn('dismiss()','X','Tutup')}</div>
 <p style="margin:18px 0">Simpan progres, penanda, catatan, favorit, dan pengaturan ke ZIP lokal.</p>
 <p class="sub">Arsip tidak dienkripsi. Siapa pun yang memiliki ZIP dapat membacanya. Pilih lokasi pribadi di perangkat.</p>
 <button class="pill" onclick="dismiss();Baca.transfer(42)">Sertakan buku · ± ${plain(Baca.backupSize())}</button>
 <button class="pill" onclick="dismiss();Baca.transfer(41)">Cadangkan data saja</button>
 <p class="sub" style="margin-top:12px">Tanpa salinan buku, impor ulang file asli yang sama untuk menghubungkan progres.</p>
 <button class="delete" onclick="dismiss();Baca.transfer(43)">Pulihkan dari ZIP</button>`)
}
function settings(){
 return `<header><h1>Pengaturan</h1>${mode()}</header><h2>Aktivitas membaca</h2>${target()}${week()}
 <p class="sub" style="margin:16px 0 24px">Capai target setiap hari untuk menjaga streak. Waktu dihitung saat buku terbuka dan dijeda setelah 3 menit tanpa sentuhan.</p>
 <div class="box pref">${[['toggle()',s.dark?'Sun':'Moon','Mode gelap',s.dark?'Aktif':'Nonaktif'],['edit()','Target','Target harian',s.goal+' menit'],["go(\'recent\')",'History','Riwayat baca','Lanjutkan buku sebelumnya'],['myData()','LibraryBig','Data saya','Cadangkan atau pulihkan'],['help()','BookOpen','Cara membaca','Navigasi dan mode malam']].map(([a,i,t,l],idx)=>`<button class="cell box" onclick="${a}"><span class="circle" style="background:var(--${"cafbg"[idx]})">${ic(i)}</span><div class="grow"><h3>${t}</h3><p class="sub">${l}</p></div>${ic('ChevronRight',17)}</button>`).join('')}
 </div><div class="sub center" style="margin-top:24px">Bookshie 1.5.1 · ${books.length} buku offline · 9 kategori</div>`
}
function render(){
 clearTimeout(pendingSearch)
 document.documentElement.className=s.dark?'night':''
 $('main').innerHTML=view==='home'?home():view==='cats'?categories():view==='settings'?settings():view==='rack'?rackPage():collection()
 if($('#results')){$('input').value=query;results();const chip=$('.selected');if(chip)chip.parentNode.scrollLeft=chip.offsetLeft-65}
 art()
 $('nav').innerHTML='<div>'+['Beranda','Koleksi','Favorit','Pengaturan'].map((t,i)=>{
 const v=['home','cats','fav','settings'][i]
 return `<button onclick="go('${v}',-1,true)" class="${(['list','rack'].includes(view)?'cats':view)===v?'active':''}"><span>${ic(['House','LayoutGrid','Heart','Settings2'][i],21)}</span>${t}</button>`
 }).join('')+'</div>'
}
function go(v,c=-1,tab=false){
 if(tab)stack=[];else stack.push({view,cat,query,filters,scroll:scrollY})
 filters={}
 view=v;cat=c;query='';render();scrollTo(0,0)
 if(v==='search')$('input').focus()
}
function goBack(){
 if($('.overlay')){dismiss();return true}
 const prev=stack.pop()
 if(!prev&&view==='home')return false
 filters=prev?.filters||{}
 view=prev?prev.view:'home';cat=prev?prev.cat:-1;query=prev?prev.query:''
 render();scrollTo(0,prev?prev.scroll:0);return true
}
function dismiss(){$('#modal').innerHTML='';document.body.style.overflow=''}
function panel(inner){
 document.body.style.overflow='hidden'
 $('#modal').innerHTML=`<div class="overlay" onclick="if(event.target===this)dismiss()"><div class="panel">${inner}</div></div>`;art()
}
function synopsis(b){
 if(!b.summary)return ''
 const source={cover:'Cuplikan sampul belakang',epub:'Deskripsi EPUB',book:'Ringkasan Bookshie',adapted:'Diolah dari sampul belakang'}[b.summarySource]||'Ditulis sendiri'
 return `<section class="blurb"><b>Sinopsis</b><p class="short">${plain(b.summary)}</p>
 <div class="sub">${plain(source)}</div>
 <button hidden class="link" aria-expanded="false" onclick="toggleSynopsis(this)">Selengkapnya</button></section>`
}
function toggleSynopsis(button){
 const short=$('.blurb p').classList.toggle('short')
 button.setAttribute('aria-expanded',String(!short))
 button.textContent=short?'Selengkapnya':'Ringkas'
}
function detail(id){
 let b=find(id)
 panel(`<div class="bar">${btn('dismiss()','X','Tutup')}<button aria-label="Favorit" class="circle" style="background:var(--d)" onclick="favorite('${id}')">${ic('Heart').replace('fill="none"',fav(b)?'fill="currentColor"':'fill="none"')}</button></div>
 ${image(b)}<h2>${b.t}</h2><p style="text-align:center;margin:10px 0">${b.a} · ${b.y}</p>
 <p class="sub" style="text-align:center">${groups[b.c]}<br>${b.n} ${b.y==="EPUB"?"bagian":"halaman"} · Tersedia offline</p>
 <div class="center tiny" style="margin-top:10px">${labels[statusOf(b)]} ${info(id).rating?' · '+'★'.repeat(info(id).rating):''} ${library.queue.includes(id)?' · Antrean':''}</div>
 ${last(b)?`<div class="center sub" style="margin-top:10px">${ic("Clock3",14)} ${Math.floor((s["readms"+id]||0)/60000)} menit baca · ${s["marks"+id]||0} penanda</div><div class="bar" style="margin:17px 0 9px"><span>${b.y==="EPUB"?"Bagian":"Halaman"} ${s['p'+id]+1}</span><b>${pct(b)}%</b></div><div class="progress"><div style="width:${pct(b)}%"></div></div>`:''}
 <button class="pill" onclick="read('${id}')">${ic('BookOpen')}${last(b)?'Lanjut membaca':'Mulai membaca'}</button>
 ${synopsis(b)}
 <button class="delete" onclick="manage('${id}')">Atur bacaan</button>${b.mine?`<button class="delete" onclick="editPersonal('${id}')">Edit buku & kategori</button>`:''}`)
 const p=$('.blurb p')
 if(p&&p.scrollHeight>p.clientHeight+1)$('.blurb button').hidden=false
}
function favorite(id){
 const value=!s['fav'+id];Baca.favorite(id,value);s['fav'+id]=value
 if(view==='fav')results()
 detail(id)
}
function read(id){pendingRead=id;dismiss();Baca.read(id,find(id).rawTitle||find(id).t)}
function help(){
 panel(`<div class="bar"><h2>Cara membaca</h2>${btn('dismiss()','X','Tutup')}</div>
 <p style="margin:20px 0">Geser ke kiri atau kanan untuk pindah halaman. Ketuk bagian tengah untuk menyembunyikan kontrol. Ketuk nomor halaman untuk melompat.</p>
 <p>Buka Aa untuk mode fokus, estimasi selesai, dan timer 15, 30, atau 60 menit. Tombol kembali keluar dari fokus. Ketuk progres untuk menjeda timer. Estimasi perlu tiga sesi maju minimal 30 detik per buku.</p><p style="margin-top:12px">Ketuk ☆ untuk menandai dan menulis catatan. Tahan ☆ untuk melihat daftar penanda. Ketuk Aa untuk mengganti tema kertas, kecerahan dan pengaturan baca.</p><p style="margin-top:12px">Tekan lama teks EPUB dan pilih Sorot untuk menyimpan kutipan. Pada PDF, tekan lama kata, geser hingga akhir kutipan lalu lepaskan. Ketuk sorotan untuk mengeditnya. Buka Aa → Kutipan saya untuk kembali ke sumber, mengubah warna dan catatan, atau menghapus kutipan. Gunakan Aa → Cari dalam PDF atau EPUB untuk mencari isi buku. Ketuk hasil lalu tekan Kembali untuk melihat daftar lagi. Halaman gambar tanpa teks hanya mendukung penanda.</p><p>Pada PDF, cubit untuk zoom. Pada EPUB, gulir teks dan ketuk bagian bawah untuk daftar isi. Gunakan + dan − untuk mengatur ukuran huruf. Posisi baca tersimpan otomatis.</p>`)
}
function toggle(){
 s.dark=!s.dark;Baca.theme(s.dark)
 document.documentElement.classList.toggle('night',s.dark)
 if(view==='settings')render()
 else $('[aria-label="Ganti tema"]').innerHTML=ic(s.dark?'Sun':'Moon')
}
function edit(m=s.goal){
 minutes=Math.max(1,Math.min(180,m))
 panel(`<div class="bar"><h2>Target hari ini</h2>${btn('dismiss()','X','Tutup')}</div>
 <div class="center" style="gap:27px;margin:25px 0">${btn('edit(minutes-1)','Minus','Kurangi')}<h1>${minutes} menit</h1>${btn('edit(minutes+1)','Plus','Tambah')}</div>
 <div class="chips center">${[5,10,20,30,60].map(x=>`<button class="${x===m?'selected':''}" onclick="edit(${x})">${x}</button>`).join('')}</div>
 ${week()}<p class="sub">Streak saat ini ${s.streak} hari. Target berlaku setiap hari. Hari yang sudah tercapai tetap dihitung.</p>
 <button class="pill" onclick="Baca.target(minutes);dismiss();refresh()">Simpan target</button>`)
}
function refresh(){
 const previous=s;s=JSON.parse(Baca.state());loadLibrary();const returning=!!pendingRead;afterReading()
 if(previous&&!returning&&['cats','list','search','fav'].includes(view))return
 const left=($('.shelf')&&$('.shelf').scrollLeft)||0;render();if($('.shelf'))$('.shelf').scrollLeft=left}
redrawCatalog()
refresh()
setInterval(()=>{if(!document.hidden&&!$('.overlay')&&['home','settings'].includes(view)&&JSON.parse(Baca.state()).week[6][1]!==s.week[6][1])refresh()},30000)
