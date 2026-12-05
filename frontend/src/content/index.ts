import { reviewRemote } from '../replyGuard/remote'
import { visibleContext, type ContextReader } from '../replyGuard/context'
import { mountReplyGuard } from "../replyGuard/widget"
import replyLogo from "../replyGuard/logo.png?inline"
import replyStyles from "../replyGuard/widget.css?inline"

import { mountContentController } from './controller'

const key = 'scrollfactPanel'
let contextReader:ContextReader=visibleContext
mountContentController({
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

if (!import.meta.env.VITE_DEDUCTION_EXTENSION && !document.documentElement.hasAttribute('data-reply-demo')) {
  mountReplyGuard(replyLogo, replyStyles,(field,draft)=>contextReader(field,draft),reviewRemote,true)
}
