import { isRecord } from '../types'

export function mountCommentCollector(){
 chrome.runtime.onMessage.addListener((message:unknown,sender,respond)=>{
  if(!isRecord(message)||!['SF_COLLECT_COMMENT_PAGE','SF_OPEN_COMMENT_SOURCE'].includes(String(message.type)))return
  void (async()=>{
   if(!sender.tab?.url)throw new Error('원문 탭을 확인하지 못했어요.')
   const opening=message.type==='SF_OPEN_COMMENT_SOURCE'
   const comment=isRecord(message.comment)?message.comment:null
   const origin=new URL(sender.tab.url),url=new URL(String(opening?comment?.url:message.url))
   if(url.origin!==origin.origin||url.username||url.password||!/^https?:$/.test(url.protocol))throw new Error('같은 사이트의 댓글 페이지만 읽을 수 있어요.')
   const existing=(await chrome.tabs.query({})).find(t=>t.url===url.href)
   if(!opening&&!existing)throw new Error('새 탭을 자동으로 열지 않아요. 현재 페이지에서 불러온 댓글만 분석해요.')
   const tab=existing ?? await chrome.tabs.create({url:url.href,active:true})
   if(opening&&existing?.id!==undefined)await chrome.tabs.update(existing.id,{active:true})
   if(tab.id===undefined)throw new Error('댓글 페이지를 열지 못했어요.')
   try{
    const deadline=Date.now()+12_000
    while(Date.now()<deadline){
     try{
      const result:unknown=await chrome.tabs.sendMessage(tab.id,{type:'SF_READ_COMMENT_PAGE'},{frameId:0})
      if(isRecord(result)&&result.ok===true){
       const page=result
       const collection=page&&isRecord(page.collection)?page.collection:null
       if(!collection||new URL(String(collection.sourceUrl)).origin!==origin.origin)throw new Error('댓글 페이지의 출처가 바뀌었어요.')
       if(opening)return await chrome.tabs.sendMessage(tab.id,{type:'SF_FOCUS_COMMENT',text:comment?.text,selector:comment?.selector},{frameId:0})
       return result
      }
     }catch{/* Wait for the existing content script, not a private website API. */}
     await new Promise(resolve=>setTimeout(resolve,250))
    }
    throw new Error('댓글 페이지가 응답하지 않았어요.')
   }finally{/* User-owned tabs stay open. Collection never creates a tab. */}
  })().then(respond,error=>respond({ok:false,error:error instanceof Error?error.message:'댓글을 불러오지 못했어요.'}))
  return true
 })
}
