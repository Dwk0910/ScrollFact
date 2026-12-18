import { mountPanelLauncher } from './panelLauncher'
import { mountCommentCollector } from './comments'
import { mountReplyGuardProxy } from './replyGuard'
import { isRecord, MessageType } from '../types'

mountPanelLauncher()

chrome.runtime.onMessage.addListener(
  (message: unknown, sender, sendResponse) => {
    if (isRecord(message) && message.type === MessageType.getContext) {
      sendResponse({ tabId: sender.tab?.id ?? null })
    }
  },
)

mountReplyGuardProxy()

mountCommentCollector()
