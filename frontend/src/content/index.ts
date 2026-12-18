import { collectCommentPage, readComments, type CommentPage } from './comments'
import { articleReplyGuard } from '../replyGuard/preparedIntent'
import { reviewRemote } from '../replyGuard/remote'
import { visibleContext, type ContextReader } from '../replyGuard/context'
import { mountReplyGuard } from "../replyGuard/widget"
import replyLogo from "../replyGuard/logo.png?inline"
import replyStyles from "../replyGuard/widget.css?inline"

import { mountContentController } from './controller'

let started=false
export function onExecute(){
 if(started)return
 // Old extension contexts can leave their UI behind after an update.
 document.dispatchEvent(new Event('scrollfact-extension-dispose'))
 document.getElementById('scrollfact-root')?.remove()
 document.querySelector('scrollfact-reply-guard')?.remove()
 document.querySelectorAll('scrollfact-reply-deletions').forEach(node=>node.remove())
const key = 'scrollfactPanel'
let contextReader:ContextReader=visibleContext
const stopController=mountContentController({
  collectComments:async url=>{
    const result=await chrome.runtime.sendMessage({type:'SF_COLLECT_COMMENT_PAGE',url})
    if(!result?.ok)throw new Error(result?.error||'댓글 수집 실패')
    return result as CommentPage
  },
  openComment:async comment=>{
    const result=await chrome.runtime.sendMessage({type:'SF_OPEN_COMMENT_SOURCE',comment})
    if(!result?.ok)throw new Error('댓글 위치를 찾지 못했어요.')
  },
  startCollapsed: !import.meta.env.VITE_DEDUCTION_EXTENSION,
  setReplyContext:reader=>{contextReader=reader;document.dispatchEvent(new Event('scrollfact-reply-context'))},
  panelUrl: chrome.runtime.getURL(import.meta.env.VITE_DEDUCTION_EXTENSION
    ? 'deductions.html?extension=1' : 'reader.html'),
  emit: message => { chrome.runtime.sendMessage(message, () => { void chrome.runtime.lastError }) },
  listen: handler => {
    const listener = (message: unknown, _sender: chrome.runtime.MessageSender, respond: (value: unknown) => void) => handler(message, respond)
    chrome.runtime.onMessage.addListener(listener)
    return () => chrome.runtime.onMessage.removeListener(listener)
  },
  loadSettings: async () => (await chrome.storage.local.get(key))[key],
  saveSettings: value => { void chrome.storage.local.set({ [key]: value }) },
})

let stopReply:(()=>void)|undefined
if (!import.meta.env.VITE_DEDUCTION_EXTENSION && !document.documentElement.hasAttribute('data-reply-demo')) {
  const guard=articleReplyGuard(()=>location.href,(field,draft)=>contextReader(field,draft),reviewRemote)
  stopReply=mountReplyGuard(replyLogo, replyStyles,guard.readContext,guard.review,true)
}

const messages:Parameters<typeof chrome.runtime.onMessage.addListener>[0]=(message,_sender,respond)=>{
 if(message?.type==='SF_FOCUS_COMMENT'){
  const matches=readComments(document).filter(c=>c.text===message.text)
  const found=matches.find(c=>c.selector===message.selector)||(matches.length===1?matches[0]:undefined)
  const node=found?document.querySelector(found.selector):null
  if(node){node.scrollIntoView({block:'center'});node.classList.add('scrollfact-active')}
  respond({ok:!!node});return
 }
 if(message?.type!=='SF_READ_COMMENT_PAGE')return
 void collectCommentPage(document).then(page=>respond({ok:true,...page}),()=>respond({ok:false}))
 return true
}
chrome.runtime.onMessage.addListener(messages)
started=true
const dispose=()=>{
 started=false
 stopReply?.()
 try{stopController()}catch{/* An invalidated context cannot call Chrome APIs. */}
 try{chrome.runtime.onMessage.removeListener(messages)}catch{/* Already invalidated. */}
 document.removeEventListener('scrollfact-extension-dispose',dispose)
}
document.addEventListener('scrollfact-extension-dispose',dispose,{once:true})
}
onExecute()
