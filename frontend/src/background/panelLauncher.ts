import { isRecord, MessageType } from '../types'

function bounded<T>(work: Promise<T>, ms: number): Promise<T> {
  return new Promise((resolve,reject)=>{
    const timer=setTimeout(()=>reject(new Error('Panel response timed out')),ms)
    work.then(value=>{clearTimeout(timer);resolve(value)},error=>{clearTimeout(timer);reject(error)})
  })
}

/** Recover the extension in this tab without reloading the user's document. */
export function mountPanelLauncher() {
  const pending=new Set<number>()
  chrome.action.onClicked.addListener(async tab=>{
    if(tab.id===undefined||pending.has(tab.id))return
    const tabId=tab.id
    pending.add(tabId)
    const open=async()=>{
      const response:unknown=await bounded(chrome.tabs.sendMessage(tabId,{type:MessageType.openPanel},{frameId:0}),1500)
      if(!isRecord(response)||response.ok!==true)throw new Error('Panel did not acknowledge opening')
    }
    try {
      if(!/^https?:\/\//i.test(tab.url??''))throw new Error('Unsupported page')
      try { await open() }
      catch {
        await chrome.action.setBadgeText({tabId,text:'…'})
        // getManifest() may still contain old hashed filenames after a local build.
        // Read the current installed artifact, never code from the website.
        const response=await bounded(fetch(chrome.runtime.getURL('manifest.json'),{cache:'no-store'}),1500)
        if(!response.ok)throw new Error('Installed manifest unavailable')
        const manifest:unknown=await response.json()
        if(!isRecord(manifest)||!Array.isArray(manifest.content_scripts))throw new Error('Invalid installed manifest')
        const entry=manifest.content_scripts.find(item=>isRecord(item)&&item.run_at==='document_idle')
        if(!isRecord(entry)||!Array.isArray(entry.js)||!entry.js.length)throw new Error('Content entry unavailable')
        const files=(value:unknown)=>{
          if(!Array.isArray(value)||value.some(x=>typeof x!=='string'||!x||x.includes('..')||/[:\\?#]/.test(x)||x.startsWith('/')))throw new Error('Invalid packaged asset')
          return value as string[]
        }
        const target={tabId,frameIds:[0]}
        if(entry.css)await bounded(chrome.scripting.insertCSS({target,files:files(entry.css)}),2000)
        await bounded(chrome.scripting.executeScript({target,files:files(entry.js)}),2500)
        // CRX's packaged loader starts an async module import. Wait for its listener.
        const deadline=Date.now()+4500
        for(;;){
          try {await open();break}
          catch(error){if(Date.now()>=deadline)throw error}
          await new Promise(resolve=>setTimeout(resolve,100))
        }
      }
      await chrome.action.setBadgeText({tabId,text:''})
      await chrome.action.setTitle({tabId,title:'ScrollFact 열기'})
    } catch(error) {
      console.error('[ScrollFact] 패널 자동 복구 실패:',error)
      await Promise.all([
        chrome.action.setBadgeText({tabId,text:'!'}),
        chrome.action.setBadgeBackgroundColor({tabId,color:'#B45309'}),
        chrome.action.setTitle({tabId,title:/^https?:\/\//i.test(tab.url??'')
          ?'ScrollFact 연결을 복구하지 못했어요. 아이콘을 다시 눌러 주세요.'
          :'ScrollFact는 일반 웹페이지(http/https)에서 열 수 있습니다.'}),
      ]).catch(()=>{})
    } finally {pending.delete(tabId)}
  })
}
