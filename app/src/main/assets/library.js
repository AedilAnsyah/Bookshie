// Personal collection. IDs refer to existing books, never to copies of files.
const labels=['Belum dibaca','Sedang dibaca','Ditunda','Selesai']
let tabIndex=0, pendingRead='',filters={}, library
function loadLibrary(){
 let raw
 try{raw=JSON.parse(s.organizer||'{}')}catch{}
 const array=x=>Array.isArray(x)?x:[]
 const ids=x=>[...new Set(array(x).filter(id=>typeof id==='string'&&/^[a-f0-9]{16}$/.test(id)))]
 library={
  racks:array(raw?.racks).filter(x=>typeof x?.name==='string').map(x=>({name:x.name.slice(0,60),ids:ids(x.ids)})),
  queue:ids(raw?.queue),
  wishes:array(raw?.wishes).filter(x=>typeof x?.title==='string'&&typeof x.author==='string'),
  notes:Object.create(null)
 }
 for(const [id,n] of Object.entries(raw?.notes||{})){
  if(/^[a-f0-9]{16}$/.test(id)&&n)library.notes[id]={
   status:[0,1,2,3].includes(n.status)?n.status:undefined,
   rating:[1,2,3,4,5].includes(n.rating)?n.rating:0,
   review:String(n.review||'').slice(0,2000)
  }
 }
}
function persist(){
 const data=JSON.stringify(library)
 if(!Baca.organize(data)){
  loadLibrary()
  panel('<h2>Belum tersimpan</h2><p>Periksa ruang penyimpanan lalu coba lagi.</p><button class="pill" onclick="dismiss()">Tutup</button>')
  return false
 }
 s.organizer=data
 return true
}
const info=id=>library.notes[id]||{}
const statusOf=b=>info(b.id).status??(last(b)?1:0)
function recommend(exclude){
 const weight=groups.map(()=>0)
 for(const b of books)weight[b.c]+=(fav(b)?4:0)+(last(b)?2:0)+(info(b.id).rating||0)
 const candidates=books.filter(b=>b!==exclude&&statusOf(b)===0)
 return candidates.sort((a,b)=>weight[b.c]-weight[a.c]||b.added-a.added).slice(0,12)
}
function randomBook(){
 const fresh=books.filter(b=>statusOf(b)===0)
 const pool=fresh.length?fresh:books
 if(pool.length)detail(pool[Math.floor(Math.random()*pool.length)].id)
}
function switchTab(i){tabIndex=i;render();scrollTo(0,0)}
const tabs=()=>'<div class="chips tabs">'+['Kategori','Rak saya','Antrean','Keinginan'].map((x,i)=>`<button class="${tabIndex===i?'selected':''}" onclick="switchTab(${i})">${x}</button>`).join('')+'</div>'
const head=(title,close='dismiss()')=>`<div class="bar"><h2>${title}</h2>${btn(close,'X','Tutup')}</div>`
function orderedIds(){return view==='rack'?library.racks[cat].ids:library.queue}
function moveBook(index,delta){
 const ids=orderedIds()
 const next=index+delta
 if(next<0||next>=ids.length)return
 ;[ids[next],ids[index]]=[ids[index],ids[next]]
 if(persist())render()
}
function orderList(){
 const ids=orderedIds()
 const items=ids.map((id,i)=>{
  const b=find(id)
  if(!b)return ''
  return `<div class="box row rank">
  <button class="row grow" onclick="detail('${id}')">${image(b)}<span class="grow"><b class="clamp">${b.t}</b><span class="sub line">${labels[statusOf(b)]} · ${b.y}</span></span></button>
  <button aria-label="Naik" onclick="moveBook(${i},-1)" ${i===0?'disabled':''}>↑</button>
  <button aria-label="Turun" onclick="moveBook(${i},1)" ${i===ids.length-1?'disabled':''}>↓</button>
  <button aria-label="Keluarkan" onclick="orderedIds().splice(${i},1);if(persist())render()">×</button></div>`
 }).join('')
 return items||'<div class="empty">'+ic('LibraryBig',40)+'<h2>Belum ada buku</h2><p>Buka detail buku dan pilih Atur bacaan untuk menambahkannya.</p><button class="pill" onclick="go(\'list\')">Pilih buku</button></div>'
}
function rackPage(){
 const rack=library.racks[cat]
 return header(plain(rack.name),`<button class="link" onclick="rackForm(${cat})">Edit rak</button>`)+
 '<button class="pill" onclick="go(\'list\')">Pilih buku</button>'+orderList()
}
function extras(){
 if(tabIndex===1)return section('Rak pribadi','Buat rak',"rackForm()")+
 (library.racks.map((rack,i)=>`<button class="cell box" onclick="go('rack',${i})"><span class="circle" style="background:var(--${colors[i%9]})">${ic('LibraryBig')}</span><span class="grow"><b class="line">${plain(rack.name)}</b><span class="sub">${rack.ids.filter(find).length} buku</span></span>${ic('ChevronRight')}</button>`).join('')||'<p class="sub">Kelompokkan buku sesuai minatmu. Satu buku bisa masuk beberapa rak.</p>')
 if(tabIndex===2)return section('Antrean baca','Pilih buku',"go('list')")+orderList()
 return section('Daftar keinginan','Tambah','wishForm()')+
 (library.wishes.map((w,i)=>`<button class="cell box" onclick="wishForm(${i})"><span class="grow"><b class="clamp">${plain(w.title)}</b><span class="sub line">${plain(w.author)}</span></span><span class="link">Edit</span></button>`).join('')||'<p class="sub">Catat judul yang ingin kamu baca di sini.</p>')
}
function rackForm(i=-1,id=''){
 panel(head(i<0?'Buat rak':'Edit rak')+`<label class="field">Nama rak<input id="rackName" maxlength="60" value="${plain(library.racks[i]?.name||'')}"></label>
 <div class="sub" id="hint"></div><button class="pill" onclick="saveRack(${i},'${id}')">Simpan rak</button>
 ${i<0?'':'<button class="delete" onclick="dropRack()">Hapus rak</button>'}`)
}
function saveRack(i,id){
 const name=$('#rackName').value.trim()
 if(!name||library.racks.some((r,k)=>i!==k&&r.name.toLowerCase()===name.toLowerCase())){
  $('#hint').textContent='Gunakan nama rak yang belum dipakai.';return
 }
 if(i<0)library.racks.push({name,ids:id?[id]:[]})
 else library.racks[i].name=name
 if(!persist())return
 dismiss();render();if(id)manage(id)
}
function dropRack(){
 panel(head('Hapus rak?')+'<p class="sub">Semua buku tetap tersimpan di koleksi.</p><button class="pill" onclick="library.racks.splice(cat,1);if(persist()){dismiss();goBack()}">Hapus rak saja</button>')
}
function wishForm(i=-1){
 const item=library.wishes[i]
 panel(head('Daftar keinginan')+`<label class="field">Judul<input id="wishTitle" maxlength="180" value="${plain(item?.title||'')}"></label>
 <label class="field">Penulis<input id="wishAuthor" maxlength="120" value="${plain(item?.author||'')}"></label>
 <button class="pill" onclick="saveWish(${i})">Simpan keinginan</button>
 ${item?`<button class="delete" onclick="library.wishes.splice(${i},1);if(persist()){dismiss();render()}">Hapus dari daftar</button>`:''}`)
}
function saveWish(i){
 const title=$('#wishTitle').value.trim(),author=$('#wishAuthor').value.trim()
 if(!title){$('#wishTitle').focus();return}
 library.wishes[i<0?library.wishes.length:i]={title,author}
 if(persist()){dismiss();render()}
}
function manage(id){
 const b=find(id),n=info(id)
 panel(head('Atur bacaan',`detail('${id}')`)+`<p class="line sub">${b.t}</p>
 <label class="field">Status membaca<select id="readingStatus">${labels.map((t,i)=>`<option value="${i}" ${statusOf(b)===i?'selected':''}>${t}</option>`).join('')}</select></label>
 <label class="row option"><input type="checkbox" id="queued" ${library.queue.includes(id)?'checked':''}>Masukkan antrean</label>
 <div class="bar"><b>Rak pribadi</b><button class="link" onclick="if(saveReading('${id}',false))rackForm(-1,'${id}')">Buat rak</button></div>
 <div class="members">${library.racks.map((r,i)=>`<label class="row option"><input type="checkbox" id="shelf${i}" ${r.ids.includes(id)?'checked':''}>${plain(r.name)}</label>`).join('')}</div>
 <div class="stars row" data-value="${n.rating||0}">${[1,2,3,4,5].map(i=>`<button aria-label="${i} bintang" onclick="rate(${i})">☆</button>`).join('')}</div>
 <label class="field">Ulasan pribadi<textarea id="review" rows="3" maxlength="2000" placeholder="Apa yang kamu ingat dari buku ini?">${plain(n.review||'')}</textarea></label>
 <button class="pill" onclick="saveReading('${id}')">Simpan bacaan</button>`)
 rate(n.rating||0,false)
}
function rate(i,toggle=true){
 const row=$('.stars')
 const score=toggle&&+row.dataset.value===i?0:i
 row.dataset.value=score
 Array.from(row.children).forEach((b,k)=>{b.textContent=k<score?'★':'☆';b.setAttribute('aria-pressed',k<score)})
}
function saveReading(id,close=true){
 const status=+$('#readingStatus').value
 library.notes[id]={status,rating:+$('.stars').dataset.value,review:$('#review').value.trim()}
 function toggleId(ids,checked){
  const i=ids.indexOf(id)
  if(checked&&i<0)ids.push(id)
  if(!checked&&i>=0)ids.splice(i,1)
 }
 toggleId(library.queue,$('#queued').checked&&status!==3)
 library.racks.forEach((r,i)=>toggleId(r.ids,$('#shelf'+i).checked))
 if(!persist())return false
 if(close){render();detail(id)}
 return true
}
function forget(id){
 delete library.notes[id]
 library.queue=library.queue.filter(k=>k!==id)
 library.racks.forEach(r=>r.ids=r.ids.filter(k=>k!==id))
 persist()
}
function afterReading(){
 const id=pendingRead
 if(!id)return
 pendingRead=''
 const b=find(id)
 if(!b||!last(b))return
 if(statusOf(b)===0){
  library.notes[id]={...info(id),status:1};persist()
 }
 if(statusOf(b)!==3&&s['p'+id]===b.n-1&&(b.y==='PDF'||(s['scroll'+id]||0)>=.95)){
  panel(head('Sudah selesai?')+`<p>${b.t}</p><button class="pill" onclick="complete('${id}')">Tandai selesai</button><button class="delete" onclick="dismiss()">Nanti saja</button>`)
 }
}
function complete(id){
 library.notes[id]={...info(id),status:3}
 library.queue=library.queue.filter(k=>k!==id)
 if(persist()){dismiss();render()}
}
const filterTypes={
 format:['Format',['PDF','EPUB']],
 status:['Status',labels],
 progress:['Progres',['0%','1–49%','50–99%','100%']],
 rating:['Nilai',['1 ★','2 ★','3 ★','4 ★','5 ★']]
}
function filtersUI(){
 const active=Object.keys(filters)
 return '<div class="filters">'+Object.entries(filterTypes).map(([key,[title]])=>
  `<button aria-haspopup="dialog" aria-pressed="${key in filters}" onclick="showFilter('${key}')">${title}${ic('ChevronRight',14)}</button>`
 ).join('')+'</div>'+(!active.length?'':`<div class="applied">${active.map(key=>
  `<button onclick="setFilter('${key}','')">${filterTypes[key][1][filters[key]]} ${ic('X',13)}</button>`
 ).join('')}<button class="link" onclick="resetFilters()">Atur ulang</button></div>`)
}
function showFilter(key){
 const [title,options]=filterTypes[key]
 panel(`<section role="dialog" aria-label="${title}" class="picker">${head(title)}
 ${['Semua '+title.toLowerCase(),...options].map((text,i)=>{
  const value=i?String(i-1):''
  const selected=(filters[key]||'')===value
  return `<button class="choice" aria-pressed="${selected}" data-value="${value}" onclick="setFilter('${key}','${value}')">${key==='rating'&&i?i+' bintang':text}<span>${selected?ic('Check',15):''}</span></button>`
 }).join('')}</section>`)
}
function setFilter(key,value){
 if(value==='')delete filters[key]
 else filters[key]=value
 dismiss();render()
}
function resetFilters(){filters={};render()}
function matchesBook(b){
 const {format,status,progress,rating}=filters
 const p=pct(b)
 return (!format||b.y===['PDF','EPUB'][+format])&&(!status||statusOf(b)===+status)&&
 (!progress||(p===0?0:p<50?1:p<100?2:3)===+progress)&&(!rating||info(b.id).rating===+rating+1)
}
function coverDone(id){
 artwork.delete(id);render();if(find(id))detail(id)
}
