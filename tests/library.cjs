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
    backupSize:()=> '128 KB',transfer:code=>window.selectedCode=code,
    personalBooks:()=>JSON.stringify(books),cover:()=>'',state:()=>JSON.stringify(state),
    choose(){
     books=[{id:'abcd1234abcd1234',mine:true,c:9,y:'EPUB',a:'A & B',t:'Buku <uji>',n:3}]
     window.importDone()
    },
    editBook:(id,t,a,c)=>Object.assign(books[0],{t,a,c}),
    deleteBook:()=>{books=[];return true},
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
  await p.selectOption('#group','3')
  await p.click('button:text-is("Simpan")')
  assert.equal(await p.evaluate(()=>books[0].c),3)
  await p.click('text=Edit buku & kategori')
  await p.click('text=Hapus dari aplikasi')
  await p.click('text=Hapus salinan')
  await home()
  assert.equal(await p.evaluate(()=>books.length),0)
  assert.match(await p.innerText('.hero'),/Tambah buku/)
  assert.deepEqual(errors,[])
  console.log('Library UI OK')
 } finally {await browser.close()}
})()
