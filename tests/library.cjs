// Exercise the WebView UI with an in-memory Android bridge. No real books are used.
const {chromium} = require('playwright')
const assert = require('node:assert/strict')
const path = require('node:path')
const {pathToFileURL} = require('node:url')

;(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROME_PATH})
 try {
  const p=await browser.newPage({viewport:{width:360,height:800},offline:true})
  p.setDefaultTimeout(3500)
  const errors=[]
  p.on('pageerror',e=>errors.push(e.message))
  await p.addInitScript(()=>{
   const state={week:Array.from({length:7},(_,i)=>[i,i+1,false]),streak:0,goal:20,today:0}
   let books=[]
   window.Baca={
    organize:data=>{state.organizer=data;return true},
    pickCover:id=>window.picked=id,resetCover:id=>window.resetId=id,
    seed(){
     books.push({id:'fedc0123fedc0123',t:'Novel kedua',a:'Wati',c:3,n:130,y:'PDF',mine:true})
     window.importDone()
    },
    backupSize:()=> '128 KB',transfer:code=>window.selectedCode=code,
    personalBooks:()=>JSON.stringify(books),cover:()=>'',state:()=>JSON.stringify(state),
    choose(){
     books=[{id:'abcd1234abcd1234',mine:true,c:9,y:'EPUB',a:'A & B',t:'Buku <uji>',n:3}]
     window.importDone()
    },
    favorite:(id,v)=>state['fav'+id]=v,
    editBook:(id,t,a,c,summary)=>Object.assign(books[0],{t,a,c,summary}),
    deleteBook:id=>{books=books.filter(b=>b.id!==id);return true},
    reachEnd(id){state['p'+id]=129;state['last'+id]=Date.now();window.refresh()},
    read(id){state['p'+id]=1;state['last'+id]=Date.now();window.refresh()},
    theme:v=>state.dark=v
   }
  })
  await p.goto(pathToFileURL(path.resolve(__dirname,'../app/src/main/assets/index.html')).href)
  const home=()=>p.click('nav button:first-child')
  assert.equal(await p.evaluate(()=>books.length),0)
  await p.click('nav button:last-child')
  for(const [label,code] of [['Sertakan buku',42],['Cadangkan data saja',41],['Pulihkan dari ZIP',43]]){
   await p.click('text=Data saya')
   await p.click('text='+label)
   assert.equal(await p.evaluate(()=>window.selectedCode),code)
  }
  await home()
  await p.click('.hero .pill')
  await p.click('text=Pilih file')
  await p.click('.book')
  await p.click('.panel .pill')
  await home()
  assert.match(await p.innerText('.hero'),/Buku <uji>/)
  await p.click('[aria-label="Ganti tema"]')
  await p.click('.feature')
  await p.click('text=Edit buku & kategori')
  await p.fill('#summary','<img src=x> '+ 'Perjalanan panjang. '.repeat(25))
  await p.selectOption('#group','3')
  await p.click('button:text-is("Simpan")')
  assert.equal(await p.evaluate(()=>books[0].c),3)
  assert.equal(await p.locator('.blurb img').count(),0)
  await p.click('.blurb button')
  assert.equal(await p.innerText('.blurb button'),'Ringkas')
  await p.click('.panel [aria-label="Favorit"]')
  await p.click('text=Atur bacaan')
  await p.click('text=Buat rak')
  await p.fill('#rackName','A & <B>')
  await p.click('text=Simpan rak')
  await p.check('#queued')
  await p.click('[aria-label="4 bintang"]')
  await p.fill('#review','Menarik <b>!')
  await p.selectOption('#readingStatus','2')
  await p.click('text=Simpan bacaan')
  await p.click('[aria-label="Tutup"]')
  await p.evaluate(()=>{refresh();Baca.seed()})
  assert.equal(await p.evaluate(()=>info(books[0].id).review),'Menarik <b>!')
  async function filter(title,value){
   await p.click('.filters button:text-is("'+title+'")')
   assert.equal(await p.locator('.choice[aria-pressed=true]').count(),1)
   await p.click('.choice[data-value="'+value+'"]')
  }
  await p.click('nav button:nth-child(3)')
  await filter('Progres','0')
  await p.click('text=Atur ulang filter')
  assert.equal(await p.locator('.book').count(),1)
  await filter('Format','1')
  await p.click('.applied button:first-child')
  await p.evaluate(()=>go('list'))
  await filter('Status','2')
  await filter('Nilai','3')
  assert.equal(await p.locator('.book').count(),1)
  await filter('Status','')
  await filter('Nilai','')
  await filter('Format','0')
  assert.equal(await p.locator('.book').count(),1)
  await p.click('.book')
  await p.click('text=Atur bacaan')
  await p.check('#queued')
  await p.check('#shelf0')
  await p.click('text=Simpan bacaan')
  await p.click('[aria-label="Tutup"]')
  await p.click('nav button:nth-child(2)')
  await p.click('.tabs button:text-is("Antrean")')
  await p.click('.rank:first-of-type [aria-label="Turun"], .rank [aria-label="Turun"]:enabled')
  assert.match(await p.locator('.rank').first().innerText(),/Novel kedua/)
  await p.click('.tabs button:text-is("Keinginan")')
  await p.click('button:text-is("Tambah")')
  await p.fill('#wishTitle','Di ujung kota')
  await p.click('text=Simpan keinginan')
  assert.match(await p.innerText('main'),/Di ujung kota/)
  await p.click('.tabs button:text-is("Rak saya")')
  await p.click('.cell')
  assert.equal(await p.locator('.rank').count(),2)
  await p.click('text=Edit rak')
  await p.click('text=Hapus rak')
  await p.click('text=Hapus rak saja')
  assert.equal(await p.evaluate(()=>books.length),2)
  assert.equal(await p.evaluate(()=>library.racks.length),0)
  await p.evaluate(()=>{go('list');detail(books[0].id)})
  await p.click('text=Edit buku & kategori')
  await p.click('text=Pilih sampul')
  assert.equal(await p.evaluate(()=>picked),'abcd1234abcd1234')
  await p.click('text=Hapus dari aplikasi')
  await p.click('text=Hapus salinan')
  await home()
  assert.equal(await p.evaluate(()=>books.length),1)
  assert.deepEqual(await p.evaluate(()=>library.queue),['fedc0123fedc0123'])
  await p.evaluate(()=>{pendingRead=books[0].id;Baca.reachEnd(pendingRead)})
  assert.equal(await p.evaluate(()=>statusOf(books[0])),1)
  await p.click('text=Tandai selesai')
  assert.equal(await p.evaluate(()=>statusOf(books[0])),3)
  assert.equal(await p.evaluate(()=>library.queue.length),0)
  await p.click('.feature')
  await p.click('text=Edit buku & kategori')
  await p.click('text=Hapus dari aplikasi')
  await p.click('text=Hapus salinan')
  assert.equal(await p.evaluate(()=>books.length),0)
  assert.match(await p.innerText('.hero'),/Tambah buku/)
  assert.deepEqual(errors,[])
  const page=await browser.newPage({offline:true})
  await page.setContent('<body><p>Awal <b>teks</b> pilihan. Awal teks pilihan.</p></body>')
  await page.addScriptTag({path:path.resolve(__dirname,'../app/src/main/assets/reader.js')})
  const results=await page.evaluate(()=>{
   const p=document.querySelector('p'),initial=p.textContent
   getSelection().setBaseAndExtent(p.querySelector('b').firstChild,0,p.lastChild,8)
   const q=bookshie.selection()
   q.color=2
   bookshie.draw([q],null)
   p.style.fontSize='28px'
   const first=Array.from(document.querySelectorAll('mark'),m=>m.textContent).join('')
   const found=bookshie.draw([q],{start:24,text:'teks'})
   const gone=bookshie.draw([],{start:0,text:'missing'})
   bookshie.draw([],null)
   return [q.start,q.text,first,found,gone,p.textContent===initial,document.querySelectorAll('mark').length]
  })
  assert.deepEqual(results,[5,'teks pilihan','teks pilihan',true,false,true,0])
  console.log('Library UI and EPUB highlights OK')
 } finally {await browser.close()}
})()
