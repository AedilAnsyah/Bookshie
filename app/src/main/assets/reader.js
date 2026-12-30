// Runs only on the sanitized reading document. Offsets are UTF-16 code units.
(() => {
  if (window.bookshie) return
  const body = document.body
  const palette = ['#ffe289','#9ce3c2','#a8d9ff','#ffb4cd','#cfbfff']
  let saved = null
  function selection(){
    const sel = getSelection()
    if (!sel.rangeCount || sel.isCollapsed) return saved
    const range = sel.getRangeAt(0)
    const before = document.createRange()
    before.selectNodeContents(body)
    before.setEnd(range.startContainer,range.startOffset)
    const start = before.toString().length
    const text = range.toString()
    if(!text.trim() || text.length>2000) return saved=null
    const all=body.textContent
    return saved={start,text,prefix:all.slice(Math.max(0,start-30),start),suffix:all.slice(start+text.length,start+text.length+30)}
  }
  document.addEventListener('selectionchange',selection)
  function locate(q,all){
    if(all.slice(q.start,q.start+q.text.length)===q.text)return q.start
    const full=(q.prefix||'')+q.text+(q.suffix||'')
    const i=all.indexOf(full)
    return i>=0 && i===all.lastIndexOf(full)?i+(q.prefix||'').length:-1
  }
  function draw(quotes,target){
    saved=null
    getSelection().removeAllRanges()
    body.querySelectorAll('mark[data-reader]').forEach(m=>m.replaceWith(...m.childNodes))
    body.normalize()
    const all=body.textContent
    const ranges=quotes.map(q=>({q,start:locate(q,all)})).filter(x=>x.start>=0)
    const at=target?locate(target,all):-1
    if(at>=0)ranges.push({start:at,q:target,active:true})
    const walker=document.createTreeWalker(body,NodeFilter.SHOW_TEXT)
    let node,base=0,first
    const parts=[]
    while((node=walker.nextNode())){
      const end=base+node.length
      const spans=ranges.filter(r=>r.start<end&&r.start+r.q.text.length>base)
      if(spans.length)parts.push({node,base,spans})
      base=end
    }
    for(const {node,base,spans} of parts){
      const cuts=new Set([0,node.length])
      for(const {start,q} of spans){
        cuts.add(Math.max(0,start-base))
        cuts.add(Math.min(node.length,start+q.text.length-base))
      }
      const sorted=[...cuts].sort((a,b)=>a-b)
      const frag=document.createDocumentFragment()
      for(let i=1;i<sorted.length;i++){
        const p=sorted[i-1],value=node.data.slice(p,sorted[i])
        const hit=spans.slice().reverse().find(r=>r.start<=p+base&&r.start+r.q.text.length>p+base)
        if(!hit){frag.appendChild(document.createTextNode(value));continue}
        const m=document.createElement('mark')
        m.dataset.reader='true'
        m.textContent=value
        m.style.cssText='color:#152824;border-radius:3px;background:'+(palette[hit.q.color]||'#ffcf73')
        if(hit.active){
          m.style.boxShadow='0 0 0 1px #b56321'
          if(!first)first=m
        }
        frag.appendChild(m)
      }
      node.replaceWith(frag)
    }
    if(first)first.scrollIntoView({block:'center'})
    return !target||!!first
  }
  window.bookshie={selection,draw}
})()
